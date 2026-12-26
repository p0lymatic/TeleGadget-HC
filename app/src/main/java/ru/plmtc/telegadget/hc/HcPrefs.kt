package ru.plmtc.telegadget.hc

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.PowerManager
import ru.plmtc.telegadget.hc.crypto.TeleGadgetCrypto
import ru.plmtc.telegadget.hc.crypto.X25519

object HcPrefs {
    private const val PREFS_NAME = "telegadget_hc_prefs"

    // Pre-baked defaults (injected at build time, all customizable in Settings)
    val DEFAULT_CLIENT_ID: String = BuildConfig.DEFAULT_CLIENT_ID
    val DEFAULT_DEVICE_NAME: String = BuildConfig.DEFAULT_DEVICE_NAME
    val DEFAULT_MQTT_HOST: String = BuildConfig.DEFAULT_MQTT_HOST
    const val DEFAULT_MQTT_PORT = 8883
    val DEFAULT_MQTT_USER: String = BuildConfig.DEFAULT_MQTT_USER
    val DEFAULT_MQTT_PASS: String = BuildConfig.DEFAULT_MQTT_PASS
    const val DEFAULT_MQTT_PREFIX = "telegadget"
    const val DEFAULT_NTFY_URL = "https://ntfy.sh"
    val DEFAULT_TCP_HOST: String = BuildConfig.DEFAULT_MQTT_HOST
    const val DEFAULT_TCP_PORT = 9443
    val DEFAULT_INTERVAL_MIN: Int = BuildConfig.DEFAULT_INTERVAL_MIN
    val DEFAULT_WAKE_GB: Boolean = BuildConfig.DEFAULT_WAKE_GB
    const val DEFAULT_LOOKBACK_HOURS = 48
    const val DEFAULT_STEP_GOAL = 8000

    private fun p(ctx: Context): SharedPreferences =
        ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isServiceEnabled(ctx: Context): Boolean = p(ctx).getBoolean("enabled", false)
    fun setServiceEnabled(ctx: Context, v: Boolean) = p(ctx).edit().putBoolean("enabled", v).apply()

    fun isBackgroundOnboardingDone(ctx: Context): Boolean = p(ctx).getBoolean("bg_onboarding_done", false)
    fun setBackgroundOnboardingDone(ctx: Context, v: Boolean) = p(ctx).edit().putBoolean("bg_onboarding_done", v).apply()

    fun getClientId(ctx: Context): String =
        p(ctx).getString("client_id", DEFAULT_CLIENT_ID)?.trim()?.ifEmpty { DEFAULT_CLIENT_ID } ?: DEFAULT_CLIENT_ID
    fun setClientId(ctx: Context, v: String) = p(ctx).edit().putString("client_id", v.trim()).apply()

    fun getDeviceName(ctx: Context): String =
        p(ctx).getString("device_name", DEFAULT_DEVICE_NAME)?.trim()?.ifEmpty { DEFAULT_DEVICE_NAME }
            ?: DEFAULT_DEVICE_NAME
    fun setDeviceName(ctx: Context, v: String) = p(ctx).edit().putString("device_name", v.trim()).apply()

    fun getDeviceAddress(ctx: Context): String = "HC:${getClientId(ctx).uppercase()}"

    fun getPhoneModel(): String = "${Build.MANUFACTURER} ${Build.MODEL}".trim()

    // MQTT
    fun isMqttEnabled(ctx: Context): Boolean = p(ctx).getBoolean("mqtt_enabled", true)
    fun setMqttEnabled(ctx: Context, v: Boolean) = p(ctx).edit().putBoolean("mqtt_enabled", v).apply()

    fun getMqttHost(ctx: Context): String =
        p(ctx).getString("mqtt_host", DEFAULT_MQTT_HOST)?.trim() ?: DEFAULT_MQTT_HOST
    fun setMqttHost(ctx: Context, v: String) = p(ctx).edit().putString("mqtt_host", v.trim()).apply()

    fun getMqttPort(ctx: Context): Int = p(ctx).getInt("mqtt_port", DEFAULT_MQTT_PORT)
    fun setMqttPort(ctx: Context, v: Int) = p(ctx).edit().putInt("mqtt_port", v.coerceIn(1, 65535)).apply()

    fun isMqttTls(ctx: Context): Boolean = p(ctx).getBoolean("mqtt_tls", true)
    fun setMqttTls(ctx: Context, v: Boolean) = p(ctx).edit().putBoolean("mqtt_tls", v).apply()

    fun isMqttWs(ctx: Context): Boolean = p(ctx).getBoolean("mqtt_ws", false)
    fun setMqttWs(ctx: Context, v: Boolean) = p(ctx).edit().putBoolean("mqtt_ws", v).apply()

    fun getMqttUsername(ctx: Context): String =
        p(ctx).getString("mqtt_user", DEFAULT_MQTT_USER)?.trim() ?: DEFAULT_MQTT_USER
    fun setMqttUsername(ctx: Context, v: String) = p(ctx).edit().putString("mqtt_user", v.trim()).apply()

    fun getMqttPassword(ctx: Context): String =
        p(ctx).getString("mqtt_pass", DEFAULT_MQTT_PASS) ?: DEFAULT_MQTT_PASS
    fun setMqttPassword(ctx: Context, v: String) = p(ctx).edit().putString("mqtt_pass", v).apply()

    fun getMqttPrefix(ctx: Context): String =
        p(ctx).getString("mqtt_prefix", DEFAULT_MQTT_PREFIX)?.trim()?.trim('/')?.ifEmpty { DEFAULT_MQTT_PREFIX }
            ?: DEFAULT_MQTT_PREFIX
    fun setMqttPrefix(ctx: Context, v: String) = p(ctx).edit().putString("mqtt_prefix", v.trim().trim('/')).apply()

    // ntfy.sh
    fun isNtfyEnabled(ctx: Context): Boolean = p(ctx).getBoolean("ntfy_enabled", false)
    fun setNtfyEnabled(ctx: Context, v: Boolean) = p(ctx).edit().putBoolean("ntfy_enabled", v).apply()

    fun getNtfyUrl(ctx: Context): String =
        p(ctx).getString("ntfy_url", DEFAULT_NTFY_URL)?.trim()?.trimEnd('/')?.ifEmpty { DEFAULT_NTFY_URL }
            ?: DEFAULT_NTFY_URL
    fun setNtfyUrl(ctx: Context, v: String) = p(ctx).edit().putString("ntfy_url", v.trim().trimEnd('/')).apply()

    fun getNtfyTopic(ctx: Context): String =
        p(ctx).getString("ntfy_topic", "")?.trim()?.trim('/') ?: ""
    fun setNtfyTopic(ctx: Context, v: String) = p(ctx).edit().putString("ntfy_topic", v.trim().trim('/')).apply()

    fun getNtfyToken(ctx: Context): String = p(ctx).getString("ntfy_token", "")?.trim() ?: ""
    fun setNtfyToken(ctx: Context, v: String) = p(ctx).edit().putString("ntfy_token", v.trim()).apply()

    // Raw TCP (+TLS)
    fun isTcpEnabled(ctx: Context): Boolean = p(ctx).getBoolean("tcp_enabled", false)
    fun setTcpEnabled(ctx: Context, v: Boolean) = p(ctx).edit().putBoolean("tcp_enabled", v).apply()

    fun getTcpHost(ctx: Context): String =
        p(ctx).getString("tcp_host", DEFAULT_TCP_HOST)?.trim() ?: DEFAULT_TCP_HOST
    fun setTcpHost(ctx: Context, v: String) = p(ctx).edit().putString("tcp_host", v.trim()).apply()

    fun getTcpPort(ctx: Context): Int = p(ctx).getInt("tcp_port", DEFAULT_TCP_PORT)
    fun setTcpPort(ctx: Context, v: Int) = p(ctx).edit().putInt("tcp_port", v.coerceIn(1, 65535)).apply()

    fun isTcpTls(ctx: Context): Boolean = p(ctx).getBoolean("tcp_tls", true)
    fun setTcpTls(ctx: Context, v: Boolean) = p(ctx).edit().putBoolean("tcp_tls", v).apply()

    // E2E, Schedule, Lookback
    fun isE2eEnabled(ctx: Context): Boolean = p(ctx).getBoolean("e2e_enabled", true)
    fun setE2eEnabled(ctx: Context, v: Boolean) = p(ctx).edit().putBoolean("e2e_enabled", v).apply()

    const val DEFAULT_SCREEN_OFF_MIN = 20
    fun screenOffMinutes(ctx: Context): Int =
        p(ctx).getInt("screen_off_minutes", DEFAULT_SCREEN_OFF_MIN)

    fun setScreenOffMinutes(ctx: Context, minutes: Int) =
        p(ctx).edit().putInt("screen_off_minutes", minutes).apply()

    fun isScreenOff(ctx: Context): Boolean =
        ctx.getSystemService(PowerManager::class.java)?.isInteractive == false

    fun effectiveMinutes(ctx: Context, screenOff: Boolean = isScreenOff(ctx)): Int =
        if (screenOff && screenOffMinutes(ctx) > 0) screenOffMinutes(ctx)
        else getIntervalMinutes(ctx)

    fun getIntervalMinutes(ctx: Context): Int =
        p(ctx).getInt("interval_minutes", DEFAULT_INTERVAL_MIN).coerceIn(1, 1440)
    fun setIntervalMinutes(ctx: Context, v: Int) =
        p(ctx).edit().putInt("interval_minutes", v.coerceIn(1, 1440)).apply()

    fun isWakeGadgetBridgeEnabled(ctx: Context): Boolean =
        p(ctx).getBoolean("wake_gb_enabled", DEFAULT_WAKE_GB)
    fun setWakeGadgetBridgeEnabled(ctx: Context, v: Boolean) =
        p(ctx).edit().putBoolean("wake_gb_enabled", v).apply()

    fun getLookbackHours(ctx: Context): Int =
        p(ctx).getInt("lookback_hours", DEFAULT_LOOKBACK_HOURS).coerceIn(1, 24 * 30)
    fun setLookbackHours(ctx: Context, v: Int) =
        p(ctx).edit().putInt("lookback_hours", v.coerceIn(1, 24 * 30)).apply()

    fun getDailyStepGoal(ctx: Context): Int =
        p(ctx).getInt("step_goal", DEFAULT_STEP_GOAL).coerceIn(1000, 100000)
    fun setDailyStepGoal(ctx: Context, v: Int) =
        p(ctx).edit().putInt("step_goal", v.coerceIn(1000, 100000)).apply()

    // Enabled Health Connect categories (all enabled by default)
    fun isCategoryEnabled(ctx: Context, categoryId: String): Boolean =
        p(ctx).getBoolean("cat_enabled_$categoryId", true)

    fun setCategoryEnabled(ctx: Context, categoryId: String, enabled: Boolean) =
        p(ctx).edit().putBoolean("cat_enabled_$categoryId", enabled).apply()

    fun getEnabledCategoryIds(ctx: Context): Set<String> =
        HcCategory.entries.filter { isCategoryEnabled(ctx, it.id) }.map { it.id }.toSet()

    // Incremental sync cursors per protocol data_type
    fun getCursor(ctx: Context, dataType: String): Long =
        p(ctx).getLong("cursor_$dataType", 0L)

    fun setCursor(ctx: Context, dataType: String, ts: Long) {
        val prev = getCursor(ctx, dataType)
        if (ts > prev) {
            p(ctx).edit().putLong("cursor_$dataType", ts).apply()
        }
    }

    fun resetAllCursors(ctx: Context, sinceTs: Long = 0L) {
        val prefs = p(ctx)
        val ed = prefs.edit()
        for (key in prefs.all.keys) {
            if (key.startsWith("cursor_")) {
                if (sinceTs > 0L) ed.putLong(key, sinceTs) else ed.remove(key)
            }
        }
        ed.apply()
    }

    // Keys & TOFU
    fun getIdentityPrivB64(ctx: Context): String? = p(ctx).getString("id_priv", null)
    fun getIdentityPubB64(ctx: Context): String? = p(ctx).getString("id_pub", null)
    fun saveIdentity(ctx: Context, priv: String, pub: String) =
        p(ctx).edit().putString("id_priv", priv).putString("id_pub", pub).apply()

    fun ensureIdentityKeyPair(ctx: Context): X25519.KeyPair {
        val priv = getIdentityPrivB64(ctx)
        val pub = getIdentityPubB64(ctx)
        if (!priv.isNullOrBlank() && !pub.isNullOrBlank()) {
            return X25519.KeyPair(TeleGadgetCrypto.b64Decode(priv), TeleGadgetCrypto.b64Decode(pub))
        }
        val kp = X25519.generateKeyPair()
        saveIdentity(ctx, TeleGadgetCrypto.b64Encode(kp.privateKey), TeleGadgetCrypto.b64Encode(kp.publicKey))
        return kp
    }

    fun getClientFingerprint(ctx: Context): String {
        val kp = ensureIdentityKeyPair(ctx)
        return TeleGadgetCrypto.fingerprint(kp.publicKey)
    }

    fun getPinnedServerPubB64(ctx: Context): String? = p(ctx).getString("pinned_srv_pub", null)
    fun savePinnedServerPub(ctx: Context, pub: String) = p(ctx).edit().putString("pinned_srv_pub", pub).apply()
    fun clearPinnedServerPub(ctx: Context) = p(ctx).edit().remove("pinned_srv_pub").apply()

    fun getPinnedServerFingerprint(ctx: Context): String? {
        val b64 = getPinnedServerPubB64(ctx) ?: return null
        return runCatching { TeleGadgetCrypto.fingerprint(TeleGadgetCrypto.b64Decode(b64)) }.getOrNull()
    }
}
