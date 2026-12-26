package ru.plmtc.telegadget.hc

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import ru.plmtc.telegadget.hc.crypto.TeleGadgetCrypto
import ru.plmtc.telegadget.hc.protocol.TeleGadgetProtocol
import ru.plmtc.telegadget.hc.transport.Mqtt311Transport
import ru.plmtc.telegadget.hc.transport.NtfyTransport
import ru.plmtc.telegadget.hc.transport.TcpTransport
import ru.plmtc.telegadget.hc.transport.TeleGadgetTransport
import ru.plmtc.telegadget.hc.transport.TransportChannel
import ru.plmtc.telegadget.hc.transport.TransportListener
import java.util.Collections
import java.util.LinkedHashMap
import java.util.concurrent.ConcurrentHashMap

data class HcServiceState(
    val running: Boolean = false,
    val connected: Boolean = false,
    val syncing: Boolean = false,
    val transportDetail: String = "Bridge stopped",
    val activeTransports: List<String> = emptyList(),
    val e2eActive: Boolean = false,
    val tofuStatus: String = "not_paired",
    val lastSyncTs: Long = 0L,
    val lastSamplesSent: Int = 0,
    val lastGbPokeTs: Long = 0L,
    val lastGbFinishTs: Long = 0L,
    val lastError: String = "",
    val hcAvailability: HcSdkAvailability = HcSdkAvailability.AVAILABLE,
    val grantedPermissions: Set<String> = emptySet(),
    val unsupportedCategories: Set<String> = emptySet(),
    val backgroundSupported: Boolean = false,
    val backgroundGranted: Boolean = false,
    val historySupported: Boolean = false,
    val historyGranted: Boolean = false,
    val summary: HcLatestSummary = HcLatestSummary(),
)

class HcSyncService : Service(), TransportListener {

    companion object {
        private const val TAG = "TGHcSyncService"
        private const val CHANNEL_ID = "telegadget_hc_channel"
        private const val NOTIF_ID = 4201

        const val ACTION_START = "ru.plmtc.telegadget.hc.START"
        const val ACTION_STOP = "ru.plmtc.telegadget.hc.STOP"
        const val ACTION_RECONNECT = "ru.plmtc.telegadget.hc.RECONNECT"
        const val ACTION_SYNC_NOW = "ru.plmtc.telegadget.hc.SYNC_NOW"
        const val ACTION_SYNC_FULL = "ru.plmtc.telegadget.hc.SYNC_FULL"
        const val ACTION_WATCHDOG_TICK = "ru.plmtc.telegadget.hc.SERVICE_WATCHDOG_TICK"
        const val EXTRA_LOOKBACK_HOURS = "lookback_hours"

        // Official GadgetBridge Intent API actions
        const val GB_COMMAND_ACTIVITY_SYNC = "nodomain.freeyourgadget.gadgetbridge.command.ACTIVITY_SYNC"
        const val GB_ACTION_ACTIVITY_SYNC_FINISH = "nodomain.freeyourgadget.gadgetbridge.action.ACTIVITY_SYNC_FINISH"
        private val GB_PACKAGES = listOf(
            "nodomain.freeyourgadget.gadgetbridge",
            "nodomain.freeyourgadget.gadgetbridge.nightly",
            "nodomain.freeyourgadget.gadgetbridge.banglejs",
            "nodomain.freeyourgadget.gadgetbridge.telegadget",
        )

        private val _state = MutableStateFlow(HcServiceState())
        val state: StateFlow<HcServiceState> = _state

        fun startService(ctx: Context, action: String = ACTION_START, lookbackHours: Int? = null) {
            val intent = Intent(ctx, HcSyncService::class.java).setAction(action)
            if (lookbackHours != null) intent.putExtra(EXTRA_LOOKBACK_HOURS, lookbackHours)
            ctx.startForegroundService(intent)
        }

        suspend fun refreshLocalPreview(ctx: Context) {
            val avail = HealthConnectReader.checkAvailability(ctx)
            if (avail != HcSdkAvailability.AVAILABLE) {
                _state.value = _state.value.copy(hcAvailability = avail)
                return
            }
            val result = HealthConnectReader.collect(
                ctx = ctx,
                lookbackHours = HcPrefs.getLookbackHours(ctx),
                respectCursors = false,
            )
            _state.value = _state.value.copy(
                hcAvailability = avail,
                grantedPermissions = result.grantedPermissions,
                unsupportedCategories = result.unsupportedCategories,
                backgroundSupported = result.backgroundSupported,
                backgroundGranted = result.backgroundGranted,
                historySupported = result.historySupported,
                historyGranted = result.historyGranted,
                summary = result.summary,
            )
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val handshakeMutex = Mutex()
    private val syncMutex = Mutex()

    private val transports = ConcurrentHashMap<String, TeleGadgetTransport>()
    private val transportStates = ConcurrentHashMap<String, Pair<Boolean, String>>()

    @Volatile private var activeSession: TeleGadgetCrypto.E2eSession? = null
    @Volatile private var pendingHandshake: TeleGadgetCrypto.PendingHandshake? = null
    @Volatile private var handshakeWaiter: CompletableDeferred<Boolean>? = null
    @Volatile private var tofuStatus = "not_paired"
    @Volatile private var lastError = ""
    @Volatile private var lastSyncTs = 0L
    @Volatile private var lastSamplesSent = 0
    @Volatile private var lastGbPokeTs = 0L
    @Volatile private var lastGbFinishTs = 0L
    @Volatile private var periodicJob: Job? = null
    @Volatile private var gbFollowUpJob: Job? = null
    @Volatile private var gbFinishWaiter: CompletableDeferred<Boolean>? = null

    private val schedule = SyncSchedule(SystemClock.elapsedRealtime())
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (!HcPrefs.isServiceEnabled(context)) return
            HcSyncWorker.schedule(context)
            startPeriodicSync()
        }
    }

    private val gbSyncFinishReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != GB_ACTION_ACTIVITY_SYNC_FINISH) return
            lastGbFinishTs = System.currentTimeMillis()
            Log.i(TAG, "Received GadgetBridge ACTIVITY_SYNC_FINISH -> waiting for HC debounce flush")
            val waiter = gbFinishWaiter
            if (waiter != null && !waiter.isCompleted) {
                waiter.complete(true)
            }
            publishState()
            gbFollowUpJob?.cancel()
            // The scheduled pass already awaits the HC flush.
            if (HcPrefs.isScreenOff(this@HcSyncService)) return
            gbFollowUpJob = scope.launch {
                // GadgetBridge NewDataReceiver debounces HealthConnectSyncWorker by 10s;
                // sync at +13s right after HC flush, plus a safety pass at +24s.
                delay(13_000L)
                if (HcPrefs.isScreenOff(this@HcSyncService)) return@launch
                performSync(respectCursors = true)
                delay(11_000L)
                if (HcPrefs.isScreenOff(this@HcSyncService)) return@launch
                performSync(respectCursors = true)
            }
        }
    }

    private val seenMsgIds: MutableSet<String> = Collections.synchronizedSet(
        Collections.newSetFromMap(object : LinkedHashMap<String, Boolean>(256, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Boolean>?): Boolean = size > 512
        })
    )

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(NOTIF_ID, buildNotification("Starting TeleGadget HC…"))
        HcPrefs.ensureIdentityKeyPair(this)
        ContextCompat.registerReceiver(this, screenReceiver, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }, ContextCompat.RECEIVER_NOT_EXPORTED)
        runCatching {
            ContextCompat.registerReceiver(
                this,
                gbSyncFinishReceiver,
                IntentFilter(GB_ACTION_ACTIVITY_SYNC_FINISH),
                ContextCompat.RECEIVER_EXPORTED,
            )
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                HcPrefs.setServiceEnabled(this, false)
                HcSyncWorker.cancel(this)
                HcWatchdogReceiver.cancel(this)
                stopAll()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_RECONNECT -> {
                HcPrefs.setServiceEnabled(this, true)
                HcSyncWorker.schedule(this)
                restartTransports()
                startPeriodicSync()
            }
            ACTION_SYNC_NOW, ACTION_WATCHDOG_TICK -> {
                HcPrefs.setServiceEnabled(this, true)
                HcSyncWorker.schedule(this)
                if (transports.isEmpty()) restartTransports()
                startPeriodicSync(force = intent.action == ACTION_SYNC_NOW)
            }
            ACTION_SYNC_FULL -> {
                HcPrefs.setServiceEnabled(this, true)
                HcSyncWorker.schedule(this)
                val hours = intent.getIntExtra(EXTRA_LOOKBACK_HOURS, HcPrefs.getLookbackHours(this))
                if (transports.isEmpty()) restartTransports()
                startPeriodicSync()
                scope.launch { performSync(respectCursors = false, lookbackHoursOverride = hours) }
            }
            else -> {
                HcPrefs.setServiceEnabled(this, true)
                HcSyncWorker.schedule(this)
                if (transports.isEmpty()) restartTransports()
                startPeriodicSync()
            }
        }
        publishState()
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (HcPrefs.isServiceEnabled(this)) {
            Log.i(TAG, "Task swiped from recents -> scheduling immediate watchdog restart")
            HcWatchdogReceiver.scheduleQuickRestart(this, 3_000L)
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        val shouldRevive = HcPrefs.isServiceEnabled(this)
        stopAll()
        unregisterReceiver(screenReceiver)
        runCatching { unregisterReceiver(gbSyncFinishReceiver) }
        scope.cancel()
        if (shouldRevive) {
            HcWatchdogReceiver.scheduleQuickRestart(this, 4_000L)
        }
        super.onDestroy()
    }

    private fun stopAll() {
        periodicJob?.cancel()
        gbFollowUpJob?.cancel()
        transports.values.forEach { runCatching { it.stop() } }
        transports.clear()
        transportStates.clear()
        activeSession = null
        pendingHandshake = null
        _state.value = _state.value.copy(
            running = false,
            connected = false,
            syncing = false,
            transportDetail = "Bridge stopped",
            activeTransports = emptyList(),
            e2eActive = false,
        )
    }

    private fun restartTransports() {
        transports.values.forEach { runCatching { it.stop() } }
        transports.clear()
        transportStates.clear()
        activeSession = null

        val cid = HcPrefs.getClientId(this)
        if (HcPrefs.isMqttEnabled(this) && HcPrefs.getMqttHost(this).isNotBlank()) {
            val mqtt = Mqtt311Transport(
                host = HcPrefs.getMqttHost(this),
                port = HcPrefs.getMqttPort(this),
                useTls = HcPrefs.isMqttTls(this),
                useWs = HcPrefs.isMqttWs(this),
                username = HcPrefs.getMqttUsername(this),
                password = HcPrefs.getMqttPassword(this),
                topicPrefix = HcPrefs.getMqttPrefix(this),
                clientId = cid,
                listener = this,
            )
            transports[mqtt.name] = mqtt
            mqtt.start()
        }
        if (HcPrefs.isNtfyEnabled(this) && HcPrefs.getNtfyTopic(this).isNotBlank()) {
            val ntfy = NtfyTransport(
                baseUrl = HcPrefs.getNtfyUrl(this),
                baseTopic = HcPrefs.getNtfyTopic(this),
                token = HcPrefs.getNtfyToken(this),
                clientId = cid,
                listener = this,
            )
            transports[ntfy.name] = ntfy
            ntfy.start()
        }
        if (HcPrefs.isTcpEnabled(this) && HcPrefs.getTcpHost(this).isNotBlank()) {
            val tcp = TcpTransport(
                host = HcPrefs.getTcpHost(this),
                port = HcPrefs.getTcpPort(this),
                useTls = HcPrefs.isTcpTls(this),
                clientId = cid,
                listener = this,
            )
            transports[tcp.name] = tcp
            tcp.start()
        }
        publishState()
    }

    private fun sendGadgetBridgeBroadcasts(): Int {
        var sentCount = 0
        val pm = packageManager
        // Send explicit package-targeted foreground broadcasts to every installed GadgetBridge flavor
        // (avoids Android 14+/16 and Vivo background implicit broadcast throttling).
        for (pkg in GB_PACKAGES) {
            val installed = runCatching { pm.getPackageInfo(pkg, 0); true }.getOrDefault(false)
            if (!installed) continue
            runCatching {
                val explicit = Intent(GB_COMMAND_ACTIVITY_SYNC).apply {
                    setPackage(pkg)
                    addFlags(Intent.FLAG_RECEIVER_FOREGROUND or Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
                }
                sendBroadcast(explicit)
                sentCount++
            }.onFailure {
                Log.w(TAG, "Failed explicit ACTIVITY_SYNC to $pkg: ${it.message}")
            }
        }
        // Implicit foreground fallback in case a custom package name is used
        runCatching {
            val implicit = Intent(GB_COMMAND_ACTIVITY_SYNC).apply {
                addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
            }
            sendBroadcast(implicit)
        }
        lastGbPokeTs = System.currentTimeMillis()
        publishState()
        Log.d(TAG, "Poked GadgetBridge ($sentCount explicit package targets + implicit fallback)")
        return sentCount
    }

    /**
     * Pokes GadgetBridge robustly, retries once if no ACTIVITY_SYNC_FINISH ACK arrives within 7s,
     * and waits for GadgetBridge's NewDataReceiver (10s debounce) + HealthConnectSyncWorker flush.
     */
    private suspend fun pokeGadgetBridgeAndAwaitFlush() {
        val waiter = CompletableDeferred<Boolean>()
        gbFinishWaiter = waiter
        sendGadgetBridgeBroadcasts()
        var acked = withTimeoutOrNull(7_000L) { waiter.await() } ?: false
        if (!acked) {
            // Retry once in case BLE/radio or broadcast queue dropped the first poke
            Log.d(TAG, "No ACTIVITY_SYNC_FINISH within 7s -> retrying GadgetBridge poke")
            sendGadgetBridgeBroadcasts()
            acked = withTimeoutOrNull(8_000L) { waiter.await() } ?: false
        }
        gbFinishWaiter = null
        if (acked) {
            // Wait for NewDataReceiver's 10s debounce + HealthConnectSyncWorker write
            delay(13_000L)
        } else {
            // Still give Health Connect a short settle window even if broadcast_activity_sync is off
            delay(6_000L)
        }
    }

    // All automatic triggers share one monotonic deadline. A screen change
    // adjusts the interval without resetting time already spent waiting.
    @Synchronized
    private fun startPeriodicSync(force: Boolean = false, onConnect: Boolean = false) {
        if (!HcPrefs.isServiceEnabled(this)) return
        val screenOff = HcPrefs.isScreenOff(this)
        val decision = schedule.update(
            now = SystemClock.elapsedRealtime(),
            intervalMs = HcPrefs.effectiveMinutes(this, screenOff) * 60_000L,
            screenOff = screenOff,
            force = force,
            onConnect = onConnect,
        )
        if (decision.sync) {
            scope.launch {
                if (!onConnect && HcPrefs.isWakeGadgetBridgeEnabled(this@HcSyncService)) {
                    pokeGadgetBridgeAndAwaitFlush()
                }
                performSync(respectCursors = true)
            }
        }
        val remaining = decision.delayMs
        HcWatchdogReceiver.scheduleNextTick(this, remaining)
        periodicJob?.cancel()
        periodicJob = scope.launch {
            delay(remaining)
            startPeriodicSync()
        }
    }

    private suspend fun performSync(
        respectCursors: Boolean = true,
        lookbackHoursOverride: Int? = null,
        fromOverrideMs: Long? = null,
        toOverrideMs: Long? = null,
        correlationId: String? = null,
        mode: String = "incremental",
    ): Boolean = syncMutex.withLock {
        val pm = getSystemService(POWER_SERVICE) as? PowerManager
        val wakeLock = runCatching {
            pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "TeleGadgetHC::SyncWakeLock")?.apply {
                setReferenceCounted(false)
                acquire(25_000L)
            }
        }.getOrNull()
        _state.value = _state.value.copy(syncing = true)
        try {
            val avail = HealthConnectReader.checkAvailability(this)
            val result = HealthConnectReader.collect(
                ctx = this,
                lookbackHours = lookbackHoursOverride ?: HcPrefs.getLookbackHours(this),
                fromOverrideMs = fromOverrideMs,
                toOverrideMs = toOverrideMs,
                respectCursors = respectCursors,
            )
            _state.value = _state.value.copy(
                hcAvailability = avail,
                grantedPermissions = result.grantedPermissions,
                unsupportedCategories = result.unsupportedCategories,
                backgroundSupported = result.backgroundSupported,
                backgroundGranted = result.backgroundGranted,
                historySupported = result.historySupported,
                historyGranted = result.historyGranted,
                summary = result.summary,
            )

            if (HcPrefs.isE2eEnabled(this)) {
                if (!ensureE2eSession()) return@withLock false
            }

            val snapPayload = buildSnapshotPayload(result.summary, result.grantedPermissions)
            val snapOk = sendInner(
                TeleGadgetProtocol.buildInner(TeleGadgetProtocol.TYPE_SNAPSHOT, snapPayload, correlationId),
                TransportChannel.DATA,
            )

            val maxPerBatch = if (transports.containsKey("ntfy")) 40 else 100
            var totalSent = 0
            for ((dataType, samples) in result.batches) {
                if (samples.isEmpty()) continue
                val chunks = samples.chunked(maxPerBatch)
                var allOk = true
                for ((idx, chunk) in chunks.withIndex()) {
                    val payload = JSONObject().apply {
                        put("device_address", HcPrefs.getDeviceAddress(this@HcSyncService))
                        put("device_name", HcPrefs.getDeviceName(this@HcSyncService))
                        put("data_type", dataType)
                        put("mode", mode)
                        put("batch_index", idx)
                        put("batch_total", chunks.size)
                        put("samples", JSONArray(chunk))
                    }
                    val ok = sendInner(
                        TeleGadgetProtocol.buildInner(TeleGadgetProtocol.TYPE_TELEMETRY_BATCH, payload, correlationId),
                        TransportChannel.DATA,
                    )
                    if (ok) {
                        totalSent += chunk.size
                    } else {
                        allOk = false
                    }
                }
                if (allOk && mode == "incremental") {
                    result.maxTsByType[dataType]?.let { maxTs ->
                        HcPrefs.setCursor(this, dataType, maxTs)
                    }
                }
            }

            if (snapOk) {
                lastSyncTs = System.currentTimeMillis()
                lastSamplesSent = totalSent
                lastError = ""
            } else {
                lastError = "Transport not connected"
            }
            snapOk
        } catch (e: Exception) {
            Log.e(TAG, "Sync failed", e)
            lastError = e.message ?: "Sync error"
            false
        } finally {
            runCatching { if (wakeLock?.isHeld == true) wakeLock.release() }
            _state.value = _state.value.copy(syncing = false)
            publishState()
        }
    }

    private fun buildSnapshotPayload(summary: HcLatestSummary, granted: Set<String>): JSONObject {
        val enabled = HcPrefs.getEnabledCategoryIds(this)
        fun cap(cat: HcCategory) = cat.permission in granted && cat.id in enabled

        val dev = JSONObject().apply {
            put("address", HcPrefs.getDeviceAddress(this@HcSyncService))
            put("name", HcPrefs.getPhoneModel())
            put("alias", HcPrefs.getDeviceName(this@HcSyncService))
            put("device_type", "HEALTH_CONNECT")
            put("manufacturer", Build.MANUFACTURER ?: "Android")
            put("model", Build.MODEL ?: "Phone")
            put("firmware_version", "Android ${Build.VERSION.RELEASE} · Health Connect")
            put("state", "INITIALIZED")
            put("is_connected", true)
            put("is_initialized", true)
            put("rssi", 0)
            put("batteries", JSONArray())
            put(
                "capabilities",
                JSONObject().apply {
                    put("activity_tracking", cap(HcCategory.STEPS))
                    put("heart_rate", cap(HcCategory.HEART_RATE))
                    put("sleep", cap(HcCategory.SLEEP))
                    put("rem_sleep", cap(HcCategory.SLEEP))
                    put("spo2", cap(HcCategory.SPO2))
                    put("hrv", cap(HcCategory.HRV))
                    put("temperature", cap(HcCategory.SKIN_TEMP) || cap(HcCategory.BODY_TEMP) || cap(HcCategory.BASAL_BODY_TEMP))
                    put("respiratory_rate", cap(HcCategory.RESPIRATORY))
                    put("vo2max", cap(HcCategory.VO2_MAX))
                    put("weight", cap(HcCategory.WEIGHT))
                    put("blood_pressure", cap(HcCategory.BLOOD_PRESSURE))
                    put("hydration", cap(HcCategory.HYDRATION))
                    put("altitude", cap(HcCategory.ELEVATION))
                    put("recorded_activities", cap(HcCategory.WORKOUTS))
                }
            )
            put("latest", summary.toLatestJson())
        }
        return JSONObject().apply {
            put("app_version", BuildConfig.VERSION_NAME)
            put("active_transports", JSONArray(transports.keys().toList()))
            put(
                "config",
                JSONObject().apply {
                    put("periodic_interval_minutes", HcPrefs.getIntervalMinutes(this@HcSyncService))
                    put("lookback_hours", HcPrefs.getLookbackHours(this@HcSyncService))
                    put("enabled_data_types", JSONArray(enabled.toList()))
                }
            )
            put("devices", JSONArray().put(dev))
        }
    }

    private suspend fun ensureE2eSession(force: Boolean = false): Boolean {
        if (!HcPrefs.isE2eEnabled(this)) return true
        val existing = activeSession
        if (!force && existing != null && !existing.isExpired()) return true

        return handshakeMutex.withLock {
            val cur = activeSession
            if (!force && cur != null && !cur.isExpired()) return@withLock true

            val cid = HcPrefs.getClientId(this)
            val idKp = HcPrefs.ensureIdentityKeyPair(this)
            val pending = TeleGadgetCrypto.beginHandshake(cid, idKp)
            val waiter = CompletableDeferred<Boolean>()
            pendingHandshake = pending
            handshakeWaiter = waiter

            val env = TeleGadgetProtocol.buildKeyExchange(
                cid,
                pending.sessionId,
                TeleGadgetCrypto.b64Encode(idKp.publicKey),
                TeleGadgetCrypto.b64Encode(pending.clientEphemeral.publicKey),
                BuildConfig.VERSION_NAME,
            )
            if (!sendRaw(TransportChannel.HANDSHAKE, env.toString())) {
                lastError = "No active transport"
                publishState()
                return@withLock false
            }
            val ok = withTimeoutOrNull(12_000L) { waiter.await() } ?: false
            if (!ok) lastError = "E2E handshake failed ($tofuStatus)"
            publishState()
            ok
        }
    }

    private fun sendInner(inner: JSONObject, ch: TransportChannel): Boolean {
        val cid = HcPrefs.getClientId(this)
        val e2e = HcPrefs.isE2eEnabled(this)
        val sess = activeSession
        if (e2e && sess == null) return false
        return sendRaw(ch, TeleGadgetProtocol.wrapAppMessage(cid, inner, sess, e2e).toString())
    }

    private fun sendRaw(ch: TransportChannel, json: String): Boolean {
        var any = false
        for (name in listOf("mqtt", "tcp", "ntfy")) {
            val t = transports[name] ?: continue
            if (t.isConnected || name == "ntfy") {
                if (t.send(ch, json)) any = true
            }
        }
        return any
    }

    override fun onTransportStateChanged(name: String, connected: Boolean, detail: String) {
        transportStates[name] = connected to detail
        publishState()
        if (connected) {
            scope.launch {
                if (!HcPrefs.isE2eEnabled(this@HcSyncService) || ensureE2eSession()) {
                    startPeriodicSync(onConnect = true)
                }
            }
        }
    }

    override fun onTransportMessage(name: String, envelope: JSONObject) {
        val mid = envelope.optString("msg_id")
        if (mid.isNotEmpty() && !seenMsgIds.add(mid)) return
        scope.launch { handleInbound(envelope) }
    }

    private suspend fun handleInbound(envelope: JSONObject) {
        val type = envelope.optString("type")
        val enc = envelope.optString("enc", "none")
        val body = envelope.optJSONObject("body") ?: JSONObject()

        when (type) {
            TeleGadgetProtocol.TYPE_KEY_ACK -> {
                handleKeyAck(body)
                return
            }
            TeleGadgetProtocol.TYPE_PING -> {
                val pong = TeleGadgetProtocol.buildPlainEnvelope(
                    HcPrefs.getClientId(this),
                    TeleGadgetProtocol.TYPE_PONG,
                    JSONObject().put("nonce", body.optString("nonce")),
                )
                sendRaw(TransportChannel.RESPONSE, pong.toString())
                return
            }
            TeleGadgetProtocol.TYPE_ERROR -> {
                val code = body.optString("code")
                if (code == "session_unknown" || code == "decrypt_failed") {
                    activeSession = null
                    ensureE2eSession(force = true)
                }
                return
            }
        }

        val inner = if (enc == "e2e" || type == TeleGadgetProtocol.TYPE_ENCRYPTED) {
            val sess = activeSession ?: run {
                ensureE2eSession(force = true)
                return
            }
            try {
                TeleGadgetCrypto.decryptFromServer(sess, body)
            } catch (e: Exception) {
                Log.w(TAG, "Decrypt failed: ${e.message}")
                activeSession = null
                ensureE2eSession(force = true)
                return
            }
        } else {
            if (HcPrefs.isE2eEnabled(this)) return
            JSONObject().apply {
                put("type", type)
                put("msg_id", envelope.optString("msg_id"))
                put("payload", body.optJSONObject("payload") ?: body)
            }
        }

        if (inner.optString("type") == TeleGadgetProtocol.TYPE_COMMAND) {
            handleCommand(inner.optString("msg_id"), inner.optJSONObject("payload") ?: JSONObject())
        }
    }

    private fun handleKeyAck(body: JSONObject) {
        val pending = pendingHandshake ?: return
        if (body.optString("session_id") != pending.sessionId) return
        if (body.optString("tofu_status") == "rejected_mismatch") {
            tofuStatus = "server_rejected"
            handshakeWaiter?.complete(false)
            publishState()
            return
        }
        val srvPubB64 = body.optString("identity_pub")
        val srvEphB64 = body.optString("ephemeral_pub")
        if (srvPubB64.isBlank() || srvEphB64.isBlank()) {
            handshakeWaiter?.complete(false)
            return
        }
        val pinned = HcPrefs.getPinnedServerPubB64(this)
        if (pinned.isNullOrBlank()) {
            HcPrefs.savePinnedServerPub(this, srvPubB64)
            tofuStatus = "trusted_new"
        } else if (pinned != srvPubB64) {
            tofuStatus = "rejected_mismatch"
            lastError = "Server TOFU key mismatch"
            handshakeWaiter?.complete(false)
            publishState()
            return
        } else {
            tofuStatus = "trusted_known"
        }
        activeSession = TeleGadgetCrypto.completeHandshake(
            pending,
            body.optString("server_id", "server"),
            TeleGadgetCrypto.b64Decode(srvPubB64),
            TeleGadgetCrypto.b64Decode(srvEphB64),
        )
        pendingHandshake = null
        lastError = ""
        handshakeWaiter?.complete(true)
        publishState()
    }

    private suspend fun handleCommand(corrId: String, payload: JSONObject) {
        val cmd = payload.optString("command")
        val params = payload.optJSONObject("params") ?: JSONObject()
        val respPayload = JSONObject().put("command", cmd)
        when (cmd) {
            "sync", "get_status", "get_snapshot", "list_devices" -> {
                if (cmd == "sync" && HcPrefs.isWakeGadgetBridgeEnabled(this)) {
                    pokeGadgetBridgeAndAwaitFlush()
                }
                val ok = performSync(respectCursors = true, correlationId = corrId)
                respPayload.put("status", if (ok) "ok" else "error")
                    .put("message", if (ok) "Health Connect synced" else lastError)
            }
            "get_history" -> {
                val now = System.currentTimeMillis()
                val fromTs = params.optLong("from_ts", now - 48L * 3_600_000L)
                val toTs = params.optLong("to_ts", now)
                val ok = performSync(
                    respectCursors = false,
                    fromOverrideMs = fromTs,
                    toOverrideMs = toTs,
                    correlationId = corrId,
                    mode = "history",
                )
                respPayload.put("status", if (ok) "ok" else "error")
                    .put("message", if (ok) "History exported" else lastError)
            }
            "set_config" -> {
                if (params.has("periodic_interval_minutes")) {
                    HcPrefs.setIntervalMinutes(this, params.optInt("periodic_interval_minutes"))
                    startPeriodicSync()
                    HcSyncWorker.schedule(this)
                }
                if (params.has("lookback_hours")) {
                    HcPrefs.setLookbackHours(this, params.optInt("lookback_hours"))
                }
                respPayload.put("status", "ok").put("message", "Updated Health Connect config")
            }
            "reset_cursors" -> {
                val hours = params.optInt("lookback_hours", HcPrefs.getLookbackHours(this))
                HcPrefs.resetAllCursors(this, System.currentTimeMillis() - hours * 3_600_000L)
                respPayload.put("status", "ok").put("message", "Reset cursors ($hours h)")
            }
            else -> {
                respPayload.put("status", "unsupported").put("message", "Unsupported command: $cmd")
            }
        }
        sendInner(
            TeleGadgetProtocol.buildInner(TeleGadgetProtocol.TYPE_COMMAND_RESPONSE, respPayload, corrId),
            TransportChannel.RESPONSE,
        )
    }

    private fun publishState() {
        val anyConn = transportStates.values.any { it.first }
        val detail = transportStates.entries.joinToString(" · ") { "${it.key.uppercase()}: ${it.value.second}" }
            .ifEmpty { "Connecting…" }
        val cur = _state.value
        _state.value = cur.copy(
            running = true,
            connected = anyConn,
            transportDetail = detail,
            activeTransports = transports.keys.sorted(),
            e2eActive = activeSession != null,
            tofuStatus = tofuStatus,
            lastSyncTs = lastSyncTs,
            lastSamplesSent = lastSamplesSent,
            lastGbPokeTs = lastGbPokeTs,
            lastGbFinishTs = lastGbFinishTs,
            lastError = lastError,
        )
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val txt = buildString {
            append(if (anyConn) "Connected" else "Connecting")
            if (cur.summary.stepsToday > 0) append(" · ${cur.summary.stepsToday} steps")
            cur.summary.heartRateBpm?.let { append(" · $it bpm") }
            cur.summary.spo2Percent?.let { append(" · SpO2 $it%") }
        }
        nm.notify(NOTIF_ID, buildNotification(txt))
    }

    private fun createChannel() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val ch = NotificationChannel(CHANNEL_ID, "TeleGadget Health Connect", NotificationManager.IMPORTANCE_LOW)
        nm.createNotificationChannel(ch)
    }

    private fun buildNotification(text: String): Notification {
        val pi = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle("TeleGadget HC")
            .setContentText(text)
            .setContentIntent(pi)
            .setOngoing(true)
            .build()
    }
}
