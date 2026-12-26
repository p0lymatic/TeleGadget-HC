# TeleGadget E2E Encryption & TOFU Specification

TeleGadget provides end-to-end (E2E) authenticated encryption at the protocol layer so that sensitive biometric data (heart rate, sleep, SpO2, GPS tracks) and remote-control commands remain confidential and tamper-proof **even over public `ntfy.sh` or untrusted MQTT brokers**.

---

## 1. Cryptographic Primitives

| Primitive | Algorithm | Reference |
|---|---|---|
| Key Agreement | **X25519** (Curve25519 ECDH, 32-byte keys) | RFC 7748 |
| Key Derivation | **HKDF-SHA256** | RFC 5869 |
| Authenticated Encryption | **AES-256-GCM** (256-bit key, 96-bit nonce, 128-bit tag) | NIST SP 800-38D |
| Key Fingerprint | First 8 bytes of `SHA-256(identity_pub)` formatted as `AA:BB:CC:DD:EE:FF:00:11` | — |

Both the Android implementation (pure Kotlin RFC 7748 X25519 + JCA `HmacSHA256` / `AES/GCM/NoPadding`, API 24+) and the Python server implementation (`cryptography` library) implement this exact specification and are cross-verified with shared test vectors.

---

## 2. Automatic Key Exchange & TOFU (Trust On First Use)

No manual passwords, pre-shared keys, or QR codes are required.

### 2.1 Long-Term Identity Keys
- **Android Client:** Generates a persistent 32-byte X25519 static keypair `(C_id_priv, C_id_pub)` on first launch and stores it in `EncryptedSharedPreferences` / private app storage.
- **Python Server:** Generates a persistent 32-byte X25519 static keypair `(S_id_priv, S_id_pub)` on first launch and stores it in SQLite (`server_keys` table).

### 2.2 Handshake Flow

```mermaid
sequenceDiagram
    participant C as GadgetBridge Client
    participant S as TeleGadget Server
    Note over C: Generate ephemeral X25519 (C_eph_priv, C_eph_pub)<br/>Generate 16-byte random session_id
    C->>S: key_exchange {session_id, C_id_pub, C_eph_pub}
    Note over S: TOFU check on (client_id, C_id_pub):<br/>- Unknown client_id -> PIN C_id_pub<br/>- Known & matches -> OK<br/>- Known & mismatch -> REJECT (tofu_status=rejected_mismatch)
    Note over S: Generate ephemeral X25519 (S_eph_priv, S_eph_pub)<br/>Compute DH1..DH3 & HKDF session keys
    S->>C: key_ack {session_id, server_id, S_id_pub, S_eph_pub, tofu_status}
    Note over C: TOFU check on S_id_pub:<br/>- No pinned server key -> PIN S_id_pub<br/>- Matches pinned -> OK<br/>- Mismatch -> ABORT & alert user in Settings
    Note over C: Compute DH1..DH3 & HKDF session keys
    C->>S: Encrypted(snapshot / telemetry_batch)
    S->>C: Encrypted(command)
```

### 2.3 Triple-DH Shared Secret (Noise-Inspired Mutual Auth + PFS)

Both sides compute three X25519 Diffie-Hellman secrets:

1. `DH1 = X25519(C_id_priv, S_id_pub) == X25519(S_id_priv, C_id_pub)` *(Mutual static identity authentication)*
2. `DH2 = X25519(C_eph_priv, S_eph_pub) == X25519(S_eph_priv, C_eph_pub)` *(Perfect Forward Secrecy)*
3. `DH3 = X25519(C_eph_priv, S_id_pub) == X25519(S_id_priv, C_eph_pub)` *(Binds client ephemeral to server identity)*

If any DH output is the all-zero 32-byte array, the handshake MUST be aborted.

### 2.4 Transcript & HKDF-SHA256 Derivation

```
ikm        = DH1 || DH2 || DH3                           (96 bytes)
salt       = SHA-256(
               "telegadget-v1-handshake" ||
               utf8(client_id) ||
               utf8(session_id) ||
               C_id_pub || C_eph_pub || S_id_pub || S_eph_pub
             )                                           (32 bytes)

prk        = HKDF-Extract(salt, ikm)
c2s_key    = HKDF-Expand(prk, "tg/1/c2s", 32)            (32-byte AES-256 key: Client -> Server)
s2c_key    = HKDF-Expand(prk, "tg/1/s2c", 32)            (32-byte AES-256 key: Server -> Client)
```

---

## 3. AEAD Encryption Format & Nonce Construction

### 3.1 Deterministic 96-bit Nonce

Each direction maintains a strictly monotonic 64-bit unsigned sequence counter `seq` starting at `1` for every new `session_id`:

```
nonce (12 bytes) = direction_prefix (4 bytes) || uint64_be(seq) (8 bytes)
```

- Client -> Server (`dir = "c2s"`): `direction_prefix = 0x54 0x47 0x43 0x31` (`"TGC1"`)
- Server -> Client (`dir = "s2c"`): `direction_prefix = 0x54 0x47 0x53 0x31` (`"TGS1"`)

Because each direction has its own key AND prefix, and `seq` never repeats within a session, nonce reuse is structurally impossible. Sessions automatically rotate if `seq >= 2^31` or after 24 hours.

### 3.2 Associated Data (AAD)

To prevent metadata tampering or cross-client/cross-session replay, the AAD passed to AES-256-GCM is:

```
aad = utf8("tg/1|" + client_id + "|" + session_id + "|" + dir + "|" + str(seq))
```

### 3.3 Plaintext Compression

Before encrypting, the inner UTF-8 JSON may optionally be compressed with `gzip` (`comp: "gzip"` vs `comp: "none"`). Payloads larger than 512 bytes are compressed automatically.

### 3.4 Encrypted Wire Envelope

```json
{
  "v": 1,
  "enc": "e2e",
  "client_id": "gb-a1b2c3d4",
  "msg_id": "uuid",
  "ts": 1766718000500,
  "type": "encrypted",
  "body": {
    "session_id": "hex-16-bytes",
    "dir": "c2s" | "s2c",
    "seq": 42,
    "comp": "none" | "gzip",
    "ct": "<base64(ciphertext || 16-byte GCM tag)>"
  }
}
```

---

## 4. Replay Protection & TOFU Management

- **Sliding Replay Window:** Each receiver tracks the highest accepted `seq` per `(client_id, session_id, dir)` along with a 128-entry seen-sequence set. Duplicate sequences or sequences below `max_seq - 128` are rejected.
- **Session Persistence:** Active session keys are persisted across process restarts (encrypted/local storage on Android, SQLite on Server) so incoming commands continue working without needing a new handshake after every reconnect. If either side lacks the session (e.g., server restarted with cleared sessions), it returns `error` with `code: "session_unknown"`, prompting the client to immediately re-run `key_exchange` (which still validates the pinned TOFU identity keys).
- **TOFU Reset / Rotation:**
  - If the server is reinstalled (new `S_id_pub`), GadgetBridge refuses to talk to the mismatched key and displays a warning with the expected vs received fingerprint. The user can click **"Reset Pinned Server Key"** in Settings -> Remote Sync to accept the new key.
  - Conversely, if the Android app is reinstalled (new `C_id_pub`), the Web Dashboard shows a TOFU mismatch alert and offers a **"Reset Pinned Client Key"** button for that `client_id`.
