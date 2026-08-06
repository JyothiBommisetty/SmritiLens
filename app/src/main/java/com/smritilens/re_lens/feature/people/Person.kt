package com.smritilens.re_lens.feature.people

import com.smritilens.re_lens.core.model.CaregiverStatus

data class Person(
    val id: String,
    val name: String,
    val relationship: String,
    val notes: String?,
    val approvalStatus: CaregiverStatus,
    val registeredFaceAngles: Int,
    val registeredDate: String
)
