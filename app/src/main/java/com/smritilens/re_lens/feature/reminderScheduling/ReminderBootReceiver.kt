package com.smritilens.re_lens.feature.reminderScheduling

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.smritilens.re_lens.domain.repository.ReminderRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Re-arms every reminder alarm after the device reboots. The database is the
 * source of truth: the current set of reminders is loaded and
 * [ReminderAlarmScheduler.sync] schedules each next occurrence, cancels alarms
 * for reminders that are gone, and (by virtue of [ReminderScheduler]'s missed
 * policy) never emits a burst of catch-up notifications for one-time reminders
 * that fired while the device was off.
 */
@AndroidEntryPoint
class ReminderBootReceiver : BroadcastReceiver() {

    @Inject
    lateinit var reminderRepository: ReminderRepository

    @Inject
    lateinit var alarmScheduler: ReminderAlarmScheduler

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        scope.launch {
            try {
                val reminders = reminderRepository.observeAll().first()
                alarmScheduler.sync(reminders)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
