package com.smritilens.re_lens.feature.reminderScheduling

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import com.smritilens.re_lens.core.reminder.ReminderScheduler
import com.smritilens.re_lens.data.local.entity.ReminderEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The thin Android layer that owns [AlarmManager]: converting pure
 * [ReminderScheduler] fire times into real, exact alarms.
 *
 * ## Identity
 *
 * Every alarm for a reminder is a deterministic [PendingIntent] derived only
 * from [ReminderEntity.reminderId] (action, data URI, extras). Re-scheduling
 * the same reminder therefore *replaces* the previous alarm instead of
 * creating a duplicate, and cancelling needs only the same id. There are no
 * random request codes.
 *
 * ## Safety
 *
 * Exact alarms are preferred (`setExactAndAllowWhileIdle`) but never required:
 * on devices where the exact-alarm special access is missing, a
 * [SecurityException] is caught and the alarm falls back to the same wake-up
 * behaviour without exactness. Scheduling failures never crash callers.
 */
@Singleton
class ReminderAlarmScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    private val trackedIds = mutableSetOf<String>()

    /**
     * Reconciles every alarm with the current set of reminders: schedules each
     * reminder's next fire time, and cancels any alarm whose reminder no
     * longer exists (deleted) or no longer has a future occurrence (completed,
     * dismissed, cancelled, or a passed one-time reminder). Idempotent and
     * deterministic for a given input.
     */
    fun sync(reminders: List<ReminderEntity>) {
        val plan = ReminderScheduler.syncPlan(reminders, LocalDateTime.now())
        val planned = plan.map { it.reminderId }.toSet()
        plan.forEach { spec -> schedule(spec.reminderId, spec.fireTime) }
        trackedIds.filterNot { it in planned }.forEach { cancel(it) }
    }

    /**
     * Schedules (or replaces) the alarm for [reminderId] at [fireTime].
     *
     * Exact alarms are intentionally best-effort: the app does not request the
     * [android.Manifest.permission.SCHEDULE_EXACT_ALARM] special app-op, so on
     * devices without that access the [SecurityException] is caught and the
     * alarm falls back to an inexact wake-up alarm with the same trigger time.
     */
    @SuppressLint("MissingPermission")
    fun schedule(reminderId: String, fireTime: LocalDateTime) {
        val pendingIntent = alarmPendingIntent(reminderId)
        val triggerAtMillis = fireTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        try {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }
        trackedIds.add(reminderId)
    }

    /** Cancels any alarm for [reminderId]; safe when none is scheduled. */
    fun cancel(reminderId: String) {
        alarmManager.cancel(alarmPendingIntent(reminderId))
        trackedIds.remove(reminderId)
    }

    private fun alarmPendingIntent(reminderId: String): PendingIntent {
        val intent = Intent(context, ReminderNotificationReceiver::class.java).apply {
            action = ACTION_FIRE
            data = "reminder://$reminderId".toUri()
            putExtra(EXTRA_REMINDER_ID, reminderId)
        }
        return PendingIntent.getBroadcast(
            context,
            reminderId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    internal companion object {
        internal const val ACTION_FIRE = "com.smritilens.re_lens.action.FIRE_REMINDER"
        internal const val EXTRA_REMINDER_ID = "extra_reminder_id"
    }
}
