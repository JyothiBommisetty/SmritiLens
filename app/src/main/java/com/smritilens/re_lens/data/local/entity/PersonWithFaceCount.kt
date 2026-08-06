package com.smritilens.re_lens.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded

/**
 * A [PersonEntity] joined with the count of that person's persisted face
 * captures, produced by a single Room aggregation query (no N+1 per-row
 * lookups). The UI model maps this count onto the display-only "registered
 * angles" field.
 */
data class PersonWithFaceCount(
    @Embedded val person: PersonEntity,
    @ColumnInfo(name = "faceAngleCount") val faceAngleCount: Int
)