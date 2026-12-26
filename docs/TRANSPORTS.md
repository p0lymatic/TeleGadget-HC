# TeleGadget Transport Bindings

TeleGadget Protocol v1 (`tg/1`) runs identically over three transports: **MQTT 3.1.1** (priority), **ntfy.sh**, and **Raw TCP (+TLS)**. Multiple transports can be enabled simultaneously; duplicate messages are deduplicated via `msg_id`.

---

## 1. MQTT 3.1.1 Transport (Priority)

### 1.1 Connection Parameters
- **Default Ports:**
  - `8883` — Native MQTT over TLS (`ssl://` / `mqtts://`) *(Recommended for Android & Python server)*
  - `443` — MQTT over WebSockets TLS (`wss://mqtt.<domain>/mqtt`) *(Fallback through restrictive firewalls)*
  - `1883` — Plain MQTT (`tcp://`) *(Local LAN / Docker internal network only)*
- **Authentication:** Username + Password (Mosquitto ACLs restrict each client to its topic prefix).
- **KeepAlive:** `60` seconds (`PINGREQ` / `PINGRESP`).
- **QoS:** QoS `1` (At Least Once) for all data, handshake, and command topics.
- **Last Will & Testament (LWT):**
  - Topic: `{prefix}/{client_id}/presence`
  - Payload: `{"online": false, "client_id": "<client_id>"}` (Retained, QoS 1)
  - On connect, client publishes `{"online": true, "client_id": "<client_id>", "ts": ...}` (Retained, QoS 1).

### 1.2 Topic Hierarchy

Default topic prefix: `telegadget` (configurable).

| Topic | Direction | Purpose |
|---|---|---|
| `{prefix}/{client_id}/up/handshake` | Client -> Server | `key_exchange` |
| `{prefix}/{client_id}/down/handshake` | Server -> Client | `key_ack` |
| `{prefix}/{client_id}/up/data` | Client -> Server | `telemetry_batch`, `snapshot`, `live_event` (E2E encrypted) |
| `{prefix}/{client_id}/up/resp` | Client -> Server | `command_response`, `pong`, `error` |
| `{prefix}/{client_id}/down/cmd` | Server -> Client | `command`, `ping`, `error` |
| `{prefix}/{client_id}/presence` | Client -> Broker | Retained online/offline LWT status |

The Python server subscribes to `{prefix}/+/up/#` and `{prefix}/+/presence` so it automatically handles any number of Android devices/phones.

---

## 2. ntfy.sh Transport (Standalone or Parallel)

`ntfy.sh` (or any self-hosted `ntfy` instance) can be used **instead of MQTT** (both in GadgetBridge and in the Python server) or **in parallel** with MQTT.

### 2.1 Dual-Topic Design (No Self-Echo)

To avoid echo loops and simplify routing, a single base topic (e.g., `my-secret-telegadget-topic`) maps to two directional topics:
- **Uplink (Client -> Server):** `{base_topic}-up`
- **Downlink (Server -> Client):** `{base_topic}-down`

### 2.2 Publishing & Subscribing
- **Publish:** `POST {server_url}/{topic}`
  - Headers:
    - `Content-Type: text/plain; charset=utf-8`
    - `X-Title: tg1` *(optional metadata)*
    - `Authorization: Bearer <token>` (or Basic auth, if configured)
  - Body: UTF-8 JSON of `WireEnvelope` (or `ChunkEnvelope` if split).
- **Subscribe (Push Listener):** `GET {server_url}/{topic}/sse` (Server-Sent Events stream with `?since=all` or `?poll=0`, reconnect with `Last-Event-ID` / timestamp cursor).
  - Each `event: message` contains a JSON wrapper `{"id": "...", "event": "message", "message": "<WireEnvelope JSON>"}`.
  - Keepalive SSE events (`open`, `keepalive`) are ignored.

### 2.3 Automatic Chunking for ntfy Size Limits

Public `https://ntfy.sh` converts messages larger than ~4,096 bytes into file attachments or rejects them. To guarantee 100% reliability on public `ntfy.sh`:
- Any serialized `WireEnvelope` exceeding **3,000 bytes** is automatically split into `ntfy_chunk` frames (each `<= 2,800` bytes of Base64 data):

```json
{
  "v": 1,
  "type": "ntfy_chunk",
  "client_id": "gb-a1b2c3d4",
  "chunk_group": "uuid",
  "index": 0,
  "total": 3,
  "data": "<base64 slice of gzip(WireEnvelope)>"
}
```

The receiver buffers chunks by `chunk_group` (with a 60-second expiry), reassembles and gunzips the original `WireEnvelope`, and feeds it into the normal protocol handler.

---

## 3. Raw TCP (+TLS) Transport

Provides a direct, zero-broker, low-latency bidirectional channel between GadgetBridge and the Python server.

### 3.1 Framing Format

Every packet over the TCP stream is a **4-byte big-endian unsigned integer length prefix** followed by exact UTF-8 JSON bytes of a `WireEnvelope`:

```
+---------------------------+----------------------------------------+
|  uint32_be length (4 B)   |   UTF-8 JSON WireEnvelope (length B)   |
+---------------------------+----------------------------------------+
```

- **Maximum frame size:** `4,194,304` bytes (4 MiB). Frames exceeding this limit immediately close the connection.
- **TLS:** Enabled by default (`port 9443`) using standard X.509 certificates (Let's Encrypt on `mqtt.<domain>`). Plain TCP (e.g., inside WireGuard/LAN) can be enabled by toggling TLS off in settings.
- **Keepalive:** Client sends a `ping` frame every `45` seconds when idle; server replies with `pong`. If no frame is received for `120` seconds, the socket is closed and reconnected with exponential backoff (`2s -> 4s -> 8s -> ... -> 60s`).
- **Session Identification:** The server associates each active TCP connection with `client_id` upon receiving the first valid `WireEnvelope` (`key_exchange`, `ping`, or `encrypted`) and routes downlink commands to that live socket.
