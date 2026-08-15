package com.smritilens.re_lens.core.storage

import android.content.Context
import com.smritilens.re_lens.core.common.Constants
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * App-private storage locations used by the Storage screen.
 *
 * A thin Android adapter that keeps [android.content.Context] out of
 * ViewModels: it exposes only the app-private files directory and the Room
 * database file (plus its sidecars, derived in the ViewModel). Nothing here
 * measures, creates or deletes files — it answers "where is X".
 */
@Singleton
class StorageLocations @Inject constructor(
    @param:ApplicationContext private val context: Context
) {

    /** The app-private files directory that holds every user-generated image. */
    val filesDirectory: File
        get() = context.filesDir

    /** The Room database file (WAL/SHM sidecars are derived as `<name>-wal` / `<name>-shm`). */
    val databaseFile: File
        get() = context.getDatabasePath(Constants.DATABASE_NAME)
}
