package ru.plmtc.telegadget.hc.transport

import org.json.JSONObject
import ru.plmtc.telegadget.hc.protocol.TeleGadgetProtocol
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

class TcpTransport(
    private val host: String,
    private val port: Int,
    private val useTls: Boolean,
    private val clientId: String,
    private val listener: TransportListener,
) : TeleGadgetTransport {
    override val name = "tcp"
    private val running = AtomicBoolean(false)
    private val connected = AtomicBoolean(false)
    override val isConnected get() = connected.get()
    private val writeLock = Any()

    @Volatile private var sock: Socket? = null
    @Volatile private var out: DataOutputStream? = null
    @Volatile private var loopThread: Thread? = null
    @Volatile private var pingThread: Thread? = null

    override fun start() {
        if (host.isBlank()) {
            listener.onTransportStateChanged(name, false, "Host empty")
            return
        }
        if (!running.compareAndSet(false, true)) return
        loopThread = Thread({ loop() }, "TGWear-TCP").apply { isDaemon = true; start() }
    }

    override fun stop() {
        if (!running.compareAndSet(true, false)) return
        close(); loopThread?.interrupt(); pingThread?.interrupt()
        listener.onTransportStateChanged(name, false, "Stopped")
    }

    override fun send(channel: TransportChannel, envelopeJson: String): Boolean {
        val o = out ?: return false
        if (!connected.get()) return false
        val bytes = envelopeJson.toByteArray(Charsets.UTF_8)
        return try {
            synchronized(writeLock) { o.writeInt(bytes.size); o.write(bytes); o.flush() }
            true
        } catch (_: Exception) { close(); false }
    }

    private fun loop() {
        var backoff = 2_000L
        while (running.get()) {
            try {
                val raw = Socket()
                raw.connect(InetSocketAddress(host, port), 15_000)
                val s: Socket = if (useTls) {
                    val ssl = (SSLSocketFactory.getDefault() as SSLSocketFactory).createSocket(raw, host, port, true) as SSLSocket
                    val params = ssl.sslParameters
                    params.endpointIdentificationAlgorithm = "HTTPS"
                    params.serverNames = listOf(SNIHostName(host))
                    ssl.sslParameters = params
                    ssl.startHandshake()
                    ssl
                } else raw
                s.soTimeout = 120_000
                sock = s
                val input = DataInputStream(BufferedInputStream(s.getInputStream()))
                out = DataOutputStream(BufferedOutputStream(s.getOutputStream()))
                connected.set(true); backoff = 2_000L
                listener.onTransportStateChanged(name, true, "Connected $host:$port")

                pingThread?.interrupt()
                pingThread = Thread({
                    while (running.get() && connected.get()) {
                        try {
                            Thread.sleep(45_000L)
                            if (!running.get() || !connected.get()) break
                            val ping = TeleGadgetProtocol.buildPlainEnvelope(clientId, TeleGadgetProtocol.TYPE_PING, JSONObject().put("nonce", TeleGadgetProtocol.newMsgId()))
                            if (!send(TransportChannel.RESPONSE, ping.toString())) break
                        } catch (_: Exception) { break }
                    }
                }, "TGWear-TCP-Ping").apply { isDaemon = true; start() }

                while (running.get()) {
                    val len = try { input.readInt() } catch (_: EOFException) { break }
                    if (len <= 0 || len > 4 * 1024 * 1024) throw IOException("Bad len $len")
                    val buf = ByteArray(len)
                    input.readFully(buf)
                    try { listener.onTransportMessage(name, JSONObject(String(buf, Charsets.UTF_8))) } catch (_: Exception) {}
                }
            } catch (e: Exception) {
                if (running.get()) listener.onTransportStateChanged(name, false, e.message ?: "Error")
            } finally {
                close()
            }
            if (!running.get()) break
            try { Thread.sleep(backoff) } catch (_: InterruptedException) { break }
            backoff = (backoff * 2).coerceAtMost(60_000L)
        }
    }

    private fun close() {
        connected.set(false)
        try { out?.close() } catch (_: Exception) {}
        try { sock?.close() } catch (_: Exception) {}
        out = null; sock = null
    }
}
