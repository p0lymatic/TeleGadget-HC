package ru.plmtc.telegadget.hc

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log

/**
 * Doze-resistant watchdog & restart receiver.
 * Uses AlarmManager.setAndAllowWhileIdle so sync ticks and service recovery survive
 * deep Doze and aggressive OEM task killers (Vivo OriginOS / FuntouchOS, MIUI, ColorOS).
 */
class HcWatchdogReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (!HcPrefs.isServiceEnabled(context)) return
        val action = intent?.action ?: ACTION_WATCHDOG_TICK
        Log.d(TAG, "Watchdog triggered ($action) -> ensuring HcSyncService is alive")
        val svcAction = when (action) {
            ACTION_RESTART_SERVICE -> HcSyncService.ACTION_START
            else -> HcSyncService.ACTION_WATCHDOG_TICK
        }
        runCatching {
            HcSyncService.startService(context, svcAction)
        }.onFailure {
            Log.w(TAG, "Watchdog startForegroundService failed: ${it.message}")
            HcSyncWorker.schedule(context)
        }
    }

    companion object {
        private const val TAG = "TGHcWatchdog"
        const val ACTION_WATCHDOG_TICK = "ru.plmtc.telegadget.hc.WATCHDOG_TICK"
        const val ACTION_RESTART_SERVICE = "ru.plmtc.telegadget.hc.RESTART_SERVICE"
        private const val REQ_WATCHDOG = 4210
        private const val REQ_RESTART = 4211

        fun scheduleNextTick(ctx: Context, delayMs: Long) {
            if (!HcPrefs.isServiceEnabled(ctx)) return
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pi = PendingIntent.getBroadcast(
                ctx,
                REQ_WATCHDOG,
                Intent(ctx, HcWatchdogReceiver::class.java).setAction(ACTION_WATCHDOG_TICK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val triggerAt = SystemClock.elapsedRealtime() + delayMs.coerceAtLeast(30_000L)
            runCatching {
                am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pi)
            }
        }

        fun scheduleQuickRestart(ctx: Context, delayMs: Long = 3_000L) {
            if (!HcPrefs.isServiceEnabled(ctx)) return
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pi = PendingIntent.getBroadcast(
                ctx,
                REQ_RESTART,
                Intent(ctx, HcWatchdogReceiver::class.java).setAction(ACTION_RESTART_SERVICE),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val triggerAt = SystemClock.elapsedRealtime() + delayMs
            runCatching {
                am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pi)
            }
        }

        fun cancel(ctx: Context) {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            for ((req, act) in listOf(REQ_WATCHDOG to ACTION_WATCHDOG_TICK, REQ_RESTART to ACTION_RESTART_SERVICE)) {
                val pi = PendingIntent.getBroadcast(
                    ctx,
                    req,
                    Intent(ctx, HcWatchdogReceiver::class.java).setAction(act),
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
                )
                if (pi != null) am.cancel(pi)
            }
        }
    }
}
