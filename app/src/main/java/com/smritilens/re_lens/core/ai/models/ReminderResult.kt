package com.smritilens.re_lens.core.ai.models

import java.time.LocalDateTime

data class ReminderResult(
    val title: String,
    val description: String?,
    val scheduledTime: LocalDateTime
)
