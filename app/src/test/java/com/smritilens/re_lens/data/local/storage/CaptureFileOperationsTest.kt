package com.smritilens.re_lens.data.local.storage

import com.smritilens.re_lens.core.model.CaptureAngle
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Pure-JVM tests for [CaptureFileOperations]. No Android types or test
 * dependencies beyond JUnit: temporary directories come from
 * `java.nio.file.Files`, and name-uniqueness is proven with a small sleep
 * between creations so the millisecond timestamp differs on any timer
 * granularity.
 */
class CaptureFileOperationsTest {

    private lateinit var root: File

    @Before
    fun setUp() {
        root = Files.createTempDirectory("capture_file_operations").toFile()
    }

    private fun operations(): CaptureFileOperations = CaptureFileOperations(root)

    @Test
    fun createCaptureImage_usesExpectedLayout() {
        val file = operations().createCaptureImage("person-1", CaptureAngle.FRONT)

        val expectedDirectory = File(File(root, "face_captures"), "person-1")
        val parent = requireNotNull(file.parentFile)
        assertEquals(expectedDirectory, parent)
        assertTrue(parent.exists())
        assertTrue(file.name.startsWith("FRONT_"))
        assertTrue(file.name.endsWith(".jpg"))
        assertFalse(file.exists())
    }

    @Test
    fun createCaptureImage_createsParentDirectory() {
        val file = operations().createCaptureImage("person-2", CaptureAngle.LEFT)

        val parent = requireNotNull(file.parentFile)
        assertTrue(parent.exists())
        assertTrue(parent.isDirectory)
    }

    @Test
    fun createRecognitionImage_usesExpectedLayout() {
        val file = operations().createRecognitionImage()

        val parent = requireNotNull(file.parentFile)
        assertEquals(File(root, "recognition_captures"), parent)
        assertTrue(parent.exists())
        assertTrue(file.name.startsWith("recognition_"))
        assertTrue(file.name.endsWith(".jpg"))
    }

    @Test
    fun createCaptureImage_namesAreUniqueAcrossTime() {
        val ops = operations()
        val first = ops.createCaptureImage("person-1", CaptureAngle.FRONT)
        Thread.sleep(25)
        val second = ops.createCaptureImage("person-1", CaptureAngle.FRONT)

        assertNotEquals(first.absolutePath, second.absolutePath)
        assertNotEquals(first.name, second.name)
    }

    @Test
    fun createRecognitionImage_namesAreUniqueAcrossTime() {
        val ops = operations()
        val first = ops.createRecognitionImage()
        Thread.sleep(25)
        val second = ops.createRecognitionImage()

        assertNotEquals(first.absolutePath, second.absolutePath)
        assertNotEquals(first.name, second.name)
    }

    @Test
    fun deleteCapturesFor_removesFilesAndDirectory() {
        val ops = operations()
        val front = ops.createCaptureImage("person-1", CaptureAngle.FRONT)
        val left = ops.createCaptureImage("person-1", CaptureAngle.LEFT)
        assertTrue(front.createNewFile())
        assertTrue(left.createNewFile())

        assertTrue(ops.deleteCapturesFor("person-1"))

        assertFalse(front.exists())
        assertFalse(left.exists())
        assertFalse(requireNotNull(front.parentFile).exists())
    }

    @Test
    fun deleteCapturesFor_missingDirectory_returnsTrue() {
        assertTrue(operations().deleteCapturesFor("does-not-exist"))
    }

    @Test
    fun deleteCapturesFor_repeatedCleanup_isSafe() {
        val ops = operations()
        val file = ops.createCaptureImage("person-1", CaptureAngle.FRONT)
        assertTrue(file.createNewFile())

        assertTrue(ops.deleteCapturesFor("person-1"))
        assertTrue(ops.deleteCapturesFor("person-1"))
        assertFalse(file.exists())
    }

    @Test
    fun delete_existingFile_returnsTrue() {
        val ops = operations()
        val file = File(root, "stray.jpg")
        assertTrue(file.createNewFile())

        assertTrue(ops.delete(file))
        assertFalse(file.exists())
    }

    @Test
    fun delete_missingFile_returnsFalse() {
        assertFalse(operations().delete(File(root, "absent.jpg")))
    }

    @Test
    fun deleteCapturesFor_failedChildDelete_returnsFalse() {
        val ops = operations()
        val capture = ops.createCaptureImage("person-1", CaptureAngle.FRONT)
        assertTrue(capture.createNewFile())
        // A non-empty child directory cannot be deleted with File.delete(), so
        // cleanup must report failure instead of pretending to succeed.
        val nested = File(capture.parentFile, "nested")
        assertTrue(nested.mkdir())
        assertTrue(File(nested, "inside.txt").createNewFile())

        assertFalse(ops.deleteCapturesFor("person-1"))
    }
}
