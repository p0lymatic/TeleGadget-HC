package ru.plmtc.telegadget.hc

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val supported = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_LOCKED_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == "android.intent.action.QUICKBOOT_POWERON" ||
            action == "com.htc.intent.action.QUICKBOOT_POWERON"
        if (supported && HcPrefs.isServiceEnabled(context)) {
            HcSyncWorker.schedule(context)
            HcWatchdogReceiver.scheduleNextTick(context, HcPrefs.getIntervalMinutes(context) * 60_000L)
            runCatching { HcSyncService.startService(context, HcSyncService.ACTION_START) }
        }
    }
}
