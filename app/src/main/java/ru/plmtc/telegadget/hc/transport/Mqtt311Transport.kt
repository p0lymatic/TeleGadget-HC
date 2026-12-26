package ru.plmtc.telegadget.hc.transport

import android.util.Log
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

class Mqtt311Transport(
    private val host: String,
    private val port: Int,
    private val useTls: Boolean,
    private val useWs: Boolean,
    private val username: String,
    private val password: String,
    private val topicPrefix: String,
    private val clientId: String,
    private val listener: TransportListener,
) : TeleGadgetTransport {
    companion object {
        private const val TAG = "TGWear-MQTT"
        private const val KEEPALIVE_SEC = 60
        private const val PING_INTERVAL_MS = 45_000L
        private const val PUBACK_TIMEOUT_MS = 10_000L
        private const val MAX_PKT = 4 * 1024 * 1024
        private const val PKT_CONNECT = 1
        private const val PKT_CONNACK = 2
        private const val PKT_PUBLISH = 3
        private const val PKT_PUBACK = 4
        private const val PKT_SUBSCRIBE = 8
        private const val PKT_SUBACK = 9
        private const val PKT_PINGREQ = 12
        private const val PKT_PINGRESP = 13
        private const val PKT_DISCONNECT = 14
    }

    override val name = "mqtt"
    private val running = AtomicBoolean(false)
    private val connected = AtomicBoolean(false)
    override val isConnected get() = connected.get()

    private val pktIdGen = AtomicInteger(1)
    private val pendingAcks = ConcurrentHashMap<Int, CompletableFuture<Boolean>>()
    private val writeLock = Any()

    @Volatile private var socket: Socket? = null
    @Volatile private var outStream: OutputStream? = null
    @Volatile private var ws: WebSocket? = null
    @Volatile private var writeFn: ((ByteArray) -> Unit)? = null
    @Volatile private var loopThread: Thread? = null
    @Volatile private var pingThread: Thread? = null

    private val okHttp = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(30, TimeUnit.SECONDS)
        .build()

    private fun topicFor(ch: TransportChannel) = when (ch) {
        TransportChannel.HANDSHAKE -> "$topicPrefix/$clientId/up/handshake"
        TransportChannel.DATA -> "$topicPrefix/$clientId/up/data"
        TransportChannel.RESPONSE -> "$topicPrefix/$clientId/up/resp"
    }

    override fun start() {
        if (host.isBlank()) {
            listener.onTransportStateChanged(name, false, "Host empty")
            return
        }
        if (!running.compareAndSet(false, true)) return
        loopThread = Thread({ reconnectLoop() }, "TGWear-MQTT").apply { isDaemon = true; start() }
    }

    override fun stop() {
        if (!running.compareAndSet(true, false)) return
        closeQuietly(true)
        loopThread?.interrupt()
        pingThread?.interrupt()
        failAcks()
        setConn(false, "Stopped")
    }

    override fun send(channel: TransportChannel, envelopeJson: String): Boolean {
        if (!connected.get()) return false
        return publish(topicFor(channel), envelopeJson.toByteArray(Charsets.UTF_8), 1, false)
    }

    private fun setConn(ok: Boolean, detail: String) {
        connected.set(ok)
        listener.onTransportStateChanged(name, ok, detail)
    }

    private fun reconnectLoop() {
        var backoff = 2_000L
        while (running.get()) {
            try {
                listener.onTransportStateChanged(name, false, "Connecting $host:$port...")
                if (useWs) runWs() else runTcp()
                backoff = 2_000L
            } catch (e: Exception) {
                if (running.get()) {
                    Log.w(TAG, "MQTT error: ${e.message}")
                    setConn(false, e.message ?: "Error")
                }
            } finally {
                closeQuietly(false)
                failAcks()
            }
            if (!running.get()) break
            try { Thread.sleep(backoff) } catch (_: InterruptedException) { break }
            backoff = (backoff * 2).coerceAtMost(60_000L)
        }
    }

    private fun runTcp() {
        val raw = Socket()
        raw.connect(InetSocketAddress(host, port), 15_000)
        val sock: Socket = if (useTls) {
            val ssl = (SSLSocketFactory.getDefault() as SSLSocketFactory).createSocket(raw, host, port, true) as SSLSocket
            val params = ssl.sslParameters
            params.endpointIdentificationAlgorithm = "HTTPS"
            params.serverNames = listOf(SNIHostName(host))
            ssl.sslParameters = params
            ssl.startHandshake()
            ssl
        } else raw
        sock.soTimeout = KEEPALIVE_SEC * 2000
        socket = sock
        val input = BufferedInputStream(sock.getInputStream())
        val output = BufferedOutputStream(sock.getOutputStream())
        outStream = output
        runSession({ readPacket(input) }) { bytes ->
            synchronized(writeLock) { output.write(bytes); output.flush() }
        }
    }

    private fun runWs() {
        val scheme = if (useTls) "wss" else "ws"
        val incoming = LinkedBlockingQueue<ByteArray>()
        val closed = CompletableFuture<Throwable?>()
        val opened = CompletableFuture<WebSocket>()
        val req = Request.Builder().url("$scheme://$host:$port/mqtt").header("Sec-WebSocket-Protocol", "mqtt").build()
        val sock = okHttp.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(w: WebSocket, r: Response) { opened.complete(w) }
            override fun onMessage(w: WebSocket, bytes: ByteString) { incoming.offer(bytes.toByteArray()) }
            override fun onClosed(w: WebSocket, code: Int, reason: String) { closed.complete(EOFException("Closed")) }
            override fun onFailure(w: WebSocket, t: Throwable, r: Response?) {
                if (!opened.isDone) opened.completeExceptionally(t); closed.complete(t)
            }
        })
        ws = sock
        opened.get(15, TimeUnit.SECONDS)
        val stream = object : InputStream() {
            var buf = ByteArray(0); var pos = 0
            override fun read(): Int { val a = ByteArray(1); return if (read(a, 0, 1) <= 0) -1 else a[0].toInt() and 0xFF }
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                while (pos >= buf.size) {
                    if (closed.isDone && incoming.isEmpty()) return -1
                    buf = incoming.poll(KEEPALIVE_SEC * 2L, TimeUnit.SECONDS) ?: throw IOException("WS timeout")
                    pos = 0
                }
                val n = minOf(len, buf.size - pos)
                System.arraycopy(buf, pos, b, off, n); pos += n; return n
            }
        }
        runSession({ readPacket(stream) }) { bytes ->
            synchronized(writeLock) { if (!sock.send(bytes.toByteString(0, bytes.size))) throw IOException("WS send failed") }
        }
    }

    private fun runSession(readFn: () -> Pair<Int, ByteArray>?, rawWrite: (ByteArray) -> Unit) {
        writeFn = rawWrite
        val presTopic = "$topicPrefix/$clientId/presence"
        val lwt = JSONObject().put("online", false).put("client_id", clientId).toString().toByteArray()
        rawWrite(encodeConnect(clientId, username, password, presTopic, lwt))

        val (hdr, body) = readFn() ?: throw EOFException("Closed before CONNACK")
        if (((hdr ushr 4) and 0xF) != PKT_CONNACK || body.size < 2 || (body[1].toInt() and 0xFF) != 0) {
            throw IOException("CONNACK failed: rc=${body.getOrNull(1)?.toInt()}")
        }

        rawWrite(encodeSubscribe(nextId(), "$topicPrefix/$clientId/down/#", 1))
        setConn(true, "Connected $host:$port")
        publish(presTopic, JSONObject().put("online", true).put("client_id", clientId).put("ts", System.currentTimeMillis()).toString().toByteArray(), 1, true)

        pingThread?.interrupt()
        pingThread = Thread({
            while (running.get() && connected.get()) {
                try {
                    Thread.sleep(PING_INTERVAL_MS)
                    if (!running.get() || !connected.get()) break
                    rawWrite(byteArrayOf((PKT_PINGREQ shl 4).toByte(), 0))
                } catch (_: Exception) { break }
            }
        }, "TGWear-MQTT-Ping").apply { isDaemon = true; start() }

        while (running.get()) {
            val pkt = readFn() ?: throw EOFException("Stream closed")
            handlePacket(pkt.first, pkt.second, rawWrite)
        }
    }

    private fun handlePacket(hdr: Int, payload: ByteArray, rawWrite: (ByteArray) -> Unit) {
        when ((hdr ushr 4) and 0xF) {
            PKT_PUBLISH -> {
                val qos = (hdr ushr 1) and 3
                if (payload.size < 2) return
                val tLen = ((payload[0].toInt() and 0xFF) shl 8) or (payload[1].toInt() and 0xFF)
                var pos = 2 + tLen
                if (pos > payload.size) return
                var pid = -1
                if (qos > 0) {
                    if (pos + 2 > payload.size) return
                    pid = ((payload[pos].toInt() and 0xFF) shl 8) or (payload[pos + 1].toInt() and 0xFF)
                    pos += 2
                }
                val msg = String(payload, pos, payload.size - pos, Charsets.UTF_8)
                if (qos == 1 && pid >= 0) {
                    try { rawWrite(byteArrayOf((PKT_PUBACK shl 4).toByte(), 2, (pid ushr 8).toByte(), pid.toByte())) } catch (_: Exception) {}
                }
                try { listener.onTransportMessage(name, JSONObject(msg)) } catch (_: Exception) {}
            }
            PKT_PUBACK -> {
                if (payload.size >= 2) {
                    val pid = ((payload[0].toInt() and 0xFF) shl 8) or (payload[1].toInt() and 0xFF)
                    pendingAcks.remove(pid)?.complete(true)
                }
            }
            PKT_SUBACK, PKT_PINGRESP -> Unit
        }
    }

    private fun publish(topic: String, payload: ByteArray, qos: Int, retain: Boolean): Boolean {
        val w = writeFn ?: return false
        val pid = if (qos > 0) nextId() else 0
        val fut = if (qos == 1) CompletableFuture<Boolean>().also { pendingAcks[pid] = it } else null
        return try {
            w(encodePublish(topic, payload, qos, retain, pid))
            fut?.get(PUBACK_TIMEOUT_MS, TimeUnit.MILLISECONDS) ?: true
        } catch (_: Exception) {
            if (pid > 0) pendingAcks.remove(pid)
            false
        }
    }

    private fun closeQuietly(sendDisc: Boolean) {
        if (sendDisc) try { writeFn?.invoke(byteArrayOf((PKT_DISCONNECT shl 4).toByte(), 0)) } catch (_: Exception) {}
        writeFn = null
        try { outStream?.close() } catch (_: Exception) {}
        try { socket?.close() } catch (_: Exception) {}
        try { ws?.close(1000, "stop") } catch (_: Exception) {}
        outStream = null; socket = null; ws = null; connected.set(false)
    }

    private fun failAcks() { pendingAcks.values.forEach { it.complete(false) }; pendingAcks.clear() }
    private fun nextId(): Int = pktIdGen.updateAndGet { if (it >= 65535) 1 else it + 1 }

    private fun readPacket(input: InputStream): Pair<Int, ByteArray>? {
        val first = input.read()
        if (first < 0) return null
        var mult = 1; var rem = 0; var c = 0
        while (true) {
            val b = input.read()
            if (b < 0) throw EOFException()
            rem += (b and 127) * mult
            if ((b and 128) == 0) break
            mult *= 128; if (++c > 3) throw IOException("Bad len")
        }
        if (rem > MAX_PKT) throw IOException("Too big")
        val body = ByteArray(rem)
        if (rem > 0) DataInputStream(input).readFully(body)
        return first to body
    }

    private fun encodeConnect(cid: String, user: String, pass: String, willT: String, willP: ByteArray): ByteArray {
        val b = ByteArrayOutputStream()
        wStr(b, "MQTT"); b.write(4)
        var f = 0x02 or 0x04 or (1 shl 3) or 0x20
        val hu = user.isNotEmpty(); val hp = hu && pass.isNotEmpty()
        if (hu) f = f or 0x80; if (hp) f = f or 0x40
        b.write(f); b.write(KEEPALIVE_SEC ushr 8); b.write(KEEPALIVE_SEC)
        wStr(b, cid); wStr(b, willT); wBytes(b, willP)
        if (hu) wStr(b, user); if (hp) wStr(b, pass)
        return wrap(PKT_CONNECT shl 4, b.toByteArray())
    }

    private fun encodeSubscribe(pid: Int, filter: String, qos: Int): ByteArray {
        val b = ByteArrayOutputStream()
        b.write(pid ushr 8); b.write(pid); wStr(b, filter); b.write(qos)
        return wrap((PKT_SUBSCRIBE shl 4) or 2, b.toByteArray())
    }

    private fun encodePublish(topic: String, payload: ByteArray, qos: Int, retain: Boolean, pid: Int): ByteArray {
        val b = ByteArrayOutputStream()
        wStr(b, topic)
        if (qos > 0) { b.write(pid ushr 8); b.write(pid) }
        b.write(payload)
        return wrap((PKT_PUBLISH shl 4) or (qos shl 1) or (if (retain) 1 else 0), b.toByteArray())
    }

    private fun wrap(hdr: Int, body: ByteArray): ByteArray {
        val o = ByteArrayOutputStream(body.size + 5); o.write(hdr)
        var x = body.size
        do { var d = x % 128; x /= 128; if (x > 0) d = d or 0x80; o.write(d) } while (x > 0)
        o.write(body); return o.toByteArray()
    }
    private fun wStr(o: ByteArrayOutputStream, s: String) = wBytes(o, s.toByteArray(Charsets.UTF_8))
    private fun wBytes(o: ByteArrayOutputStream, a: ByteArray) { o.write(a.size ushr 8); o.write(a.size); o.write(a) }
}
