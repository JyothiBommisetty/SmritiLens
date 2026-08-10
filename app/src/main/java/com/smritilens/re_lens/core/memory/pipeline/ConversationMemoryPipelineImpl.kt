package com.smritilens.re_lens.core.memory.pipeline

import com.smritilens.re_lens.core.conversation.ConversationArtifact
import com.smritilens.re_lens.core.memory.ConversationSummary
import com.smritilens.re_lens.core.memory.KeywordExtractionEngine
import com.smritilens.re_lens.core.memory.KeywordExtractionException
import com.smritilens.re_lens.core.memory.KeywordExtractionResult
import com.smritilens.re_lens.core.memory.SummarizationEngine
import com.smritilens.re_lens.core.memory.SummarizationResult
import com.smritilens.re_lens.core.memory.builder.MemoryBuildMetadata
import com.smritilens.re_lens.core.memory.builder.MemoryBuildResult
import com.smritilens.re_lens.core.memory.builder.MemoryBuilder
import com.smritilens.re_lens.core.memory.builder.MemoryDraft
import com.smritilens.re_lens.data.local.entity.MemoryEntity
import com.smritilens.re_lens.data.mapper.MemoryMapper
import com.smritilens.re_lens.domain.repository.MemoryRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException

/**
 * Default [ConversationMemoryPipeline] implementation.
 *
 * Deterministic execution order for one artifact:
 * `SummarizationEngine → KeywordExtractionEngine → MemoryBuilder →
 * MemoryMapper → MemoryRepository.insert`. Every stage failure is normalized
 * into a typed [ConversationMemoryPipelineException] identifying the stage and
 * preserving the original failure as `cause`; a failed stage means persistence
 * is never attempted and no success result is produced.
 *
 * Cancellation: [CancellationException] is never converted into a pipeline
 * exception — it propagates unchanged from whichever stage was active.
 *
 * Threading: the whole orchestration is a plain `suspend` sequence with no
 * added dispatcher hop. The summarization engine runs inference off the main
 * thread internally (Dispatchers.Default), keyword extraction and building are
 * fast pure functions on the caller's coroutine, and repository inserts
 * delegate to Room's own executors.
 *
 * Persistence returns the `MemoryEntity` built from the draft (the mapped
 * entity is the exact row content already inserted); the repository `insert`
 * rowid is discarded and never exposed as the memory identity.
 */
@Singleton
class ConversationMemoryPipelineImpl @Inject constructor(
    private val summarizationEngine: SummarizationEngine,
    private val keywordExtractionEngine: KeywordExtractionEngine,
    private val memoryBuilder: MemoryBuilder,
    private val memoryRepository: MemoryRepository
) : ConversationMemoryPipeline {

    override suspend fun process(
        artifact: ConversationArtifact,
        metadata: MemoryBuildMetadata
    ): ConversationMemoryPipelineResult {
        val summary = summarize(artifact)
        val keywordResult = extract(summary)
        val draft = build(summary, keywordResult, metadata)
        val entity = persist(draft)
        return ConversationMemoryPipelineResult(
            conversationId = artifact.conversationId,
            startTime = artifact.startTime,
            endTime = artifact.endTime,
            durationMillis = artifact.durationMillis,
            language = artifact.language,
            memory = entity
        )
    }

    private suspend fun summarize(artifact: ConversationArtifact): ConversationSummary =
        when (val result = summarizationEngine.summarize(artifact)) {
            is SummarizationResult.Success -> result.summary
            is SummarizationResult.Failure -> throw ConversationMemoryPipelineException(
                ConversationMemoryPipelineException.Stage.SUMMARIZATION,
                "Conversation summarization failed.",
                result.error
            )
        }

    private fun extract(summary: ConversationSummary): KeywordExtractionResult =
        try {
            keywordExtractionEngine.extract(summary)
        } catch (e: CancellationException) {
            throw e
        } catch (e: KeywordExtractionException) {
            throw ConversationMemoryPipelineException(
                ConversationMemoryPipelineException.Stage.KEYWORD_EXTRACTION,
                "Keyword extraction failed.",
                e
            )
        }

    private fun build(
        summary: ConversationSummary,
        keywordResult: KeywordExtractionResult,
        metadata: MemoryBuildMetadata
    ): MemoryDraft =
        when (val result = memoryBuilder.build(summary, keywordResult, metadata)) {
            is MemoryBuildResult.Success -> result.draft
            is MemoryBuildResult.Failure -> throw ConversationMemoryPipelineException(
                ConversationMemoryPipelineException.Stage.MEMORY_BUILD,
                "Memory building failed.",
                result.error
            )
        }

    private suspend fun persist(draft: MemoryDraft): MemoryEntity {
        val entity = MemoryMapper.toEntity(draft)
        try {
            memoryRepository.insert(entity)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw ConversationMemoryPipelineException(
                ConversationMemoryPipelineException.Stage.PERSISTENCE,
                "Memory persistence failed.",
                e
            )
        }
        return entity
    }
}