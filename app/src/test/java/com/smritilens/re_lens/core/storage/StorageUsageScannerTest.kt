package com.smritilens.re_lens.core.storage

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Pure-JVM tests for [StorageUsageScanner]. Temporary directories come from
 * `java.nio.file.Files`; no Android types or test dependencies beyond JUnit.
 */
class StorageUsageScannerTest {

    private lateinit var root: File

    @Before
    fun setUp() {
        root = Files.createTempDirectory("storage_usage_scanner").toFile()
    }

    private fun file(path: String, content: String): File =
        File(root, path).apply {
            parentFile?.mkdirs()
            writeText(content)
        }

    @Test
    fun scan_aggregatesRecursiveDirectorySizes() {
        file("face_captures/person-1/FRONT_x.jpg", "1234")
        file("face_captures/person-1/LEFT_y.jpg", "56")

        val usage = StorageUsageScanner.scan(
            mapOf(StorageCategory.FACE_CAPTURES to listOf(File(root, "face_captures")))
        )

        val category = usage.single { it.category == StorageCategory.FACE_CAPTURES }
        assertEquals(4L + 2L, category.bytes)
        assertEquals(2, category.fileCount)
    }

    @Test
    fun scan_singleFileRoot_countsItself() {
        val file = file("gemma_model.gguf", "12345678")

        val usage = StorageUsageScanner.scan(
            mapOf(StorageCategory.AI_MODELS to listOf(file))
        )

        val category = usage.single { it.category == StorageCategory.AI_MODELS }
        assertEquals(8L, category.bytes)
        assertEquals(1, category.fileCount)
    }

    @Test
    fun scan_multipleRoots_areSummed() {
        file("vosk-model/am/conf", "111")
        file("gemma_model.gguf", "222")
        file("face_embedding.tflite", "333")

        val usage = StorageUsageScanner.scan(
            mapOf(
                StorageCategory.AI_MODELS to listOf(
                    File(root, "vosk-model"),
                    File(root, "gemma_model.gguf"),
                    File(root, "face_embedding.tflite")
                )
            )
        )

        val category = usage.single { it.category == StorageCategory.AI_MODELS }
        assertEquals(3L + 3L + 3L, category.bytes)
        assertEquals(3, category.fileCount)
    }

    @Test
    fun scan_missingRoots_countAsEmpty() {
        val usage = StorageUsageScanner.scan(
            mapOf(
                StorageCategory.DATABASE to listOf(File(root, "absent.db")),
                StorageCategory.CONVERSATION_STAGING to listOf(File(root, "missing"))
            )
        )

        usage.forEach { assertEquals(0L, it.bytes); assertEquals(0, it.fileCount) }
    }

    @Test
    fun scan_returnsEveryCategoryInOrder() {
        val usage = StorageUsageScanner.scan(emptyMap())

        assertEquals(StorageCategory.entries.toList(), usage.map { it.category })
    }

    @Test
    fun findOrphanedCaptureFiles_onlyUnreferencedFiles() {
        val referencedCapture = file(
            "face_captures/person-1/FRONT_x.jpg", "aaaa"
        )
        val orphanCapture = file(
            "face_captures/person-1/LEFT_y.jpg", "bbbb"
        )
        val referencedUnknown = file(
            "recognition_captures/recognition_a.jpg", "cccc"
        )
        val referencedPerson = file(
            "recognition_captures/recognition_b.jpg", "dddd"
        )
        val orphanRecognition = file(
            "recognition_captures/recognition_c.jpg", "eeee"
        )

        val orphans = StorageUsageScanner.findOrphanedCaptureFiles(
            capturesRoot = File(root, "face_captures"),
            recognitionRoot = File(root, "recognition_captures"),
            referencedCapturePaths = setOf(referencedCapture.absolutePath),
            referencedRecognitionPaths = setOf(
                referencedUnknown.absolutePath,
                referencedPerson.absolutePath
            )
        )

        assertEquals(
            setOf(orphanCapture.absolutePath, orphanRecognition.absolutePath),
            orphans.map { it.absolutePath }.toSet()
        )
    }

    @Test
    fun findOrphanedCaptureFiles_referencedFilesAreNeverFlagged() {
        val referenced = file("face_captures/person-1/FRONT_x.jpg", "aaaa")

        val orphans = StorageUsageScanner.findOrphanedCaptureFiles(
            capturesRoot = File(root, "face_captures"),
            recognitionRoot = File(root, "recognition_captures"),
            referencedCapturePaths = setOf(referenced.absolutePath),
            referencedRecognitionPaths = emptySet()
        )

        assertTrue(orphans.isEmpty())
    }

    @Test
    fun findOrphanedCaptureFiles_missingDirectories_yieldNoOrphans() {
        val orphans = StorageUsageScanner.findOrphanedCaptureFiles(
            capturesRoot = File(root, "does-not-exist"),
            recognitionRoot = File(root, "also-missing"),
            referencedCapturePaths = emptySet(),
            referencedRecognitionPaths = emptySet()
        )

        assertTrue(orphans.isEmpty())
    }

    @Test
    fun findOrphanedCaptureFiles_emptyDirectories_yieldNoOrphans() {
        File(root, "face_captures").mkdirs()
        File(root, "recognition_captures").mkdirs()

        val orphans = StorageUsageScanner.findOrphanedCaptureFiles(
            capturesRoot = File(root, "face_captures"),
            recognitionRoot = File(root, "recognition_captures"),
            referencedCapturePaths = emptySet(),
            referencedRecognitionPaths = emptySet()
        )

        assertTrue(orphans.isEmpty())
    }
}
