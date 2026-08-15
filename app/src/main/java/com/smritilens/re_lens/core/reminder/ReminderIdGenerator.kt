package com.smritilens.re_lens.core.reminder

import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Generates a fresh [ReminderEntity][com.smritilens.re_lens.data.local.entity.ReminderEntity]
 * primary key for manually created reminders.
 *
 * A DI seam so the pure [ReminderCreator] is deterministically testable; the
 * production implementation issues a random UUID, matching the generator
 * pattern already used for memories.
 */
interface ReminderIdGenerator {

    fun generate(): String
}

/** Production [ReminderIdGenerator]: a random UUID string. */
@Singleton
class UuidReminderIdGenerator @Inject constructor() : ReminderIdGenerator {

    override fun generate(): String = UUID.randomUUID().toString()
}
