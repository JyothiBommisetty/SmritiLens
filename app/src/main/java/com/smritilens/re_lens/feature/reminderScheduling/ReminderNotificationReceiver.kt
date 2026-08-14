package com.smritilens.re_lens.feature.reminderScheduling

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager.PERMISSION_GRANTED
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.smritilens.re_lens.MainActivity
import com.smritilens.re_lens.R
import com.smritilens.re_lens.core.model.PatientResponse
import com.smritilens.re_lens.core.model.ReminderStatus
import com.smritilens.re_lens.core.reminder.ReminderNotificationContent
import com.smritilens.re_lens.core.reminder.ReminderScheduler
import com.smritilens.re_lens.data.local.entity.ReminderEntity
import com.smritilens.re_lens.domain.repository.ReminderRepository
import dagger.hilt.android.AndroidEntryPoint
import java.time.LocalDateTime
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * The alarm target for [ReminderAlarmScheduler].
 *
 * On fire it loads the reminder from the database (never from a stale alarm
 * payload), skips reminders that no longer exist or are no longer
 * [ReminderStatus.ACTIVE], posts a notification through the stable channel,
 * and finally schedules the *next* occurrence for recurring reminders — a
 * one-time reminder that has passed is cancelled instead. Notification posting
 * is skipped when [Manifest.permission.POST_NOTIFICATIONS] is missing; alarms
 * and storage are unaffected and nothing crashes.
 *
 * All database work runs on an application-owned [CoroutineScope] through
 * [goAsync]; the receiver never blocks the main thread.
 */
@AndroidEntryPoint
class ReminderNotificationReceiver : BroadcastReceiver() {

    @Inject
    lateinit var reminderRepository: ReminderRepository

    @Inject
    lateinit var alarmScheduler: ReminderAlarmScheduler

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ReminderAlarmScheduler.ACTION_FIRE) return
        val reminderId = intent.getStringExtra(ReminderAlarmScheduler.EXTRA_REMINDER_ID) ?: return
        val pendingResult = goAsync()
        scope.launch {
            try {
                handleFire(context, reminderId)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun handleFire(context: Context, reminderId: String) {
        val reminder = reminderRepository.getById(reminderId) ?: return
        if (reminder.status != ReminderStatus.ACTIVE) return

        postNotification(context, reminder)

        val next = ReminderScheduler.nextFireTime(reminder, LocalDateTime.now())
        if (next != null) {
            alarmScheduler.schedule(reminderId, next)
        } else {
            alarmScheduler.cancel(reminderId)
        }
    }

    /** Posts the notification; does nothing when the runtime permission is missing. */
    private fun postNotification(context: Context, reminder: ReminderEntity) {
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PERMISSION_GRANTED
        ) {
            return
        }
        ensureChannel(context)
        val content = ReminderNotificationContent.content(reminder)
        val notification = NotificationCompat.Builder(context, content.channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(content.title)
            .setContentText(content.body.ifBlank { content.title })
            .setStyle(NotificationCompat.BigTextStyle().bigText(content.body.ifBlank { content.title }))
            .setContentIntent(contentIntent(context))
            .addAction(doneAction(context, reminder))
            .addAction(notNowAction(context, reminder))
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .build()
        NotificationManagerCompat.from(context)
            .notify(reminder.reminderId.hashCode(), notification)
    }

    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(ReminderNotificationContent.CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    ReminderNotificationContent.CHANNEL_ID,
                    ReminderNotificationContent.CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
    }

    private fun contentIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            NOTIFICATION_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun doneAction(context: Context, reminder: ReminderEntity) =
        responseAction(context, reminder, PatientResponse.TAKEN, DONE_ACTION_LABEL)

    private fun notNowAction(context: Context, reminder: ReminderEntity) =
        responseAction(context, reminder, PatientResponse.NO_RESPONSE, NOT_NOW_ACTION_LABEL)

    private fun responseAction(
        context: Context,
        reminder: ReminderEntity,
        response: PatientResponse,
        label: String
    ): NotificationCompat.Action {
        val intent = Intent(context, ReminderResponseReceiver::class.java).apply {
            action = ReminderResponseReceiver.ACTION_RESPONSE
            putExtra(ReminderAlarmScheduler.EXTRA_REMINDER_ID, reminder.reminderId)
            putExtra(ReminderResponseReceiver.EXTRA_PATIENT_RESPONSE, response.name)
        }
        return NotificationCompat.Action.Builder(
            R.drawable.ic_launcher_foreground,
            label,
            PendingIntent.getBroadcast(
                context,
                responseRequestCode(reminder.reminderId, response),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        ).build()
    }

    private fun responseRequestCode(reminderId: String, response: PatientResponse): Int =
        (reminderId.hashCode() and 0x3fffffff) + when (response) {
            PatientResponse.TAKEN -> 0
            PatientResponse.NO_RESPONSE -> 1_000_000
            PatientResponse.REFUSED -> 2_000_000
            PatientResponse.NOT_ASKED -> 3_000_000
        }

    private companion object {
        private const val NOTIFICATION_REQUEST_CODE = 0x5245
        private const val DONE_ACTION_LABEL = "Done"
        private const val NOT_NOW_ACTION_LABEL = "Not now"

        private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
