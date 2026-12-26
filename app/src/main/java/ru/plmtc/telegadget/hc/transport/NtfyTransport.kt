package ru.plmtc.telegadget.hc.transport

import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import ru.plmtc.telegadget.hc.protocol.TeleGadgetProtocol
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class NtfyTransport(
    private val baseUrl: String,
    private val baseTopic: String,
    private val token: String,
    private val clientId: String,
    private val listener: TransportListener,
) : TeleGadgetTransport {
    override val name = "ntfy"
    private val running = AtomicBoolean(false)
    private val connected = AtomicBoolean(false)
    override val isConnected get() = connected.get()
    private val reassembler = TeleGadgetProtocol.ChunkReassembler()
    @Volatile private var sseThread: Thread? = null
    @Volatile private var call: Call? = null
    @Volatile private var lastId: String? = null

    private val pubClient = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).build()
    private val sseClient = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(0, TimeUnit.MILLISECONDS).build()

    override fun start() {
        if (baseTopic.isBlank()) {
            listener.onTransportStateChanged(name, false, "Topic empty")
            return
        }
        if (!running.compareAndSet(false, true)) return
        sseThread = Thread({ sseLoop() }, "TGWear-Ntfy").apply { isDaemon = true; start() }
    }

    override fun stop() {
        if (!running.compareAndSet(true, false)) return
        call?.cancel(); sseThread?.interrupt(); connected.set(false)
        listener.onTransportStateChanged(name, false, "Stopped")
    }

    override fun send(channel: TransportChannel, envelopeJson: String): Boolean {
        if (baseTopic.isBlank()) return false
        val url = "${baseUrl.trimEnd('/')}/${baseTopic.trim('/')}-up"
        val mt = "text/plain; charset=utf-8".toMediaType()
        for (frame in TeleGadgetProtocol.encodeForNtfy(clientId, envelopeJson)) {
            val req = Request.Builder().url(url).post(frame.toRequestBody(mt)).header("X-Title", "tg1").apply { auth(this) }.build()
            try {
                pubClient.newCall(req).execute().use { if (!it.isSuccessful) return false }
            } catch (_: Exception) { return false }
        }
        return true
    }

    private fun sseLoop() {
        var backoff = 2_000L
        while (running.get()) {
            try {
                val base = "${baseUrl.trimEnd('/')}/${baseTopic.trim('/')}-down/sse"
                val url = if (!lastId.isNullOrBlank()) "$base?since=$lastId" else base
                val req = Request.Builder().url(url).header("Accept", "text/event-stream").apply { auth(this) }.build()
                val c = sseClient.newCall(req)
                call = c
                c.execute().use { resp ->
                    if (!resp.isSuccessful) throw RuntimeException("HTTP ${resp.code}")
                    connected.set(true); backoff = 2_000L
                    listener.onTransportStateChanged(name, true, "Connected $baseTopic")
                    BufferedReader(InputStreamReader(resp.body!!.byteStream())).use { br ->
                        while (running.get()) {
                            val line = br.readLine() ?: break
                            if (line.startsWith("data:")) {
                                val raw = line.removePrefix("data:").trim()
                                if (raw.isNotEmpty()) parseEvent(raw)
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                connected.set(false)
                if (running.get()) listener.onTransportStateChanged(name, false, e.message ?: "Error")
            } finally {
                connected.set(false); call = null
            }
            if (!running.get()) break
            try { Thread.sleep(backoff) } catch (_: InterruptedException) { break }
            backoff = (backoff * 2).coerceAtMost(60_000L)
        }
    }

    private fun parseEvent(raw: String) {
        try {
            val obj = JSONObject(raw)
            obj.optString("id").takeIf { it.isNotEmpty() }?.let { lastId = it }
            if (obj.optString("event") != "message") return
            val env = reassembler.feed(obj.optString("message")) ?: return
            val cid = env.optString("client_id")
            if (cid.isNotEmpty() && cid != clientId) return
            listener.onTransportMessage(name, env)
        } catch (_: Exception) {}
    }

    private fun auth(b: Request.Builder) {
        val t = token.trim()
        if (t.isEmpty()) return
        b.header("Authorization", if (t.startsWith("Bearer ", true) || t.startsWith("Basic ", true)) t else "Bearer $t")
    }
}
