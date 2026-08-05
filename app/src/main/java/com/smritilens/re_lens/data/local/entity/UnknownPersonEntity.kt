package com.smritilens.re_lens.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.smritilens.re_lens.core.model.CaregiverStatus
import java.time.LocalDateTime

@Entity(tableName = "unknown_people")
data class UnknownPersonEntity(
    @PrimaryKey
    val unknownPersonId: String,
    val snapshotPath: String,
    val faceEmbedding: FloatArray,
    val conversationSummary: String?,
    val contextKeywords: List<String>,
    val confidenceScore: Float,
    val createdAt: LocalDateTime,
    val caregiverStatus: CaregiverStatus,
    val caregiverLabel: String?,
    val caregiverRelationship: String?
)
