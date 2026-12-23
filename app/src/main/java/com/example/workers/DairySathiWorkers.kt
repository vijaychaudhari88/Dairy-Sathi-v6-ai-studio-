package com.example.workers

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.MainActivity
import com.example.R
import com.example.data.local.AlertPriority
import com.example.di.AppContainer
import com.example.domain.alerts.AlertEvaluator
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.concurrent.TimeUnit

object DairyNotificationChannels {
    const val CHANNEL_RED_CRITICAL = "dairy_red_critical"
    const val CHANNEL_ORANGE_ACTION = "dairy_orange_action"
    const val CHANNEL_YELLOW_SYNC = "dairy_yellow_sync"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = context.getSystemService(NotificationManager::class.java) ?: return
        val channels = listOf(
            NotificationChannel(CHANNEL_RED_CRITICAL, "Critical Vet & Maternity Alerts", NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(CHANNEL_ORANGE_ACTION, "Daily Breeding & Health Reminders", NotificationManager.IMPORTANCE_DEFAULT),
            NotificationChannel(CHANNEL_YELLOW_SYNC, "Sync & Scheduled Reports", NotificationManager.IMPORTANCE_LOW)
        )
        mgr.createNotificationChannels(channels)
    }

    fun isInQuietHoursDnd(hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): Boolean =
        hourOfDay >= 21 || hourOfDay < 6
}

class AdaptiveSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val container = AppContainer.getInstance(applicationContext)
        val farmerId = container.prefs.getActiveFarmerId()
        val summary = container.syncEngine.runFullSync(farmerId)
        return if (summary.errorMessage != null) Result.retry() else Result.success()
    }
}

class AlertNotificationWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        DairyNotificationChannels.ensureChannels(applicationContext)
        val container = AppContainer.getInstance(applicationContext)
        val farmerId = container.prefs.getActiveFarmerId()
        val alerts = AlertEvaluator.evaluateLiveAlerts(
            animals = container.db.herdBreedingDao().getAllAnimalsOnce(farmerId),
            aiRecords = container.db.herdBreedingDao().observeAiRecords(farmerId).first(),
            episodes = container.db.healthMilkFinanceDao().observeHealthEpisodes(farmerId).first(),
            vaccinations = container.db.healthMilkFinanceDao().observeVaccinations(farmerId).first(),
            policies = container.db.healthMilkFinanceDao().observePolicies(farmerId).first(),
            losses = container.db.herdBreedingDao().observePregnancyLosses(farmerId).first(),
            persistedAlerts = container.db.healthMilkFinanceDao().observeActiveAlerts(farmerId).first()
        )
        val topAlert = alerts.firstOrNull() ?: return Result.success()
        // Respect Quiet Hours 21:00-06:00 except RED Emergencies
        if (DairyNotificationChannels.isInQuietHoursDnd() && topAlert.priority != AlertPriority.RED) {
            return Result.success()
        }
        postAlertNotification(
            applicationContext,
            channelId = when (topAlert.priority) {
                AlertPriority.RED -> DairyNotificationChannels.CHANNEL_RED_CRITICAL
                AlertPriority.ORANGE -> DairyNotificationChannels.CHANNEL_ORANGE_ACTION
                else -> DairyNotificationChannels.CHANNEL_YELLOW_SYNC
            },
            notificationId = topAlert.alertId.hashCode(),
            title = topAlert.title,
            body = topAlert.description
        )
        return Result.success()
    }
}

class RetainedPlacentaTimerWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val animalName = inputData.getString("animalName") ?: "Cow"
        DairyNotificationChannels.ensureChannels(applicationContext)
        postAlertNotification(
            applicationContext,
            channelId = DairyNotificationChannels.CHANNEL_RED_CRITICAL,
            notificationId = 18001,
            title = "URGENT 18h Retained Placenta: $animalName",
            body = "18 hours passed post-loss/calving. Call veterinary doctor immediately — do NOT pull forcefully."
        )
        return Result.success()
    }
}

class OvernightAiWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (hour !in 2..5) return Result.success()
        val container = AppContainer.getInstance(applicationContext)
        val farmerId = container.prefs.getActiveFarmerId()
        val queued = container.db.healthMilkFinanceDao().getQueuedAiRequests(farmerId)
        for (req in queued.take(5)) {
            container.db.healthMilkFinanceDao().insertDeferredAi(
                req.copy(status = "COMPLETED", completedAt = System.currentTimeMillis(), resultSummary = "Processed in 2-4 AM window")
            )
        }
        return Result.success()
    }
}

class NightlyMaintenanceWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val container = AppContainer.getInstance(applicationContext)
        val farmerId = container.prefs.getActiveFarmerId()
        container.backupEngine.run8PointIntegrityAudit(farmerId)
        container.queryCacheManager.pruneExpired()
        container.mediaStorageManager.purgeTempReceiptsOlderThan(48)
        container.prefs.setLastNightlyMaintenanceMs(System.currentTimeMillis())
        return Result.success()
    }
}

private fun postAlertNotification(
    context: Context,
    channelId: String,
    notificationId: Int,
    title: String,
    body: String
) {
    val mgr = context.getSystemService(NotificationManager::class.java) ?: return
    val intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val pi = PendingIntent.getActivity(
        context,
        notificationId,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val notif = NotificationCompat.Builder(context, channelId)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle(title)
        .setContentText(body)
        .setContentIntent(pi)
        .setAutoCancel(true)
        .build()
    runCatching { mgr.notify(notificationId, notif) }
}

object DairyWorkScheduler {
    fun schedulePeriodicWorkers(context: Context) {
        val wm = WorkManager.getInstance(context)
        val netConstraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        wm.enqueueUniquePeriodicWork(
            "dairy_adaptive_sync",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<AdaptiveSyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(netConstraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
        )
        wm.enqueueUniquePeriodicWork(
            "dairy_alert_digest",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<AlertNotificationWorker>(4, TimeUnit.HOURS).build()
        )
        wm.enqueueUniquePeriodicWork(
            "dairy_overnight_ai",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<OvernightAiWorker>(6, TimeUnit.HOURS)
                .setConstraints(netConstraints)
                .build()
        )
        wm.enqueueUniquePeriodicWork(
            "dairy_nightly_maintenance",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<NightlyMaintenanceWorker>(24, TimeUnit.HOURS).build()
        )
    }

    fun scheduleRetainedPlacenta18hTimer(context: Context, animalId: String, animalName: String) {
        val req = OneTimeWorkRequestBuilder<RetainedPlacentaTimerWorker>()
            .setInitialDelay(18, TimeUnit.HOURS)
            .setInputData(workDataOf("animalId" to animalId, "animalName" to animalName))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "rp_18h_$animalId",
            ExistingWorkPolicy.REPLACE,
            req
        )
    }
}
