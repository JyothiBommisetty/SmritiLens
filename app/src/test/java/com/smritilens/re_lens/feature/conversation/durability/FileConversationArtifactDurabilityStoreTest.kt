package com.smritilens.re_lens.feature.conversation.durability

import com.smritilens.re_lens.core.conversation.ConversationArtifact
import com.smritilens.re_lens.core.conversation.ConversationLanguage
import com.smritilens.re_lens.core.conversation.ConversationMetadata
import com.smritilens.re_lens.core.memory.builder.MemoryBuildMetadata
import com.smritilens.re_lens.core.model.SourceType
import java.io.File
import java.nio.file.Files
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Pure-JVM tests for [FileConversationArtifactDurabilityStore] against a real
 * temp directory (no mocking framework, no Room, no Android).
 */
class FileConversationArtifactDurabilityStoreTest {

    private lateinit var directory: File

    @Before
    fun setUp() {
        directory = Files.createTempDirectory("artifact_staging").toFile()
    }

    @After
    fun tearDown() {
        directory.deleteRecursively()
    }

    private fun store(): FileConversationArtifactDurabilityStore =
        FileConversationArtifactDurabilityStore(directory)

    @Test
    fun stageThenPending_roundTripsArtifactAndMetadata() {
        val store = store()
        val artifact = ARTIFACT
        val metadata = MemoryBuildMetadata(
            personId = "person-7",
            location = "Kitchen",
            importanceScore = 0.5f,
            sourceType = SourceType.CONVERSATION,
            isPositiveMemory = true
        )

        assertTrue(store.stage(artifact, metadata))

        val staged = store.pending().single()
        assertEquals(artifact, staged.artifact)
        assertEquals(metadata, staged.metadata)
    }

    @Test
    fun pending_returnsEmpty_whenDirectoryAbsent() {
        val absent = File(directory, "nested/does/not/exist")
        val store = FileConversationArtifactDurabilityStore(absent)

        assertTrue(store.pending().isEmpty())
    }

    @Test
    fun malformedFile_isSkippedNotRaised() {
        val store = store()
        store.stage(ARTIFACT, METADATA)
        File(directory, "corrupt.json").writeText("this is not json {")
        File(directory, "empty.json").writeText("")

        val staged = store.pending()

        assertEquals(1, staged.size)
        assertEquals(ARTIFACT.conversationId, staged.single().artifact.conversationId)
    }

    @Test
    fun restartDiscovery_pendingSurvivesNewStoreInstance() {
        FileConversationArtifactDurabilityStore(directory).stage(ARTIFACT, METADATA)

        val reopened = store().pending()

        assertEquals(listOf(ARTIFACT), reopened.map { it.artifact })
    }

    @Test
    fun complete_removesOnlyTargetFile() {
        val store = store()
        val first = artifactWithId("conv-a")
        val second = artifactWithId("conv-b")
        store.stage(first, METADATA)
        store.stage(second, METADATA)

        store.complete("conv-a")

        assertEquals(listOf("conv-b"), store.pending().map { it.artifact.conversationId })
    }

    @Test
    fun complete_unknownId_isNoOp() {
        val store = store()
        store.stage(ARTIFACT, METADATA)

        store.complete("does-not-exist")

        assertEquals(1, store.pending().size)
    }

    @Test
    fun stage_rejectsUnsafeConversationId() {
        val store = store()

        assertFalse(store.stage(artifactWithId("../escape"), METADATA))
        assertFalse(store.stage(artifactWithId("has/slash"), METADATA))
        assertFalse(store.stage(artifactWithId(""), METADATA))
        assertTrue(store.pending().isEmpty())
    }

    @Test
    fun stage_twoDistinctIds_noCollision() {
        val store = store()

        assertTrue(store.stage(artifactWithId("conv-1"), METADATA))
        assertTrue(store.stage(artifactWithId("conv-2"), METADATA))

        val ids = store.pending().map { it.artifact.conversationId }
        assertEquals(2, ids.size)
        assertTrue(ids.containsAll(listOf("conv-1", "conv-2")))
    }

    @Test
    fun stage_existingId_isNotOverwritten() {
        val store = store()
        store.stage(artifactWithId("conv-1", transcript = "original"), METADATA)

        assertFalse(store.stage(artifactWithId("conv-1", transcript = "overwrite"), METADATA))

        assertEquals("original", store.pending().single().artifact.fullTranscript)
    }

    private fun artifactWithId(id: String, transcript: String = "default text"): ConversationArtifact =
        ConversationArtifact(
            conversationId = id,
            startTime = 1_000L,
            endTime = 2_000L,
            durationMillis = 950L,
            fullTranscript = transcript,
            partialTranscriptHistory = emptyList(),
            language = ConversationLanguage.ENGLISH,
            metadata = ConversationMetadata(title = null, speaker = null, notes = null)
        )

    private companion object {
        val ARTIFACT = ConversationArtifact(
            conversationId = "6b1f0c2e-8a2c-4f11-9f00-3e1a1d1b2c33",
            startTime = 1_700_000_000_000L,
            endTime = 1_700_000_030_000L,
            durationMillis = 29_500L,
            fullTranscript = "We had lunch with Mary at the seaside garden.",
            partialTranscriptHistory = listOf(
                "We had lunch",
                "We had lunch with Mary at the seaside garden."
            ),
            language = ConversationLanguage.ENGLISH,
            metadata = ConversationMetadata(title = "Lunch", speaker = "Mary", notes = "Notes")
        )

        val METADATA = MemoryBuildMetadata(
            personId = "person-1",
            location = "Garden",
            importanceScore = 0.5f,
            sourceType = SourceType.CONVERSATION,
            isPositiveMemory = null
        )
    }
}
