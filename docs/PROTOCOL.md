# TeleGadget Protocol Specification (`tg/1`)

**Version:** `1` (`"v": 1`, protocol ID `"tg/1"`)  
**Encoding:** UTF-8 JSON (optionally gzip-compressed inside E2E ciphertext or transport chunk wrapper)  
**Timestamps:** Unix epoch milliseconds (`int64`, UTC) unless explicitly noted.

---

## 1. Layered Message Structure

Every TeleGadget message travels inside an **Outer Wire Frame** (`WireEnvelope`). The outer frame is transport-agnostic: the exact same JSON structure is transmitted over MQTT, `ntfy.sh`, and Raw TCP.

### 1.1 Outer Wire Envelope

```json
{
  "v": 1,
  "enc": "e2e" | "none",
  "client_id": "gb-a1b2c3d4",
  "msg_id": "0195c8e0-7d12-7a00-8b11-123456789abc",
  "ts": 1766718000000,
  "type": "key_exchange" | "key_ack" | "encrypted" | "ping" | "pong" | "error",
  "body": { ... }
}
```

| Field | Type | Required | Description |
|---|---|---|---|
| `v` | `int` | Yes | Protocol version. Always `1`. |
| `enc` | `string` | Yes | `"e2e"` for encrypted application frames; `"none"` for handshake/plaintext frames (when E2E is disabled). |
| `client_id` | `string` | Yes | Stable unique identifier of the Android GadgetBridge installation (generated once on first run, configurable in settings). |
| `msg_id` | `string` | Yes | Unique message UUID/ID for deduplication across multi-transport setups. |
| `ts` | `int64` | Yes | Sender UTC timestamp in milliseconds. |
| `type` | `string` | Yes | Top-level envelope type. When `enc == "e2e"`, `type` is `"encrypted"` and `body` contains the AEAD ciphertext container (see [CRYPTO.md](./CRYPTO.md)). When `enc == "none"`, `type` is the inner message type directly. |
| `body` | `object` | Yes | Message payload (or E2E ciphertext container when `enc == "e2e"`). |

### 1.2 Inner Application Payload (Decrypted)

Once decrypted (or directly from `type`/`body` when `enc == "none"`), every application message has the form:

```json
{
  "type": "<message_type>",
  "msg_id": "uuid",
  "ts": 1766718000000,
  "correlation_id": "optional-cmd-id",
  "payload": { ... }
}
```

---

## 2. Control & Handshake Messages

Handshake messages (`key_exchange`, `key_ack`) always travel with `enc: "none"` because they establish the E2E session keys. See [CRYPTO.md](./CRYPTO.md) for the exact cryptographic derivation and TOFU rules.

### 2.1 `key_exchange` (Client -> Server)

```json
{
  "v": 1,
  "enc": "none",
  "client_id": "gb-a1b2c3d4",
  "msg_id": "uuid",
  "ts": 1766718000000,
  "type": "key_exchange",
  "body": {
    "session_id": "hex-16-bytes",
    "identity_pub": "<base64 32-byte X25519 static public key>",
    "ephemeral_pub": "<base64 32-byte X25519 ephemeral public key>",
    "app_version": "2026.12.0-telegadget",
    "cipher_suites": ["x25519-hkdf-sha256-aes256gcm"]
  }
}
```

### 2.2 `key_ack` (Server -> Client)

```json
{
  "v": 1,
  "enc": "none",
  "client_id": "gb-a1b2c3d4",
  "msg_id": "uuid",
  "ts": 1766718000120,
  "type": "key_ack",
  "body": {
    "session_id": "hex-16-bytes",
    "server_id": "telegadget-server-01",
    "identity_pub": "<base64 32-byte X25519 static public key>",
    "ephemeral_pub": "<base64 32-byte X25519 ephemeral public key>",
    "cipher_suite": "x25519-hkdf-sha256-aes256gcm",
    "tofu_status": "trusted_new" | "trusted_known" | "rejected_mismatch"
  }
}
```

### 2.3 `ping` / `pong`

Used for connection liveness and latency checks (both plaintext at transport level or E2E encrypted):

```json
{ "type": "ping", "payload": { "nonce": "abc123" } }
{ "type": "pong", "payload": { "nonce": "abc123", "server_ts": 1766718000500 } }
```

---

## 3. Client -> Server Data Messages

### 3.1 `device_list` / `snapshot`

Reports all configured/paired devices, their current connection state, battery levels, capabilities, and latest summary metrics. Sent on connect, on device state change (debounced), and in response to `get_status` / `get_snapshot` / `list_devices`.

```json
{
  "type": "snapshot",
  "payload": {
    "app_version": "2026.12.0-telegadget",
    "active_transports": ["mqtt", "ntfy"],
    "config": {
      "sync_on_update": true,
      "periodic_interval_minutes": 15,
      "live_events_enabled": true,
      "include_workout_tracks": false,
      "enabled_data_types": ["all"]
    },
    "devices": [
      {
        "address": "AA:BB:CC:DD:EE:FF",
        "name": "HUAWEI Band 7-123",
        "alias": "Huawei Band 7",
        "device_type": "HUAWEI_BAND_7",
        "manufacturer": "Huawei",
        "model": "LEA-B19",
        "firmware_version": "2.0.0.28",
        "firmware_version2": null,
        "state": "INITIALIZED",
        "is_connected": true,
        "is_initialized": true,
        "rssi": -62,
        "busy_task": null,
        "batteries": [
          { "index": 0, "level": 84, "voltage": -1.0, "state": "BATTERY_NORMAL" }
        ],
        "capabilities": {
          "data_fetching": true,
          "activity_tracking": true,
          "heart_rate": true,
          "manual_heart_rate": true,
          "realtime_data": true,
          "sleep": true,
          "rem_sleep": true,
          "sleep_score": true,
          "spo2": true,
          "stress": true,
          "temperature": false,
          "hrv": true,
          "respiratory_rate": false,
          "body_energy": false,
          "pai": false,
          "vo2max": true,
          "blood_pressure": false,
          "weight": false,
          "hydration": false,
          "ecg": false,
          "altitude": false,
          "solar_charging": false,
          "recorded_activities": true
        },
        "latest": {
          "steps_today": 6420,
          "heart_rate": { "ts": 1766717940000, "bpm": 72 },
          "spo2": { "ts": 1766716800000, "percent": 98 },
          "stress": { "ts": 1766717100000, "level": 34 },
          "sleep_last": {
            "start_ts": 1766640000000,
            "end_ts": 1766667000000,
            "total_ms": 26100000,
            "deep_ms": 6300000,
            "light_ms": 14100000,
            "rem_ms": 5700000,
            "awake_ms": 900000
          },
          "temperature": null,
          "hrv": null
        }
      }
    ]
  }
}
```

### 3.2 `telemetry_batch`

Carries incremental or historical samples for a single device and a single `data_type`. Large sets are automatically split into multiple batches (`batch_index` / `batch_total`, default max 100 samples per batch, or smaller on `ntfy.sh` to respect size limits).

```json
{
  "type": "telemetry_batch",
  "correlation_id": null,
  "payload": {
    "device_address": "AA:BB:CC:DD:EE:FF",
    "device_name": "Huawei Band 7",
    "data_type": "activity",
    "mode": "incremental" | "history",
    "batch_index": 0,
    "batch_total": 1,
    "cursor_from_ts": 1766710000000,
    "cursor_to_ts": 1766718000000,
    "samples": [ ... ]
  }
}
```

### 3.3 `live_event`

Emitted immediately (debounced) when GadgetBridge receives real-time packets (`ACTION_REALTIME_SAMPLES`) or device state/battery changes (`GBDevice.ACTION_DEVICE_CHANGED`).

```json
{
  "type": "live_event",
  "payload": {
    "device_address": "AA:BB:CC:DD:EE:FF",
    "device_name": "Huawei Band 7",
    "event_type": "realtime_sample" | "device_changed" | "new_data_synced",
    "ts": 1766718012000,
    "data": {
      "heart_rate": 76,
      "steps": 6435,
      "battery_level": 84,
      "state": "INITIALIZED"
    }
  }
}
```

---

## 4. Complete GadgetBridge Data Type Schemas (All 23 Categories)

Every sample includes `"ts"` (UTC Unix epoch milliseconds) unless a start/end range is intrinsic (`sleep_sessions`, `workouts`, `ecg`). All numeric values preserve GadgetBridge's native units.

| # | `data_type` | GadgetBridge Provider / Source | Sample Fields |
|---|---|---|---|
| 1 | `activity` | `getSampleProvider()` (`ActivitySample`) | `ts`, `steps`, `heart_rate` (null if `<=0` or `>=255`), `kind` (enum name: `ACTIVITY`, `LIGHT_SLEEP`, `DEEP_SLEEP`, `REM_SLEEP`, `AWAKE_SLEEP`, `NOT_WORN`, etc.), `raw_kind`, `raw_intensity`, `intensity` (`0..1`), `distance_cm`, `active_calories` |
| 2 | `sleep_sessions` | `getSleepSessionProvider()` (`SleepSession`, incl. Huawei TruSleep) | `start_ts`, `end_ts`, `total_ms`, `light_ms`, `deep_ms`, `rem_ms`, `awake_ms`, `stages`: `[{"kind": "DEEP_SLEEP", "start_ts": ..., "end_ts": ..., "duration_ms": ...}]` |
| 3 | `sleep_score` | `getSleepScoreProvider()` (`SleepScoreSample`) | `ts`, `score` |
| 4 | `spo2` | `getSpo2SampleProvider()` (`Spo2Sample`) | `ts`, `percent` (`1..100`), `type` (optional enum/int) |
| 5 | `stress` | `getStressSampleProvider()` (`StressSample`) | `ts`, `level` (`0..100`), `type` (optional) |
| 6 | `temperature` | `getTemperatureSampleProvider()` (`TemperatureSample`) | `ts`, `celsius`, `temp_type` (`unknown`/`body`/`skin`/`ambient`), `location` (int) |
| 7 | `hrv_values` | `getHrvValueSampleProvider()` (`HrvValueSample`) | `ts`, `rmssd_ms` |
| 8 | `hrv_summary` | `getHrvSummarySampleProvider()` (`HrvSummarySample`) | `ts`, `last_night_avg`, `last_night_5min_high`, `weekly_avg`, `status` |
| 9 | `heart_rate_resting` | `getHeartRateRestingSampleProvider()` | `ts`, `bpm` |
| 10 | `heart_rate_max` | `getHeartRateMaxSampleProvider()` | `ts`, `bpm` |
| 11 | `heart_rate_manual` | `getHeartRateManualSampleProvider()` | `ts`, `bpm` |
| 12 | `respiratory_rate` | `getRespiratoryRateSampleProvider()` | `ts`, `breaths_per_min` |
| 13 | `body_energy` | `getBodyEnergySampleProvider()` | `ts`, `energy` (`0..100`) |
| 14 | `pai` | `getPaiSampleProvider()` | `ts`, `pai_low`, `pai_moderate`, `pai_high`, `time_low`, `time_moderate`, `time_high`, `pai_today`, `pai_total` |
| 15 | `vo2max` | `getVo2MaxSampleProvider()` | `ts`, `value`, `type` (optional) |
| 16 | `blood_pressure` | `getBloodPressureSampleProvider()` | `ts`, `systolic`, `diastolic` |
| 17 | `weight` | `getWeightSampleProvider()` | `ts`, `weight_kg` |
| 18 | `hydration` | `getHydrationSampleProvider()` | `ts`, `day`, `volume_ml` |
| 19 | `altitude` | `getAltitudeSampleProvider()` | `ts`, `altitude_m` |
| 20 | `solar_charge` | `getSolarChargeSampleProvider()` | `ts`, `percent`, `gain` |
| 21 | `ecg` | `getEcgDataProvider()` (`EcgRecord`) | `id`, `start_ts`, `end_ts`, `sample_rate_hz`, `avg_hr`, `classification_code`, `classification` |
| 22 | `metrics` | `getMetricsSampleProvider()` (`GenericMetricSample`) | `ts`, `metric_type`, `metric_name`, `score`, `uom` |
| 23 | `battery` | `BatteryLevelProvider` (`BatteryLevel`) | `ts`, `battery_index`, `level` (`0..100`) |
| 24 | `workouts` | `BaseActivitySummaryDao` + optional `ActivityTrackProvider` | `id`, `start_ts`, `end_ts`, `duration_ms`, `activity_kind`, `activity_kind_name`, `name`, `summary_json` (parsed summary metrics), `track_points` (optional array of `{ts, lat, lon, alt, hr, speed}` when `include_workout_tracks=true`) |

> **Huawei Band 7 Note:** Huawei Band 7 uses `HuaweiBand7Coordinator` (subclass of `HuaweiLECoordinator` / `HuaweiCoordinator`), which supplies `activity` (steps, HR, calories, distance), `sleep_sessions` (TruSleep + fallback), `sleep_score`, `spo2`, `stress`, `hrv_values`, `hrv_summary`, `temperature` (when supported), `workouts` (with `HuaweiWorkoutGbParser` and `HuaweiActivityTrackProvider`), `battery`, and live `GBDevice` status.

---

## 5. Incremental Sync & Cursor Semantics

- For every `(device_address, data_type)` pair, GadgetBridge persists `last_sent_ts` (epoch ms) in dedicated `SharedPreferences`.
- On first sync (no cursor yet), GadgetBridge uses the configurable initial lookback window (default: **48 hours**) so the dashboard populates immediately without flooding the transport with years of history.
- On subsequent incremental syncs, GadgetBridge queries `(cursor_ts + 1) .. now_ms` (with a small overlap window for `sleep_sessions` and `workouts` since sleep sessions can finalize retroactively; the server deduplicates idempotently via composite primary keys `(device_address, data_type, ts)`).
- Cursors advance **only after** the transport confirms delivery (MQTT PUBACK, ntfy HTTP 200, or TCP write flush).

---

## 6. Server -> Client Commands (RPC)

All server commands are sent as `type: "command"` inside the E2E-encrypted envelope (or plaintext if E2E is disabled).

### 6.1 Command Envelope

```json
{
  "type": "command",
  "msg_id": "cmd-uuid-1234",
  "ts": 1766718100000,
  "payload": {
    "command": "sync" | "get_status" | "get_snapshot" | "get_history" | "list_devices" | "measure" | "set_config" | "reset_cursors",
    "device_address": "AA:BB:CC:DD:EE:FF",
    "params": { ... }
  }
}
```

### 6.2 Command Reference

| Command | `device_address` | `params` | Behavior in GadgetBridge |
|---|---|---|---|
| `sync` | Optional (all connected if omitted) | `{"data_types": ["all"], "fetch_from_band": true}` | Triggers `GBApplication.deviceService().forDevice(dev).onFetchRecordedData(RecordedDataTypes.TYPE_SYNC)` (if `fetch_from_band=true` and connected), then pushes fresh incremental batches + snapshot once `ACTION_NEW_DATA` fires (and also immediately pushes any unpushed DB data). |
| `get_status` / `get_snapshot` | Optional | `{}` | Immediately publishes a fresh `snapshot` message with latest DB metrics and live device states. |
| `list_devices` | Ignored | `{}` | Returns all configured/paired devices, connection states, battery levels, and capability flags. |
| `get_history` | Optional (all enabled if omitted) | `{"from_ts": 1766600000000, "to_ts": 1766718000000, "data_types": ["activity", "spo2", "sleep_sessions"], "include_workout_tracks": false}` | Queries GadgetBridge SQLite DB for the requested time window and streams `telemetry_batch` messages with `mode: "history"` and matching `correlation_id` (does NOT alter incremental cursors). |
| `measure` | Required (or first connected device) | `{"sensor": "heart_rate" \| "spo2", "realtime_duration_sec": 30}` | For `"heart_rate"`: invokes `onHeartRateTest()` and optionally enables `onEnableRealtimeHeartRateMeasurement(true)` for `realtime_duration_sec` seconds (then turns it off to save battery). For `"spo2"`: triggers SpO2 fetch/measurement if supported, or returns `unsupported` with explanation. |
| `set_config` | Ignored | `{"periodic_interval_minutes": 10, "sync_on_update": true, "live_events_enabled": true, "debounce_seconds": 10, "enabled_data_types": ["activity", "spo2", ...], "include_workout_tracks": false}` | Updates TeleGadget settings persistently, reschedules the periodic worker immediately, and returns the updated config in `command_response`. |
| `reset_cursors` | Optional | `{"lookback_hours": 48}` | Resets incremental cursors to `now - lookback_hours` so the next sync re-sends that window. |

### 6.3 `command_response` (Client -> Server)

```json
{
  "type": "command_response",
  "correlation_id": "cmd-uuid-1234",
  "ts": 1766718100450,
  "payload": {
    "command": "measure",
    "status": "ok" | "accepted" | "error" | "unsupported",
    "message": "Triggered heart rate measurement on Huawei Band 7",
    "data": { ... }
  }
}
```
