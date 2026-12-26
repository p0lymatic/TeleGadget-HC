<p align="center">
  <img src="assets/icon.png" width="128" height="128" alt="TeleGadget HC icon" />
</p>

<h1 align="center">TeleGadget HC</h1>

<p align="center">
  A lightweight Android Health Connect bridge that streams all 41 Health Connect record types to your own server over MQTT, ntfy.sh, or raw TCP+TLS — with automatic X25519 + AES-256-GCM end-to-end encryption and a native Material 3 Expressive UI.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Kotlin-2.2-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203%20Expressive-006B5A?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Material 3 Expressive" />
  <img src="https://img.shields.io/badge/Health%20Connect-41%20Record%20Types-FF8CA4?style=flat-square" alt="41 Health Connect Types" />
  <img src="https://img.shields.io/badge/E2E-X25519%20%2B%20AES--256--GCM-111114?style=flat-square" alt="X25519 + AES-256-GCM" />
  <img src="https://img.shields.io/badge/License-MIT-blue?style=flat-square" alt="MIT License" />
</p>

---

<p align="center">
  <img src="assets/screenshot-overview.png" width="260" alt="Overview screen" />
  &nbsp;&nbsp;
  <img src="assets/screenshot-metrics.png" width="260" alt="Health Connect 41 metrics screen" />
  &nbsp;&nbsp;
  <img src="assets/screenshot-settings.png" width="260" alt="Settings, background reliability, and E2E TOFU" />
</p>

---

## Why this exists

Most wearables (Pixel Watch / Fitbit, Garmin, Huawei Band via GadgetBridge, Samsung Health, etc.) already write sleep stages, SpO2, HRV, heart rate, skin temperature, workouts, and body metrics into **Android Health Connect** — but getting that data onto your own self-hosted dashboard without cloud lock-in is still surprisingly annoying.

**TeleGadget HC** sits quietly on your phone, reads Health Connect incrementally (with per-metric cursors), encrypts every envelope end-to-end, and pushes updates to your server in real time.

---

## Highlights

- **All 41 Health Connect record types** — automatically detects device-supported features (`HealthConnectFeatures`: background reads, >30-day history, skin temperature, mindfulness, planned workouts) so permission requests never break on older builds.
- **Three interchangeable transports (`tg/1` wire protocol)** — enable any single transport or run them simultaneously:
  - **MQTT 3.1.1** over TLS (`8883`) or WebSockets (`443`, `/mqtt`), with QoS 1 and LWT presence.
  - **ntfy.sh** (`<topic>-up` / `<topic>-down` over HTTP POST + SSE) with automatic gzip + chunking for large payloads.
  - **Raw TCP + TLS** (`9443`) with length-prefixed JSON frames and keepalive.
- **Automatic E2E encryption (TOFU)** — pure-Kotlin X25519 Triple-DH handshake + HKDF-SHA256 + AES-256-GCM with replay protection and visible SHA-256 fingerprints. Server public key pins automatically on first handshake and can be reset in Settings.
- **Remote RPC commands** — responds to `sync`, `get_status`, `get_snapshot`, `get_history`, `set_config`, and `reset_cursors` sent from your server.
- **Built for Material 3 Expressive** — `MaterialExpressiveTheme`, `MotionScheme.expressive()` spring physics, Android 12+ Material You Dynamic Color, `MaterialShapes` decorative medallions, `SplitButtonLayout`, `ShortNavigationBar`, `Connected Button Groups`, `LinearWavyProgressIndicator`, `ContainedLoadingIndicator`, and `SegmentedListItem`.
- **Unkillable background survival** — first-launch setup sheet for notifications, Doze battery exemption (`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`), and OEM autostart/background power screens (Vivo OriginOS / FuntouchOS, Xiaomi HyperOS / MIUI, ColorOS / OxygenOS, Samsung, Huawei), backed by `stopWithTask="false"`, `AlarmManager.setAndAllowWhileIdle` watchdog ticks, `onTaskRemoved` self-restart, short sync `WakeLock`, `WorkManager` fallback, and boot/update auto-start.
- **Separate screen-off sync interval** — under Settings → Auto-sync & GadgetBridge trigger, choose Same, 10, 20 (default), or 30 minutes and tap Save & reconnect. The timer counts from the previous sync start. Android may defer background work. Manual sync remains available.
- **Official GadgetBridge trigger (no fork needed)** — optionally wakes official GadgetBridge every 1–30 minutes via explicit package-targeted `ACTIVITY_SYNC` broadcasts, waits for `ACTIVITY_SYNC_FINISH` + GadgetBridge's Health Connect flush, and pushes fresh band data immediately.

---

## Supported Health Connect metrics (41 / 41)

<details>
<summary>View complete list of all 41 supported record types</summary>

| Group | Record Types |
|---|---|
| **Vitals (10)** | Heart Rate, Resting Heart Rate, HRV (RMSSD), Blood Oxygen (SpO2), Respiratory Rate, Skin Temperature, Body Temperature, Basal Body Temperature, Blood Pressure, Blood Glucose |
| **Activity & Fitness (12)** | Steps, Steps Cadence, Active Calories Burned, Total Calories Burned, Distance, Elevation Gained, Floors Climbed, Speed, Power Output, Cycling Cadence, VO2 Max, Wheelchair Pushes |
| **Sleep & Mindfulness (2)** | Sleep Sessions (with Deep / Light / REM / Awake stage breakdown), Mindfulness Sessions |
| **Workouts (2)** | Exercise Sessions (including GPS routes when granted), Planned Exercise Sessions |
| **Body Measurements (7)** | Weight, Height, Body Fat %, Lean Body Mass, Body Water Mass, Bone Mass, Basal Metabolic Rate |
| **Nutrition & Cycle (8)** | Hydration, Nutrition (energy, macros, caffeine, sugar, fiber, sodium), Menstruation Flow, Menstruation Period, Ovulation Test, Cervical Mucus, Intermenstrual Bleeding, Sexual Activity |

</details>

---

## Using with official GadgetBridge (zero fork)

If you use a Huawei Band / Amazfit / Pebble / Bangle.js with official **GadgetBridge**, you don't need a custom fork:

1. In **GadgetBridge → Settings → Health Connect**, enable Health Connect, turn on **Sync on new data**, and select your wearable.
2. In **GadgetBridge → Settings → Automations / Intent API**, enable:
   - **Allow activity sync** (`intent_api_allow_activity_sync`)
   - **Broadcast activity sync** (`intent_api_broadcast_activity_sync`)
3. In **TeleGadget HC → Settings**, pick your sync interval (down to `1m`) and turn on **Wake GadgetBridge on sync (`ACTIVITY_SYNC`)**.

---

## Building from source

Requires JDK 21 and Android SDK (compileSdk 37 / minSdk 26 / targetSdk 35).

```bash
./gradlew assembleDebug
```

You can also pre-bake your own server defaults into the APK at build time (everything remains editable in the Settings tab):

```bash
./gradlew assembleDebug \
  -PtgClientId=my-phone-hc \
  -PtgDeviceName="Pixel Watch" \
  -PtgMqttHost=mqtt.example.com \
  -PtgMqttUser=myuser \
  -PtgMqttPass=secret \
  -PtgIntervalMin=5 \
  -PtgWakeGb=false
```

---

## Protocol & Security Documentation

TeleGadget HC speaks the open `tg/1` wire protocol:

- [Protocol Specification (`docs/PROTOCOL.md`)](docs/PROTOCOL.md) — envelopes, incremental cursors, batching, and RPC commands
- [Cryptography & TOFU (`docs/CRYPTO.md`)](docs/CRYPTO.md) — X25519 Triple-DH, HKDF-SHA256, AES-256-GCM, and replay window
- [Transports (`docs/TRANSPORTS.md`)](docs/TRANSPORTS.md) — MQTT topics, ntfy.sh chunking/SSE, and Raw TCP framing

---

## License

[MIT](LICENSE)
