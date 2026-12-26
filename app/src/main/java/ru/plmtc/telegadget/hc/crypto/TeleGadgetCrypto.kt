package ru.plmtc.telegadget.hc.crypto

import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

object TeleGadgetCrypto {
    const val CIPHER_SUITE = "x25519-hkdf-sha256-aes256gcm"
    const val DIR_C2S = "c2s"
    const val DIR_S2C = "s2c"
    private val PREFIX_C2S = "TGC1".toByteArray(Charsets.US_ASCII)
    private val PREFIX_S2C = "TGS1".toByteArray(Charsets.US_ASCII)
    private val HANDSHAKE_DOMAIN = "telegadget-v1-handshake".toByteArray(Charsets.UTF_8)
    private val INFO_C2S = "tg/1/c2s".toByteArray(Charsets.UTF_8)
    private val INFO_S2C = "tg/1/s2c".toByteArray(Charsets.UTF_8)
    private const val GZIP_THRESHOLD_BYTES = 512
    private const val REPLAY_WINDOW_SIZE = 128L

    data class PendingHandshake(
        val sessionId: String,
        val clientId: String,
        val clientIdentity: X25519.KeyPair,
        val clientEphemeral: X25519.KeyPair,
    )

    class E2eSession(
        val sessionId: String,
        val clientId: String,
        val serverId: String,
        val serverIdentityPub: ByteArray,
        val c2sKey: ByteArray,
        val s2cKey: ByteArray,
        val createdAtMs: Long = System.currentTimeMillis(),
    ) {
        private val outSeq = AtomicLong(0)
        private val lock = Any()
        private var maxInSeq = 0L
        private val seenInSeq = HashSet<Long>()

        fun nextOutSeq(): Long = outSeq.incrementAndGet()
        fun isExpired(): Boolean = outSeq.get() >= (1L shl 31) || (System.currentTimeMillis() - createdAtMs) > 86_400_000L

        fun checkInSeq(seq: Long): Boolean {
            if (seq <= 0L) return false
            synchronized(lock) {
                if (seq in seenInSeq) return false
                if (maxInSeq > REPLAY_WINDOW_SIZE && seq < maxInSeq - REPLAY_WINDOW_SIZE) return false
                seenInSeq.add(seq)
                if (seq > maxInSeq) {
                    maxInSeq = seq
                    seenInSeq.removeAll { it < maxInSeq - REPLAY_WINDOW_SIZE }
                }
                return true
            }
        }
    }

    fun b64Encode(data: ByteArray): String = Base64.getEncoder().encodeToString(data)
    fun b64Decode(s: String): ByteArray = Base64.getDecoder().decode(s.trim())

    fun fingerprint(pub: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(pub).take(8).joinToString(":") { "%02X".format(it) }

    fun beginHandshake(clientId: String, identity: X25519.KeyPair): PendingHandshake {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        val sid = bytes.joinToString("") { "%02x".format(it) }
        return PendingHandshake(sid, clientId, identity, X25519.generateKeyPair())
    }

    fun completeHandshake(
        pending: PendingHandshake,
        serverId: String,
        serverIdPub: ByteArray,
        serverEphPub: ByteArray,
    ): E2eSession {
        val dh1 = X25519.scalarMult(pending.clientIdentity.privateKey, serverIdPub)
        val dh2 = X25519.scalarMult(pending.clientEphemeral.privateKey, serverEphPub)
        val dh3 = X25519.scalarMult(pending.clientEphemeral.privateKey, serverIdPub)
        check(!X25519.isAllZero(dh1) && !X25519.isAllZero(dh2) && !X25519.isAllZero(dh3))

        val ikm = dh1 + dh2 + dh3
        val md = MessageDigest.getInstance("SHA-256")
        md.update(HANDSHAKE_DOMAIN)
        md.update(pending.clientId.toByteArray(Charsets.UTF_8))
        md.update(pending.sessionId.toByteArray(Charsets.UTF_8))
        md.update(pending.clientIdentity.publicKey)
        md.update(pending.clientEphemeral.publicKey)
        md.update(serverIdPub)
        md.update(serverEphPub)
        val prk = hkdfExtract(md.digest(), ikm)
        val c2s = hkdfExpand(prk, INFO_C2S, 32)
        val s2c = hkdfExpand(prk, INFO_S2C, 32)
        return E2eSession(pending.sessionId, pending.clientId, serverId, serverIdPub.copyOf(), c2s, s2c)
    }

    private fun hkdfExtract(salt: ByteArray, ikm: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(salt, "HmacSHA256"))
        return mac.doFinal(ikm)
    }

    private fun hkdfExpand(prk: ByteArray, info: ByteArray, length: Int): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(prk, "HmacSHA256"))
        val out = ByteArray(length)
        var t = ByteArray(0)
        var offset = 0
        var c = 1
        while (offset < length) {
            mac.reset(); mac.update(t); mac.update(info); mac.update(c.toByte())
            t = mac.doFinal()
            val n = minOf(t.size, length - offset)
            System.arraycopy(t, 0, out, offset, n)
            offset += n; c++
        }
        return out
    }

    fun encryptForServer(session: E2eSession, inner: JSONObject): JSONObject {
        val seq = session.nextOutSeq()
        val raw = inner.toString().toByteArray(Charsets.UTF_8)
        val useGzip = raw.size > GZIP_THRESHOLD_BYTES
        val payload = if (useGzip) gzip(raw) else raw
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(session.c2sKey, "AES"), GCMParameterSpec(128, nonce(DIR_C2S, seq)))
        cipher.updateAAD(aad(session.clientId, session.sessionId, DIR_C2S, seq))
        val ct = cipher.doFinal(payload)
        return JSONObject().apply {
            put("session_id", session.sessionId)
            put("dir", DIR_C2S)
            put("seq", seq)
            put("comp", if (useGzip) "gzip" else "none")
            put("ct", b64Encode(ct))
        }
    }

    fun decryptFromServer(session: E2eSession, body: JSONObject): JSONObject {
        require(body.getString("session_id") == session.sessionId)
        val dir = body.getString("dir")
        require(dir == DIR_S2C)
        val seq = body.getLong("seq")
        require(session.checkInSeq(seq)) { "Replayed seq $seq" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(session.s2cKey, "AES"), GCMParameterSpec(128, nonce(dir, seq)))
        cipher.updateAAD(aad(session.clientId, session.sessionId, dir, seq))
        val dec = cipher.doFinal(b64Decode(body.getString("ct")))
        val plain = if (body.optString("comp", "none") == "gzip") gunzip(dec) else dec
        return JSONObject(String(plain, Charsets.UTF_8))
    }

    private fun nonce(dir: String, seq: Long): ByteArray =
        ByteBuffer.allocate(12).order(ByteOrder.BIG_ENDIAN)
            .put(if (dir == DIR_C2S) PREFIX_C2S else PREFIX_S2C)
            .putLong(seq)
            .array()

    private fun aad(cid: String, sid: String, dir: String, seq: Long): ByteArray =
        "tg/1|$cid|$sid|$dir|$seq".toByteArray(Charsets.UTF_8)

    fun gzip(data: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(data) }
        return out.toByteArray()
    }

    fun gunzip(data: ByteArray): ByteArray =
        GZIPInputStream(ByteArrayInputStream(data)).use { it.readBytes() }
}
