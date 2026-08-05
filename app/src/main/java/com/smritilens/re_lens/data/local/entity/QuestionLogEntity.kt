package com.smritilens.re_lens.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDateTime

@Entity(
    tableName = "question_logs",
    foreignKeys = [
        ForeignKey(
            entity = MemoryEntity::class,
            parentColumns = ["memoryId"],
            childColumns = ["matchedMemoryId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index(value = ["matchedMemoryId"])]
)
data class QuestionLogEntity(
    @PrimaryKey
    val questionId: String,
    val queryText: String,
    val queryKeywords: List<String>,
    val timestamp: LocalDateTime,
    val matchedMemoryId: String?,
    val repeatCount: Int,
    val lastAskedAt: LocalDateTime
)
