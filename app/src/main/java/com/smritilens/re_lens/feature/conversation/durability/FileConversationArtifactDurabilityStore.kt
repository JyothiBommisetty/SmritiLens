package com.smritilens.re_lens.feature.conversation.durability

import com.smritilens.re_lens.core.conversation.ConversationArtifact
import com.smritilens.re_lens.core.conversation.ConversationLanguage
import com.smritilens.re_lens.core.conversation.ConversationMetadata
import com.smritilens.re_lens.core.memory.builder.MemoryBuildMetadata
import com.smritilens.re_lens.core.model.SourceType
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * File-backed [ConversationArtifactDurabilityStore].
 *
 * Staged artifacts are JSON files in [directory] (`filesDir/conversation_artifact_staging`
 * in production), one file per artifact named `{conversationId}.json` — the
 * conversationId is a `java.util.UUID` from [ConversationArtifact], so the name
 * is unique, filename-safe and needs no new identity. A write goes to a
 * temporary `.tmp` file and is then renamed into place, so a reader only ever
 * sees fully-written files. Malformed or unreadable files are skipped on
 * [pending] and never crash startup.
 *
 * Serialization uses a private DTO mirror rather than touching the
 * `core/conversation` / `core/memory` domain types: `ignoreUnknownKeys` keeps
 * future field additions readable, and unknown enum names fall back to the
 * documented defaults instead of failing.
 */
class FileConversationArtifactDurabilityStore(
    private val directory: File
) : ConversationArtifactDurabilityStore {

    private val json = Json { ignoreUnknownKeys = true }

    override fun stage(artifact: ConversationArtifact, metadata: MemoryBuildMetadata): Boolean {
        if (!isSafeFilename(artifact.conversationId)) return false
        return try {
            directory.mkdirs()
            val target = File(directory, "${artifact.conversationId}.json")
            if (target.exists()) return false
            val temp = File(directory, "${artifact.conversationId}.json.tmp")
            temp.writeText(
                json.encodeToString(ConversationArtifactStagingEnvelope.from(artifact, metadata))
            )
            if (!temp.renameTo(target)) {
                temp.delete()
                return false
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    override fun pending(): List<StagedConversationArtifact> {
        val files = directory.listFiles { file -> file.isFile && file.name.endsWith(FILE_SUFFIX) }
            ?: return emptyList()
        return files.mapNotNull { file ->
            try {
                val envelope = json.decodeFromString<ConversationArtifactStagingEnvelope>(file.readText())
                StagedConversationArtifact(
                    artifact = envelope.artifact.toArtifact(),
                    metadata = envelope.metadata.toMetadata()
                )
            } catch (e: Exception) {
                null
            }
        }
    }

    override fun complete(conversationId: String) {
        if (!isSafeFilename(conversationId)) return
        try {
            File(directory, "$conversationId$FILE_SUFFIX").delete()
        } catch (e: Exception) {
            // Best effort: a failed delete leaves the staged copy for a later replay.
        }
    }

    private fun isSafeFilename(conversationId: String): Boolean =
        conversationId.isNotBlank() &&
            conversationId.length <= MAX_FILENAME_LENGTH &&
            conversationId != "." &&
            conversationId != ".." &&
            conversationId.none { it == '/' || it == '\\' || it == '\u0000' }

    private companion object {
        const val FILE_SUFFIX = ".json"
        const val MAX_FILENAME_LENGTH = 120
    }
}

/** Durable on-disk envelope: the artifact plus the metadata it must replay with. */
@Serializable
internal data class ConversationArtifactStagingEnvelope(
    val artifact: ConversationArtifactDto,
    val metadata: MemoryBuildMetadataDto
) {
    companion object {
        fun from(
            artifact: ConversationArtifact,
            metadata: MemoryBuildMetadata
        ): ConversationArtifactStagingEnvelope =
            ConversationArtifactStagingEnvelope(
                artifact = ConversationArtifactDto.from(artifact),
                metadata = MemoryBuildMetadataDto.from(metadata)
            )
    }
}

/** DTO mirror of [ConversationArtifact] — never touches the domain type. */
@Serializable
internal data class ConversationArtifactDto(
    val conversationId: String,
    val startTime: Long,
    val endTime: Long,
    val durationMillis: Long,
    val fullTranscript: String,
    val partialTranscriptHistory: List<String> = emptyList(),
    val language: String = ConversationLanguage.ENGLISH.name,
    val metadata: ConversationMetadataDto = ConversationMetadataDto()
) {
    fun toArtifact(): ConversationArtifact = ConversationArtifact(
        conversationId = conversationId,
        startTime = startTime,
        endTime = endTime,
        durationMillis = durationMillis,
        fullTranscript = fullTranscript,
        partialTranscriptHistory = partialTranscriptHistory,
        language = enumValueOrNull<ConversationLanguage>(language) ?: ConversationLanguage.ENGLISH,
        metadata = ConversationMetadata(
            title = metadata.title,
            speaker = metadata.speaker,
            notes = metadata.notes
        )
    )

    companion object {
        fun from(artifact: ConversationArtifact): ConversationArtifactDto =
            ConversationArtifactDto(
                conversationId = artifact.conversationId,
                startTime = artifact.startTime,
                endTime = artifact.endTime,
                durationMillis = artifact.durationMillis,
                fullTranscript = artifact.fullTranscript,
                partialTranscriptHistory = artifact.partialTranscriptHistory,
                language = artifact.language.name,
                metadata = ConversationMetadataDto(
                    title = artifact.metadata.title,
                    speaker = artifact.metadata.speaker,
                    notes = artifact.metadata.notes
                )
            )
    }
}

/** DTO mirror of [ConversationMetadata]. */
@Serializable
internal data class ConversationMetadataDto(
    val title: String? = null,
    val speaker: String? = null,
    val notes: String? = null
)

/**
 * DTO mirror of [MemoryBuildMetadata]. `core/memory` is a protected surface, so
 * the enum [SourceType] is stored as its name rather than serialized directly.
 */
@Serializable
internal data class MemoryBuildMetadataDto(
    val personId: String? = null,
    val location: String? = null,
    val importanceScore: Float? = null,
    val sourceType: String = SourceType.CONVERSATION.name,
    val isPositiveMemory: Boolean? = null
) {
    fun toMetadata(): MemoryBuildMetadata = MemoryBuildMetadata(
        personId = personId,
        location = location,
        importanceScore = importanceScore,
        sourceType = enumValueOrNull<SourceType>(sourceType) ?: SourceType.CONVERSATION,
        isPositiveMemory = isPositiveMemory
    )

    companion object {
        fun from(metadata: MemoryBuildMetadata): MemoryBuildMetadataDto =
            MemoryBuildMetadataDto(
                personId = metadata.personId,
                location = metadata.location,
                importanceScore = metadata.importanceScore,
                sourceType = metadata.sourceType.name,
                isPositiveMemory = metadata.isPositiveMemory
            )
    }
}

private inline fun <reified T : Enum<T>> enumValueOrNull(name: String): T? =
    try {
        enumValueOf<T>(name)
    } catch (e: IllegalArgumentException) {
        null
    }
