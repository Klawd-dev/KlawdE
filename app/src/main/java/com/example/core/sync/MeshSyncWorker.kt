package com.example.core.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.KlawdEApp
import com.example.core.notifications.KlawdENotifier
import com.example.core.time.DateUtil
import com.example.data.repository.SyncOutcome
import com.example.feature.widget.KlawdEWidgetUpdater
import java.util.concurrent.TimeUnit

/**
 * Periodic stale-while-revalidate background sync worker.
 * Updates Room silently, refreshes the Glance home-screen widget,
 * and posts a local notification when remote updates arrive.
 */
class MeshSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? KlawdEApp ?: return Result.failure()
        val repo = app.container.scheduleRepository
        val todayIso = DateUtil.todayIso()
        val profileId = repo.getActiveProfileIdOrDefault()

        val outcome = repo.refreshDay(profileId, todayIso, force = false)
        KlawdEWidgetUpdater.refreshAllWidgets(applicationContext)

        return when (outcome) {
            is SyncOutcome.Updated -> {
                if (outcome.source == "REMOTE") {
                    KlawdENotifier.notifySyncUpdate(
                        context = applicationContext,
                        title = "Расписание МЭШ обновлено",
                        message = "Свежие уроки, оценки и ДЗ уже сохранены локально",
                    )
                }
                Result.success()
            }
            SyncOutcome.SkippedFresh -> Result.success()
            is SyncOutcome.OfflineFallback -> Result.retry()
        }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "klawde_periodic_mesh_sync"

        fun schedulePeriodic(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
                .build()

            val request = PeriodicWorkRequestBuilder<MeshSyncWorker>(30, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
                .build()

            val wm = try {
                WorkManager.getInstance(context)
            } catch (_: IllegalStateException) {
                runCatching {
                    androidx.work.WorkManager.initialize(
                        context,
                        androidx.work.Configuration.Builder().build(),
                    )
                }
                runCatching { WorkManager.getInstance(context) }.getOrNull() ?: return
            }

            wm.enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }
}
