package ru.plmtc.telegadget.hc

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat

object BackgroundSurvivalHelper {

    data class SurvivalStatus(
        val batteryOptimizationIgnored: Boolean,
        val notificationsGranted: Boolean,
        val manufacturerLabel: String,
        val isAggressiveOem: Boolean,
        val hasDedicatedOemSettings: Boolean,
        val oemHint: String,
    )

    private val oemAutostartIntents: List<Pair<String, String>> = listOf(
        // Vivo / iQOO (OriginOS & FuntouchOS)
        "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
        "com.iqoo.secure" to "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager",
        "com.iqoo.secure" to "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity",
        "com.vivo.abe" to "com.vivo.abe.application.lifecycle.AppBackgroundPowerActivity",
        "com.iqoo.powersaving" to "com.iqoo.powersaving.PowerSavingManagerActivity",
        "com.iqoo.secure" to "com.iqoo.secure.MainGuideActivity",
        "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.PurviewTabActivity",
        // Xiaomi / Redmi / POCO (MIUI / HyperOS)
        "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity",
        "com.miui.powerkeeper" to "com.miui.powerkeeper.ui.HiddenAppsConfigActivity",
        // Oppo / Realme / OnePlus (ColorOS / OxygenOS)
        "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity",
        "com.oplus.battery" to "com.oplus.powermanager.fuelgaue.PowerUsageModelActivity",
        "com.oneplus.security" to "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity",
        // Huawei / Honor
        "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
        "com.huawei.systemmanager" to "com.huawei.systemmanager.optimize.process.ProtectActivity",
        // Samsung
        "com.samsung.android.lool" to "com.samsung.android.sm.battery.ui.BatteryActivity",
        "com.samsung.android.sm_cn" to "com.samsung.android.sm.ui.ram.AutoRunActivity",
        // Asus / Meizu / Letv
        "com.asus.mobilemanager" to "com.asus.mobilemanager.autostart.AutoStartActivity",
        "com.meizu.safe" to "com.meizu.safe.permission.SmartBGActivity",
    )

    fun isBatteryOptimizationIgnored(ctx: Context): Boolean {
        val pm = ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return pm.isIgnoringBatteryOptimizations(ctx.packageName)
    }

    fun isNotificationsGranted(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT < 33) return true
        return ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun getStatus(ctx: Context): SurvivalStatus {
        val mfr = (Build.MANUFACTURER ?: "Android").trim()
        val low = mfr.lowercase()
        val isAggressive = listOf("vivo", "iqoo", "xiaomi", "redmi", "poco", "oppo", "realme", "oneplus", "huawei", "honor", "meizu", "tecno", "infinix")
            .any { low.contains(it) }
        val oemHint = when {
            low.contains("vivo") || low.contains("iqoo") ->
                "Vivo / OriginOS: включи «Автозапуск» (Autostart) и «Высокое энергопотребление в фоне» (High background power), а также закрепи приложение в недавних."
            low.contains("xiaomi") || low.contains("redmi") || low.contains("poco") ->
                "Xiaomi / HyperOS: включи «Автозапуск» и выбери «Нет ограничений» в контроле активности."
            low.contains("oppo") || low.contains("realme") || low.contains("oneplus") ->
                "ColorOS / OxygenOS: разреши автозапуск и фоновую работу без ограничений."
            low.contains("huawei") || low.contains("honor") ->
                "EMUI / MagicOS: в «Запуск приложений» выбери ручное управление (Автозапуск + Работа в фоне)."
            low.contains("samsung") ->
                "Samsung OneUI: в Батарее выбери «Не ограничено» и убери из спящих приложений."
            else ->
                "Разреши работу без ограничений энергосбережения, чтобы сервис синхронизации не выгружался в фоне."
        }
        return SurvivalStatus(
            batteryOptimizationIgnored = isBatteryOptimizationIgnored(ctx),
            notificationsGranted = isNotificationsGranted(ctx),
            manufacturerLabel = mfr,
            isAggressiveOem = isAggressive,
            hasDedicatedOemSettings = findOemAutostartIntent(ctx) != null,
            oemHint = oemHint,
        )
    }

    fun requestIgnoreBatteryOptimizations(ctx: Context): Boolean {
        val intent = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${ctx.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { ctx.startActivity(intent); true }.getOrElse {
            openBatteryOptimizationList(ctx)
        }
    }

    fun openBatteryOptimizationList(ctx: Context): Boolean {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { ctx.startActivity(intent); true }.getOrElse {
            openAppDetailsSettings(ctx)
        }
    }

    fun openOemBackgroundSettings(ctx: Context): Boolean {
        val oemIntent = findOemAutostartIntent(ctx)
        if (oemIntent != null) {
            if (runCatching { ctx.startActivity(oemIntent); true }.getOrDefault(false)) {
                return true
            }
        }
        return openAppDetailsSettings(ctx)
    }

    fun openAppDetailsSettings(ctx: Context): Boolean {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${ctx.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { ctx.startActivity(intent); true }.getOrDefault(false)
    }

    private fun findOemAutostartIntent(ctx: Context): Intent? {
        val pm = ctx.packageManager
        for ((pkg, cls) in oemAutostartIntents) {
            val intent = Intent().apply {
                component = ComponentName(pkg, cls)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val resolved = runCatching {
                pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            }.getOrNull()
            if (resolved != null) return intent
        }
        return null
    }
}
