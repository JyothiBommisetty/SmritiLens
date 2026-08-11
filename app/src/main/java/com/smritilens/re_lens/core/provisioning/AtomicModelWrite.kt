package com.smritilens.re_lens.core.provisioning

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * Crash-safe provisioning of large model files.
 *
 * Models (especially the Gemma `.gguf`, often multiple GB) must never be
 * written directly to their final name: a crash mid-copy would leave a file
 * that *looks* installed and the loaders would then fail (or skip re-copying)
 * forever. Every write here streams through a `.tmp` sibling and only an
 * atomic rename publishes it. A known-good target is never overwritten.
 *
 * All methods are pure `java.io`, so the behavior is exercised in JVM unit
 * tests.
 */
object AtomicModelWrite {

    private const val TMP_SUFFIX = ".tmp"

    /**
     * Copies a single model file into [target] atomically.
     *
     * Returns `true` when [target] exists and is usable afterwards. Never
     * overwrites an existing file. A `.tmp` sibling is removed on any failure
     * so no partial model is left behind.
     *
     * @param openSource opens the source stream (e.g. an app asset).
     * @param target the final model path (e.g. `filesDir/gemma_model.gguf`).
     * @param copy the copy operation, streaming by default.
     */
    fun copyFile(
        openSource: () -> InputStream,
        target: File,
        copy: (InputStream, OutputStream) -> Unit = { source, dest ->
            source.copyTo(dest)
        }
    ): Boolean {
        val parent = target.parentFile ?: return false
        if (!parent.exists() && !parent.mkdirs()) return false
        if (target.isFile) return true
        val tmp = File(parent, target.name + TMP_SUFFIX)
        return try {
            openSource().use { input ->
                tmp.outputStream().use { output -> copy(input, output) }
            }
            if (tmp.length() == 0L) {
                // A zero-byte "model" is unusable; do not publish it.
                tmp.delete()
                false
            } else if (target.isFile) {
                // Another writer published a model while we copied: keep it.
                tmp.delete()
                true
            } else if (tmp.renameTo(target)) {
                true
            } else {
                tmp.delete()
                false
            }
        } catch (e: IOException) {
            tmp.delete()
            false
        }
    }

    /**
     * Copies a model *directory tree* into [target] atomically.
     *
     * The tree is written to a `.tmp` sibling directory first and published by
     * renaming it to [target] only when [target] does not already exist.
     *
     * @param target the final model directory (e.g. `filesDir/vosk-model`).
     * @param listChildren lists the direct children of the relative path at
     *   the source; returns `null` when the path denotes a file.
     * @param openSource opens a file at the given relative source path.
     * @return `true` when [target] is a non-empty directory afterwards.
     */
    fun copyTree(
        target: File,
        listChildren: (String) -> List<String>?,
        openSource: (String) -> InputStream
    ): Boolean {
        val parent = target.parentFile ?: return false
        if (!parent.exists() && !parent.mkdirs()) return false
        if (target.isDirectory) return true
        val tmpDir = File(parent, target.name + TMP_SUFFIX)
        val copied = try {
            if (!tmpDir.mkdirs()) {
                false
            } else {
                copyTreeRecursive("", tmpDir, listChildren, openSource)
            }
        } catch (e: IOException) {
            false
        }
        if (!copied) {
            tmpDir.deleteRecursively()
            return false
        }
        return if (target.isDirectory) {
            tmpDir.deleteRecursively()
            true
        } else if (tmpDir.renameTo(target)) {
            true
        } else {
            tmpDir.deleteRecursively()
            false
        }
    }

    private fun copyTreeRecursive(
        relativePath: String,
        targetDir: File,
        listChildren: (String) -> List<String>?,
        openSource: (String) -> InputStream
    ): Boolean {
        val children = listChildren(relativePath) ?: return false
        var copiedAny = false
        for (child in children) {
            val childRelative =
                if (relativePath.isEmpty()) child else "$relativePath/$child"
            val childTarget = File(targetDir, child)
            val grandchildren = listChildren(childRelative)
            if (grandchildren != null && grandchildren.isNotEmpty()) {
                childTarget.mkdirs()
                if (copyTreeRecursive(childRelative, childTarget, listChildren, openSource)) {
                    copiedAny = true
                }
            } else if (grandchildren == null) {
                openSource(childRelative).use { input ->
                    childTarget.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                copiedAny = true
            }
        }
        return copiedAny
    }
}
