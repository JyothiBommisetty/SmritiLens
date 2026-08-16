package com.smritilens.re_lens.data.local.database

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DatabaseEncryptionMigratorTest {

    private fun requiresMigration(plaintextExists: Boolean, alreadyMigrated: Boolean): Boolean =
        DatabaseEncryptionMigrator.requiresMigration(plaintextExists, alreadyMigrated)

    @Test
    fun `plaintext present and not yet migrated requires migration`() {
        assertTrue(requiresMigration(plaintextExists = true, alreadyMigrated = false))
    }

    @Test
    fun `plaintext present after migration requires nothing`() {
        assertFalse(requiresMigration(plaintextExists = true, alreadyMigrated = true))
    }

    @Test
    fun `fresh install with no plaintext requires nothing`() {
        assertFalse(requiresMigration(plaintextExists = false, alreadyMigrated = false))
    }

    @Test
    fun `encrypted install with no plaintext requires nothing`() {
        assertFalse(requiresMigration(plaintextExists = false, alreadyMigrated = true))
    }

    @Test
    fun `decision is idempotent across repeated calls`() {
        val first = requiresMigration(plaintextExists = true, alreadyMigrated = false)
        val second = requiresMigration(plaintextExists = true, alreadyMigrated = false)
        assertEquals(first, second)
        assertTrue(first)
    }
}
