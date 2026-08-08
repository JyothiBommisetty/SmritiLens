package com.smritilens.re_lens.core.memory.builder

import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sources unique, stable memory identifiers.
 *
 * Kept behind an interface so [MemoryBuilder] can be exercised deterministically
 * in pure-JVM tests (a fixed generator) while production uses
 * [UuidMemoryIdGenerator].
 */
fun interface MemoryIdGenerator {

    /** Returns a new unique identifier. */
    fun generate(): String
}

/** Production [MemoryIdGenerator] using a random [UUID], matching app-wide id convention. */
@Singleton
class UuidMemoryIdGenerator @Inject constructor() : MemoryIdGenerator {
    override fun generate(): String = UUID.randomUUID().toString()
}
