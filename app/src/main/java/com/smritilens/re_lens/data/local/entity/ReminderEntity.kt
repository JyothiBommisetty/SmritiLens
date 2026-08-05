package com.smritilens.re_lens.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.smritilens.re_lens.core.model.PatientResponse
import com.smritilens.re_lens.core.model.ReminderStatus
import com.smritilens.re_lens.core.model.RepeatRule
import java.time.LocalDateTime

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey
    val reminderId: String,
    val title: String,
    val description: String?,
    val reminderTime: LocalDateTime,
    val repeatRule: RepeatRule,
    val status: ReminderStatus,
    val medicineTag: String?,
    val patientResponse: PatientResponse,
    val addedByCaregiver: Boolean
)
