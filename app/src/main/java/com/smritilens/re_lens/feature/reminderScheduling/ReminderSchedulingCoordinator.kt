package com.smritilens.re_lens.feature.reminderScheduling

import com.smritilens.re_lens.domain.repository.ReminderRepository
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Application-lived coordinator that keeps alarms in sync with the database.
 *
 * A single long-lived collector of [ReminderRepository.observeAll] reconciles
 * the alarms on every insert, update, status change or delete — there is no
 * per-method call-back plumbing. [start] is idempotent and safe to call from
 * application startup; scheduling failures are non-fatal (alarms stay exactly
 * as they were until the next emission), while [CancellationException] always
 * propagates unchanged.
 */
@Singleton
class ReminderSchedulingCoordinator @Inject constructor(
    private val reminderRepository: ReminderRepository,
    private val alarmScheduler: ReminderAlarmScheduler
) {

    private val started = AtomicBoolean(false)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Begins (once) the app-lived reconciliation loop. Non-blocking. */
    fun start() {
        if (!started.compareAndSet(false, true)) return
        scope.launch {
            try {
                reminderRepository.observeAll().collect { reminders ->
                    try {
                        alarmScheduler.sync(reminders)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // Non-fatal: alarms remain as-is until the next emission.
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Non-fatal: a terminated flow must not take the process down.
            }
        }
    }
}
