package com.smritilens.re_lens.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDateTime

@Entity(tableName = "people")
data class PersonEntity(
    @PrimaryKey
    val personId: String,
    val name: String,
    val relationship: String,
    val notes: String?,
    val snapshotPath: String?,
    val highestConfidenceScore: Float?,
    val isApprovedByCaregiver: Boolean,
    val createdAt: LocalDateTime,
    val updatedAt: LocalDateTime
)
