package com.smritilens.re_lens.feature.reminderScheduling

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.smritilens.re_lens.core.model.PatientResponse
import com.smritilens.re_lens.feature.reminders.ReminderResponseManager
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * The broadcast target for the patient-response actions ("Done" / "Not now")
 * attached to a posted reminder notification.
 *
 * This receiver is a thin adapter only: it decodes the reminder id and the
 * [PatientResponse] out of the incoming [Intent] and delegates the state
 * transition to [ReminderResponseManager]. All database work runs on an
 * application-owned [CoroutineScope] through [goAsync]; the receiver never
 * blocks the main thread.
 */
@AndroidEntryPoint
class ReminderResponseReceiver : BroadcastReceiver() {

    @Inject
    lateinit var responseManager: ReminderResponseManager

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_RESPONSE) return
        val reminderId = intent.getStringExtra(ReminderAlarmScheduler.EXTRA_REMINDER_ID) ?: return
        val responseName = intent.getStringExtra(EXTRA_PATIENT_RESPONSE) ?: return
        val response = PatientResponse.values().firstOrNull { it.name == responseName } ?: return
        val pendingResult = goAsync()
        scope.launch {
            try {
                responseManager.respond(reminderId, response)
            } finally {
                pendingResult.finish()
            }
        }
    }

    internal companion object {
        internal const val ACTION_RESPONSE = "com.smritilens.re_lens.action.REMINDER_RESPONSE"
        internal const val EXTRA_PATIENT_RESPONSE = "extra_patient_response"

        private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
