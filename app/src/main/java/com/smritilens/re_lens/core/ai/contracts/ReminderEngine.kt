package com.smritilens.re_lens.core.ai.contracts

import com.smritilens.re_lens.core.ai.models.ReminderResult
import com.smritilens.re_lens.core.common.OperationResult

interface ReminderEngine {
    suspend fun extractReminder(transcript: String): OperationResult<ReminderResult>
}
