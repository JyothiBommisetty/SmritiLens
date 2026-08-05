package com.smritilens.re_lens.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.smritilens.re_lens.core.model.CaptureAngle
import java.time.LocalDateTime

@Entity(
    tableName = "face_embeddings",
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
data class FaceEmbeddingEntity(
    @PrimaryKey
    val embeddingId: String,
    val personId: String,
    val embedding: FloatArray,
    val captureAngle: CaptureAngle,
    val createdAt: LocalDateTime
)
