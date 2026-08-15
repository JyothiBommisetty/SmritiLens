package com.smritilens.re_lens.core.storage

import java.io.File

/**
 * The storage categories surfaced by the Storage screen.
 *
 * @param displayName stable, user-facing label (never a path — app-private
 *   paths must not be exposed in the UI).
 */
enum class StorageCategory(val displayName: String) {
    FACE_CAPTURES("Face photos"),
    RECOGNITION_CAPTURES("Recognition captures"),
    CONVERSATION_STAGING("Temporary conversation data"),
    AI_MODELS("AI models"),
    DATABASE("Database")
}

/** One category's measured footprint. */
data class StorageCategoryUsage(
    val category: StorageCategory,
    val bytes: Long,
    val fileCount: Int
)

/**
 * Pure-JVM measurements of the app's on-disk footprint.
 *
 * No Android types are used, so everything here is testable on a plain JVM.
 * The scanner only *reads* the file system (sizes and file lists); it never
 * creates or deletes anything. Deletion of orphaned capture files is left to
 * [FileStorageManager.delete], the single owner of on-device file deletion.
 *
 * ## Layout
 *
 * The measured roots mirror the app's actual layout:
 *
 *  - face captures:  `{root}/face_captures/{personId}/{angle}_{ts}.jpg`
 *  - recognition:    `{root}/recognition_captures/recognition_{ts}.jpg`
 *  - staging:        `{root}/conversation_artifact_staging` (transient by design)
 *  - models:         `{root}/vosk-model`, `{root}/gemma_model.gguf`,
 *    `{root}/face_embedding.tflite`
 *  - database:       the Room database plus its `-wal` / `-shm` sidecars
 *
 * ## Orphan semantics
 *
 * A capture file is "orphaned" when no database row references its absolute
 * path: face-capture rows (`face_captures.imagePath`) for `face_captures/`,
 * and unknown-person / promoted-person snapshot paths
 * (`unknown_people.snapshotPath`, `people.snapshotPath`) for
 * `recognition_captures/`. Orphaned files have no consumer and are safe to
 * remove through an explicit user action.
 */
object StorageUsageScanner {

    /**
     * Computes the footprint of every category in [roots].
     *
     * Each category may have several roots (the models category spans a
     * directory plus two model files; the database category spans the main
     * file plus its WAL and SHM sidecars). Missing roots count as empty.
     */
    fun scan(roots: Map<StorageCategory, List<File>>): List<StorageCategoryUsage> =
        StorageCategory.entries.map { category ->
            val files = roots[category].orEmpty()
            StorageCategoryUsage(
                category = category,
                bytes = files.sumOf { totalBytes(it) },
                fileCount = files.sumOf { totalFileCount(it) }
            )
        }

    /**
     * Returns every regular file under [capturesRoot] and [recognitionRoot]
     * whose absolute path is not referenced by any database row.
     *
     * Only regular files are returned (directories and transient files are
     * skipped). A missing directory yields no orphans.
     */
    fun findOrphanedCaptureFiles(
        capturesRoot: File,
        recognitionRoot: File,
        referencedCapturePaths: Set<String>,
        referencedRecognitionPaths: Set<String>
    ): List<File> {
        val orphans = mutableListOf<File>()
        collectFiles(capturesRoot).forEach { file ->
            if (file.absolutePath !in referencedCapturePaths) orphans.add(file)
        }
        collectFiles(recognitionRoot).forEach { file ->
            if (file.absolutePath !in referencedRecognitionPaths) orphans.add(file)
        }
        return orphans
    }

    /** Total bytes of [root]: a regular file's length, or the recursive sum of a directory. */
    fun totalBytes(root: File): Long {
        if (!root.exists()) return 0L
        if (root.isFile) return root.length()
        if (!root.isDirectory) return 0L
        return root.listFiles().orEmpty().sumOf { totalBytes(it) }
    }

    /** Number of regular files at or below [root]. */
    fun totalFileCount(root: File): Int {
        if (!root.exists() || root.isFile) return if (root.isFile) 1 else 0
        if (!root.isDirectory) return 0
        return root.listFiles().orEmpty().sumOf { totalFileCount(it) }
    }

    private fun collectFiles(root: File): List<File> {
        if (!root.exists() || !root.isDirectory) return emptyList()
        return root.listFiles().orEmpty().flatMap { child ->
            when {
                child.isFile -> listOf(child)
                child.isDirectory -> collectFiles(child)
                else -> emptyList()
            }
        }
    }
}
