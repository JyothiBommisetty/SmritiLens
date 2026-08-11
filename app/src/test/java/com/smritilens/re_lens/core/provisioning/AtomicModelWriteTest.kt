package com.smritilens.re_lens.core.provisioning

import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AtomicModelWriteTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun sourceOf(content: String): () -> InputStream = {
        ByteArrayInputStream(content.toByteArray())
    }

    private fun tmpFiles(): Array<File> =
        tmp.root.listFiles() ?: emptyArray()

    private fun fileNames(): List<String> =
        tmpFiles().map { it.name }.sorted()

    // --- copyFile ---------------------------------------------------------

    @Test
    fun copyFile_publishesContentWithoutLeavingTmpFile() {
        val target = File(tmp.root, "model.gguf")

        val result = AtomicModelWrite.copyFile(sourceOf("gemma bytes"), target)

        assertTrue(result)
        assertTrue(target.isFile)
        assertEquals("gemma bytes", target.readText())
        assertEquals(listOf("model.gguf"), fileNames())
    }

    @Test
    fun copyFile_neverOverwritesAnExistingModel() {
        val target = File(tmp.root, "model.gguf")
        target.writeText("known-good")

        val result = AtomicModelWrite.copyFile(sourceOf("replacement"), target)

        assertTrue(result)
        assertEquals("known-good", target.readText())
        assertEquals(listOf("model.gguf"), fileNames())
    }

    @Test
    fun copyFile_createsMissingParentDirectories() {
        val target = File(File(tmp.root, "models"), "model.gguf")

        val result = AtomicModelWrite.copyFile(sourceOf("bytes"), target)

        assertTrue(result)
        assertEquals("bytes", target.readText())
    }

    @Test
    fun copyFile_emptySourceIsNotPublished() {
        val target = File(tmp.root, "model.gguf")

        val result = AtomicModelWrite.copyFile(sourceOf(""), target)

        assertFalse(result)
        assertFalse(target.exists())
        assertEquals(emptyList<String>(), fileNames())
    }

    @Test
    fun copyFile_failedWriteCleansUpTmpAndPublishesNothing() {
        val target = File(tmp.root, "model.gguf")

        val result = AtomicModelWrite.copyFile(
            openSource = sourceOf("bytes"),
            target = target,
            copy = { _, _ -> throw IOException("disk full") }
        )

        assertFalse(result)
        assertFalse(target.exists())
        assertEquals(emptyList<String>(), fileNames())
    }

    @Test
    fun copyFile_failingSourceCleansUpTmp() {
        val target = File(tmp.root, "model.gguf")

        val result = AtomicModelWrite.copyFile(
            openSource = { FailingInputStream() },
            target = target
        )

        assertFalse(result)
        assertFalse(target.exists())
        assertEquals(emptyList<String>(), fileNames())
    }

    // --- copyTree ---------------------------------------------------------

    private class FakeTree(
        private val children: Map<String, List<String>>,
        private val files: Map<String, String>
    ) {
        fun listChildren(relative: String): List<String>? =
            children[relative]

        fun openSource(relative: String): InputStream =
            ByteArrayInputStream(files[relative]?.toByteArray() ?: byteArrayOf())
    }

    private val voskTree = FakeTree(
        children = mapOf(
            "" to listOf("am", "graph.txt"),
            "am" to listOf("final.mdl")
        ),
        files = mapOf(
            "graph.txt" to "graph",
            "am/final.mdl" to "final"
        )
    )

    @Test
    fun copyTree_copiesNestedTreeAndLeavesNoTmpDir() {
        val target = File(tmp.root, "vosk-model")

        val result = AtomicModelWrite.copyTree(
            target = target,
            listChildren = voskTree::listChildren,
            openSource = voskTree::openSource
        )

        assertTrue(result)
        assertEquals("graph", File(target, "graph.txt").readText())
        assertEquals("final", File(target, "am/final.mdl").readText())
        assertEquals(listOf("vosk-model"), fileNames())
    }

    @Test
    fun copyTree_neverOverwritesAnExistingModelDirectory() {
        val target = File(tmp.root, "vosk-model")
        target.mkdirs()
        File(target, "keep.txt").writeText("known-good")

        val result = AtomicModelWrite.copyTree(
            target = target,
            listChildren = voskTree::listChildren,
            openSource = voskTree::openSource
        )

        assertTrue(result)
        assertEquals(listOf("keep.txt"), target.list()!!.sorted())
        assertEquals("known-good", File(target, "keep.txt").readText())
        assertEquals(listOf("vosk-model"), fileNames())
    }

    @Test
    fun copyTree_missingRootIsNotPublished() {
        val target = File(tmp.root, "vosk-model")

        val result = AtomicModelWrite.copyTree(
            target = target,
            listChildren = { null },
            openSource = { throw AssertionError("must not open a source") }
        )

        assertFalse(result)
        assertFalse(target.exists())
        assertEquals(emptyList<String>(), fileNames())
    }

    @Test
    fun copyTree_failedLeafCleansUpTmpAndPublishesNothing() {
        val target = File(tmp.root, "vosk-model")
        val tree = FakeTree(
            children = mapOf("" to listOf("am"), "am" to listOf("final.mdl")),
            files = mapOf("am/final.mdl" to "final")
        )

        val result = AtomicModelWrite.copyTree(
            target = target,
            listChildren = tree::listChildren,
            openSource = { throw IOException("corrupt asset") }
        )

        assertFalse(result)
        assertFalse(target.exists())
        assertEquals(emptyList<String>(), fileNames())
    }

    @Test
    fun copyTree_emptyRootDirectoryIsNotPublished() {
        val target = File(tmp.root, "vosk-model")

        val result = AtomicModelWrite.copyTree(
            target = target,
            listChildren = { emptyList() },
            openSource = { throw AssertionError("must not open a source") }
        )

        assertFalse(result)
        assertFalse(target.exists())
        assertEquals(emptyList<String>(), fileNames())
    }

    private class FailingInputStream : InputStream() {
        override fun read(): Int = throw IOException("asset unreadable")
    }
}
