package com.smritilens.re_lens.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.smritilens.re_lens.core.model.SourceType
import java.time.LocalDateTime

@Entity(
    tableName = "memories",
    foreignKeys = [
        ForeignKey(
            entity = PersonEntity::class,
            parentColumns = ["personId"],
            childColumns = ["personId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["personId"])]
)
data class MemoryEntity(
    @PrimaryKey
    val memoryId: String,
    val personId: String?,
    val summary: String,
    val keywords: List<String>,
    val dateTime: LocalDateTime,
    val location: String?,
    val importanceScore: Float?,
    val sourceType: SourceType,
    val isPendingReview: Boolean,
    val isPositiveMemory: Boolean?
)
