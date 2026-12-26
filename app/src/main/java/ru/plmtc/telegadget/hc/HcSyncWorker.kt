package ru.plmtc.telegadget.hc

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

class HcSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (!HcPrefs.isServiceEnabled(applicationContext)) return Result.success()
        runCatching {
            HcSyncService.startService(applicationContext, HcSyncService.ACTION_WATCHDOG_TICK)
        }
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "telegadget_hc_periodic_sync"

        fun schedule(ctx: Context) {
            val mins = HcPrefs.effectiveMinutes(ctx).coerceAtLeast(15).toLong()
            val req = PeriodicWorkRequestBuilder<HcSyncWorker>(mins, TimeUnit.MINUTES)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                req,
            )
        }

        fun cancel(ctx: Context) {
            WorkManager.getInstance(ctx).cancelUniqueWork(WORK_NAME)
        }
    }
}
