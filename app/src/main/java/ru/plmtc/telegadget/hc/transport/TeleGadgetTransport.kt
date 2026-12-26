package ru.plmtc.telegadget.hc.transport

import org.json.JSONObject

enum class TransportChannel { HANDSHAKE, DATA, RESPONSE }

interface TeleGadgetTransport {
    val name: String
    val isConnected: Boolean
    fun start()
    fun stop()
    fun send(channel: TransportChannel, envelopeJson: String): Boolean
}

interface TransportListener {
    fun onTransportStateChanged(name: String, connected: Boolean, detail: String)
    fun onTransportMessage(name: String, envelope: JSONObject)
}
