package ru.plmtc.telegadget.hc.protocol

import org.json.JSONArray
import org.json.JSONObject
import ru.plmtc.telegadget.hc.crypto.TeleGadgetCrypto
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

object TeleGadgetProtocol {
    const val VERSION = 1
    const val TYPE_KEY_EXCHANGE = "key_exchange"
    const val TYPE_KEY_ACK = "key_ack"
    const val TYPE_ENCRYPTED = "encrypted"
    const val TYPE_SNAPSHOT = "snapshot"
    const val TYPE_TELEMETRY_BATCH = "telemetry_batch"
    const val TYPE_LIVE_EVENT = "live_event"
    const val TYPE_COMMAND = "command"
    const val TYPE_COMMAND_RESPONSE = "command_response"
    const val TYPE_PING = "ping"
    const val TYPE_PONG = "pong"
    const val TYPE_ERROR = "error"
    const val TYPE_NTFY_CHUNK = "ntfy_chunk"

    fun newMsgId(): String = UUID.randomUUID().toString()

    fun buildPlainEnvelope(clientId: String, type: String, body: JSONObject, msgId: String = newMsgId()): JSONObject =
        JSONObject().apply {
            put("v", VERSION)
            put("enc", "none")
            put("client_id", clientId)
            put("msg_id", msgId)
            put("ts", System.currentTimeMillis())
            put("type", type)
            put("body", body)
        }

    fun buildInner(type: String, payload: JSONObject, correlationId: String? = null): JSONObject =
        JSONObject().apply {
            put("type", type)
            put("msg_id", newMsgId())
            put("ts", System.currentTimeMillis())
            if (!correlationId.isNullOrEmpty()) put("correlation_id", correlationId)
            put("payload", payload)
        }

    fun buildKeyExchange(clientId: String, sid: String, idPub: String, ephPub: String, appVer: String): JSONObject =
        buildPlainEnvelope(
            clientId,
            TYPE_KEY_EXCHANGE,
            JSONObject().apply {
                put("session_id", sid)
                put("identity_pub", idPub)
                put("ephemeral_pub", ephPub)
                put("app_version", appVer)
                put("cipher_suites", JSONArray().put(TeleGadgetCrypto.CIPHER_SUITE))
            },
        )

    fun wrapAppMessage(
        clientId: String,
        inner: JSONObject,
        session: TeleGadgetCrypto.E2eSession?,
        e2eEnabled: Boolean,
    ): JSONObject {
        val msgId = inner.optString("msg_id", newMsgId())
        val ts = inner.optLong("ts", System.currentTimeMillis())
        return if (e2eEnabled && session != null) {
            JSONObject().apply {
                put("v", VERSION)
                put("enc", "e2e")
                put("client_id", clientId)
                put("msg_id", msgId)
                put("ts", ts)
                put("type", TYPE_ENCRYPTED)
                put("body", TeleGadgetCrypto.encryptForServer(session, inner))
            }
        } else {
            val body = JSONObject().apply {
                if (inner.has("correlation_id")) put("correlation_id", inner.optString("correlation_id"))
                put("payload", inner.optJSONObject("payload") ?: JSONObject())
            }
            buildPlainEnvelope(clientId, inner.getString("type"), body, msgId)
        }
    }

    fun encodeForNtfy(clientId: String, envelopeJson: String): List<String> {
        val utf8 = envelopeJson.toByteArray(Charsets.UTF_8)
        if (utf8.size <= 3000) return listOf(envelopeJson)
        val b64 = TeleGadgetCrypto.b64Encode(TeleGadgetCrypto.gzip(utf8))
        val group = newMsgId()
        val parts = b64.chunked(2600)
        return parts.mapIndexed { idx, part ->
            JSONObject().apply {
                put("v", VERSION)
                put("type", TYPE_NTFY_CHUNK)
                put("client_id", clientId)
                put("chunk_group", group)
                put("index", idx)
                put("total", parts.size)
                put("data", part)
            }.toString()
        }
    }

    class ChunkReassembler {
        private data class Entry(val total: Int, val parts: MutableMap<Int, String> = mutableMapOf(), val ts: Long = System.currentTimeMillis())
        private val groups = ConcurrentHashMap<String, Entry>()

        fun feed(raw: String): JSONObject? {
            val obj = JSONObject(raw)
            if (obj.optString("type") != TYPE_NTFY_CHUNK) return obj
            val now = System.currentTimeMillis()
            groups.entries.removeIf { now - it.value.ts > 60_000L }
            val g = obj.getString("chunk_group")
            val idx = obj.getInt("index")
            val total = obj.getInt("total")
            if (total <= 0 || idx !in 0 until total || total > 512) return null
            val entry = groups.computeIfAbsent(g) { Entry(total) }
            synchronized(entry) {
                entry.parts[idx] = obj.getString("data")
                if (entry.parts.size < entry.total) return null
                groups.remove(g)
                val full = buildString { for (i in 0 until entry.total) append(entry.parts[i] ?: return null) }
                return JSONObject(String(TeleGadgetCrypto.gunzip(TeleGadgetCrypto.b64Decode(full)), Charsets.UTF_8))
            }
        }
    }
}
