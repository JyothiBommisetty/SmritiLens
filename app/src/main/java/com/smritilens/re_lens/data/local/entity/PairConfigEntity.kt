package com.smritilens.re_lens.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDateTime

@Entity(tableName = "pair_configs")
data class PairConfigEntity(
    @PrimaryKey
    val pairToken: String,
    val patientDeviceId: String,
    val caregiverDeviceId: String,
    val pairedAt: LocalDateTime,
    val caregiverName: String?,
    val caregiverPhone: String?
)
