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

val SAMPLE_PEOPLE = listOf(
    Person(
        id = "person-001",
        name = "Sarah Chen",
        relationship = "Daughter",
        notes = "Primary caregiver. Visits every weekend.",
        approvalStatus = CaregiverStatus.APPROVED,
        registeredFaceAngles = 5,
        registeredDate = "Mar 12, 2026"
    ),
    Person(
        id = "person-002",
        name = "Rajesh Patel",
        relationship = "Son-in-law",
        notes = "Helps with the morning walk.",
        approvalStatus = CaregiverStatus.APPROVED,
        registeredFaceAngles = 4,
        registeredDate = "Mar 14, 2026"
    ),
    Person(
        id = "person-003",
        name = "Margaret Lee",
        relationship = "Home nurse",
        notes = "New caregiver. Faces pending review.",
        approvalStatus = CaregiverStatus.UNREVIEWED,
        registeredFaceAngles = 0,
        registeredDate = "Aug 1, 2026"
    )
)
