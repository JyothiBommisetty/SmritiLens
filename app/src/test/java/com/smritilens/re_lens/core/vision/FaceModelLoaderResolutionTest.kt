package com.smritilens.re_lens.core.vision

import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.nio.MappedByteBuffer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Exercises [FaceModelLoader.readModelBufferOrNull] resolution in pure JVM
 * code: the internal model at `filesDir` wins, an absent model copies the
 * asset out atomically, and a known-good internal model is never overwritten.
 * The native [org.tensorflow.lite.Interpreter] itself is out of scope here.
 */
class FaceModelLoaderResolutionTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val modelName = FaceModelLoader.INTERNAL_MODEL_FILE

    private fun internalModel(): File = File(tmp.root, modelName)

    private fun bytesOf(buffer: MappedByteBuffer): ByteArray =
        ByteArray(buffer.remaining()).also(buffer::get)

    private fun bufferContent(buffer: MappedByteBuffer): String =
        String(bytesOf(buffer))

    private fun fileNames(): List<String> =
        tmp.root.listFiles()?.map { it.name }?.sorted() ?: emptyList()

    // --- resolution order -------------------------------------------------

    @Test
    fun mapsExistingInternalModelWithoutTouchingAsset() {
        val content = "known-good-face-model".toByteArray()
        internalModel().writeBytes(content)

        val buffer = FaceModelLoader.readModelBufferOrNull(
            filesDir = tmp.root,
            openAsset = { throw AssertionError("asset must not be opened") }
        )

        assertNotNull(buffer)
        assertArrayEquals(content, bytesOf(buffer!!))
        assertEquals(listOf(modelName), fileNames())
    }

    @Test
    fun copiesAssetOutAtomicallyWhenInternalAbsent() {
        val content = "bundled-face-model".toByteArray()

        val buffer = FaceModelLoader.readModelBufferOrNull(
            filesDir = tmp.root,
            openAsset = { ByteArrayInputStream(content) }
        )

        assertNotNull(buffer)
        assertEquals("bundled-face-model", bufferContent(buffer!!))
        assertArrayEquals(content, internalModel().readBytes())
        assertEquals(listOf(modelName), fileNames())
    }

    @Test
    fun copiesAssetOnceThenReusesInternalModel() {
        val content = "bundled-face-model".toByteArray()
        var assetOpens = 0
        val opener = {
            assetOpens++
            ByteArrayInputStream(content)
        }

        val first = FaceModelLoader.readModelBufferOrNull(tmp.root, opener)
        val second = FaceModelLoader.readModelBufferOrNull(tmp.root, opener)

        assertNotNull(first)
        assertNotNull(second)
        assertEquals(1, assetOpens)
        assertEquals("bundled-face-model", bufferContent(first!!))
        assertEquals("bundled-face-model", bufferContent(second!!))
    }

    // --- absence ----------------------------------------------------------

    @Test
    fun returnsNullWhenNoModelExists() {
        val buffer = FaceModelLoader.readModelBufferOrNull(
            filesDir = tmp.root,
            openAsset = { throw IOException("asset not bundled") }
        )

        assertNull(buffer)
        assertFalse(internalModel().exists())
        assertEquals(emptyList<String>(), fileNames())
    }

    @Test
    fun returnsNullForZeroLengthInternalModelWithoutOverwriting() {
        internalModel().writeBytes(ByteArray(0))

        val buffer = FaceModelLoader.readModelBufferOrNull(
            filesDir = tmp.root,
            openAsset = { throw AssertionError("asset must not be opened") }
        )

        assertNull(buffer)
        assertEquals(0L, internalModel().length())
        assertEquals(listOf(modelName), fileNames())
    }

    // --- non-destruction --------------------------------------------------

    @Test
    fun neverOverwritesExistingInternalModel() {
        val existing = "known-good-face-model".toByteArray()
        internalModel().writeBytes(existing)

        val buffer = FaceModelLoader.readModelBufferOrNull(
            filesDir = tmp.root,
            openAsset = { ByteArrayInputStream("replacement".toByteArray()) }
        )

        assertNotNull(buffer)
        assertArrayEquals(existing, internalModel().readBytes())
        assertEquals("known-good-face-model", bufferContent(buffer!!))
        assertEquals(listOf(modelName), fileNames())
    }

    // --- mapping fidelity -------------------------------------------------

    @Test
    fun mapsFullModelBytesIntoBuffer() {
        val content = ByteArray(4096) { (it % 251).toByte() }
        internalModel().writeBytes(content)

        val buffer = FaceModelLoader.readModelBufferOrNull(
            filesDir = tmp.root,
            openAsset = { throw AssertionError("asset must not be opened") }
        )

        assertNotNull(buffer)
        assertEquals(4096, buffer!!.remaining())
        assertArrayEquals(content, bytesOf(buffer))
    }
}
