package com.garagesync.app.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.garagesync.app.GarageSyncApplication
import com.garagesync.app.MainActivity
import com.garagesync.app.R
import com.garagesync.app.data.logic.ReminderItem
import com.garagesync.app.data.logic.VehicleData
import com.garagesync.app.data.logic.daysUntil
import com.garagesync.app.data.logic.reachedOffset
import com.garagesync.app.data.logic.reminderItems
import com.garagesync.app.util.fullDate
import com.garagesync.app.util.km
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

private const val CHANNEL_ID = "reminders"
private const val SERVICE_NOTICE_KM = 500.0

class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val graph = (applicationContext as GarageSyncApplication).appGraph
        val prefs = graph.settings.prefs.value
        val uid = graph.authRepository.currentUser?.uid ?: return Result.success()
        if (!prefs.remindersOn || !canNotify(applicationContext)) return Result.success()

        return runCatching {
            withTimeoutOrNull(60_000) {
                graph.vehicleRepository.observeVehiclesForUser(uid).first().forEach { vehicle ->
                    val data = VehicleData(
                        vehicle,
                        graph.fuelRepository.observeEntries(vehicle.id).first(),
                        graph.serviceRepository.observeEntries(vehicle.id).first(),
                    )
                    val items = reminderItems(
                        vehicle,
                        graph.paperRepository.observeDocuments(vehicle.id).first(),
                        graph.vehicleRepository.observeReminders(vehicle.id).first(),
                    )
                    items.forEach { notifyIfDue(it, data, prefs.reminderDays) }
                }
            }
        }.fold({ Result.success() }, { Result.retry() })
    }

    private fun notifyIfDue(item: ReminderItem, data: VehicleData, offsets: Set<Int>) {
        val settings = (applicationContext as GarageSyncApplication).appGraph.settings
        val name = data.vehicle.name
        item.dueMillis?.let { due ->
            val days = daysUntil(due)
            val offset = reachedOffset(days, offsets)
            if (offset != null && settings.markNotified("${item.id}:$due:$offset")) {
                val left = when (days) {
                    0 -> "due today"
                    1 -> "due tomorrow"
                    else -> "due in $days days"
                }
                show("${item.id}:$due", "${item.title} $left", "$name, ${fullDate(due)}")
            }
        }
        item.dueKm?.let { due ->
            val left = due - data.odometer
            if (offsets.isNotEmpty() && left <= SERVICE_NOTICE_KM && settings.markNotified("${item.id}:km:$due")) {
                show("${item.id}:km", item.title, if (left > 0) "$name, ${km(left)} left" else "$name, due at ${km(due)}")
            }
        }
    }

    private fun show(tag: String, title: String, text: String) {
        val context = applicationContext
        if (!canNotify(context)) return
        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Reminders", NotificationManager.IMPORTANCE_DEFAULT),
        )
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        @Suppress("MissingPermission")
        manager.notify(tag, 1, notification)
    }

    companion object {
        fun canNotify(context: Context): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

        fun schedule(context: Context) {
            val now = LocalDateTime.now()
            val nine = now.toLocalDate().atTime(9, 0).let { if (it.isAfter(now)) it else it.plusDays(1) }
            val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(Duration.between(now, nine))
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork("reminders", ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
