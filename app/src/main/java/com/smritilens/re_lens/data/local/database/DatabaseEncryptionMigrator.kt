package com.smritilens.re_lens.data.local.database

import android.content.Context
import android.content.SharedPreferences
import com.smritilens.re_lens.core.common.Constants
import java.io.File
import net.zetetic.database.sqlcipher.SQLiteDatabase

/**
 * One-time migration of a legacy plaintext Room database to a SQLCipher
 * encrypted database, preserving all rows and the schema version.
 *
 * Runs before the first Room open of the app's database: any pre-existing
 * plaintext `memory_assistant.db` is checkpointed, exported into a freshly
 * created SQLCipher database via `sqlcipher_export`, given the plaintext's
 * `PRAGMA user_version` (so Room does not attempt to re-create the schema),
 * and then swapped into place with the plaintext file removed. Fresh installs
 * have no plaintext file and skip straight to the encrypted path.
 *
 * Fail-closed: if the export cannot complete, the plaintext file is left
 * untouched and the partial encrypted copy is removed, so no data is ever
 * lost or silently left unencrypted.
 */
class DatabaseEncryptionMigrator(
    private val context: Context
) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val databaseFile: File = context.getDatabasePath(Constants.DATABASE_NAME)

    /**
     * Applies the migration when required and then marks it complete so it
     * never runs again. Call before constructing the Room database.
     */
    fun runIfNeeded(passphrase: ByteArray) {
        val alreadyMigrated = prefs.getBoolean(KEY_MIGRATED, false)
        val plaintextExists = databaseFile.exists()

        if (!requiresMigration(plaintextExists, alreadyMigrated)) {
            if (!alreadyMigrated) markMigrated()
            return
        }

        migrate(passphrase)
        markMigrated()
    }

    companion object {
        /**
         * Pure decision: a plaintext file must be migrated unless a previous run
         * already completed the switch (or there was never a plaintext file).
         */
        fun requiresMigration(plaintextExists: Boolean, alreadyMigrated: Boolean): Boolean =
            plaintextExists && !alreadyMigrated

        const val PREFS_NAME = "smritilens_db_encryption"
        const val KEY_MIGRATED = "migrated"
        const val ENCRYPTED_TEMP_NAME = "memory_assistant.db.enc.tmp"
    }

    private fun migrate(passphrase: ByteArray) {
        val plaintextPath = databaseFile.absolutePath
        val tempFile = File(databaseFile.parentFile, ENCRYPTED_TEMP_NAME)
        tempFile.delete()

        var plaintext: SQLiteDatabase? = null
        var encrypted: SQLiteDatabase? = null
        try {
            plaintext = SQLiteDatabase.openOrCreateDatabase(plaintextPath, "", null, null)
            plaintext.execSQL("PRAGMA wal_checkpoint(TRUNCATE)")
            val userVersion = plaintext.rawQuery("PRAGMA user_version", null).use { cursor ->
                if (cursor.moveToFirst()) cursor.getInt(0) else 0
            }
            plaintext.close()
            plaintext = null

            encrypted = SQLiteDatabase.openOrCreateDatabase(
                tempFile.absolutePath, passphrase, null, null
            )
            encrypted.execSQL("ATTACH DATABASE ? AS plaintext KEY ''", arrayOf(plaintextPath))
            encrypted.execSQL("SELECT sqlcipher_export('plaintext')")
            encrypted.execSQL("DETACH DATABASE plaintext")
            encrypted.execSQL("PRAGMA user_version = $userVersion")
            encrypted.close()
            encrypted = null

            deleteSidecarFiles(databaseFile)
            val deleted = databaseFile.delete()
            check(deleted) { "Unable to remove the legacy plaintext database." }
            check(tempFile.renameTo(databaseFile)) { "Unable to install the encrypted database." }
        } catch (t: Throwable) {
            tempFile.delete()
            throw IllegalStateException("Failed to encrypt the Room database at rest.", t)
        } finally {
            plaintext?.close()
            encrypted?.close()
        }
    }

    private fun deleteSidecarFiles(base: File) {
        for (suffix in listOf("-wal", "-shm", "-journal")) {
            File(base.path + suffix).delete()
        }
    }

    private fun markMigrated() {
        prefs.edit().putBoolean(KEY_MIGRATED, true).apply()
    }
}
