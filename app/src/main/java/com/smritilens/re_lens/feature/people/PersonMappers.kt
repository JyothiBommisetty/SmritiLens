package com.smritilens.re_lens.feature.people

import com.smritilens.re_lens.core.model.CaregiverStatus
import com.smritilens.re_lens.data.local.entity.PersonEntity
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Maps between the Room persistence model ([PersonEntity]) and the
 * feature-layer display model ([Person]).
 *
 * Only the entity → UI direction exists here, deliberately. Creating a new
 * person requires fresh timestamps, and editing must preserve the entity's
 * createdAt/updatedAt/snapshot/confidence fields; therefore the write path
 * constructs [PersonEntity] explicitly in its ViewModel instead of using a
 * lossy reverse mapper.
 *
 * [faceAngleCount] is intentionally a required parameter: the UI wants a
 * number of registered face angles, which the schema does not store. It must
 * come from a real Room aggregation query in the caller — never fabricated.
 */
fun PersonEntity.toPerson(faceAngleCount: Int): Person = Person(
    id = personId,
    name = name,
    relationship = relationship,
    notes = notes,
    approvalStatus = caregiverStatus(),
    registeredFaceAngles = faceAngleCount,
    registeredDate = registeredDate()
)

/**
 * `isApprovedByCaregiver` is a Boolean, but the UI can express three states
 * (APPROVED / UNREVIEWED / REJECTED). A Boolean can only represent two of
 * them, so REJECTED is not currently reachable from the schema. The mapping
 * preserves exactly what the data can represent — nothing more.
 */
private fun PersonEntity.caregiverStatus(): CaregiverStatus =
    if (isApprovedByCaregiver) CaregiverStatus.APPROVED else CaregiverStatus.UNREVIEWED

/** Formats the persisted registration timestamp for display. */
private fun PersonEntity.registeredDate(): String =
    createdAt.format(
        DateTimeFormatter.ofPattern(REGISTERED_DATE_PATTERN, Locale.getDefault())
    )

private const val REGISTERED_DATE_PATTERN = "MMM d, yyyy"
