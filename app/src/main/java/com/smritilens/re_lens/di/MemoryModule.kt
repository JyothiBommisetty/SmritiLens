package com.smritilens.re_lens.di

import com.smritilens.re_lens.core.memory.GemmaSummarizationEngine
import com.smritilens.re_lens.core.memory.KeywordExtractionEngine
import com.smritilens.re_lens.core.memory.RuleBasedKeywordExtractionEngine
import com.smritilens.re_lens.core.memory.SummarizationEngine
import com.smritilens.re_lens.core.memory.SummaryModelLoader
import com.smritilens.re_lens.core.memory.SummaryModelSource
import com.smritilens.re_lens.core.memory.builder.MemoryBuilder
import com.smritilens.re_lens.core.memory.builder.MemoryBuilderImpl
import com.smritilens.re_lens.core.memory.builder.MemoryIdGenerator
import com.smritilens.re_lens.core.memory.builder.UuidMemoryIdGenerator
import com.smritilens.re_lens.core.memory.pipeline.ConversationMemoryPipeline
import com.smritilens.re_lens.core.memory.pipeline.ConversationMemoryPipelineImpl
import com.smritilens.re_lens.core.memory.question.RepeatedQuestionDetector
import com.smritilens.re_lens.core.memory.question.RepeatedQuestionDetectorImpl
import com.smritilens.re_lens.core.memory.reminder.DeterministicReminderEngine
import com.smritilens.re_lens.core.memory.reminder.ReminderEngine
import com.smritilens.re_lens.core.memory.search.MemorySearchEngine
import com.smritilens.re_lens.core.memory.search.MemorySearchEngineImpl
import com.smritilens.re_lens.core.reminder.ReminderCreator
import com.smritilens.re_lens.core.reminder.ReminderCreatorImpl
import com.smritilens.re_lens.core.reminder.ReminderIdGenerator
import com.smritilens.re_lens.core.reminder.UuidReminderIdGenerator
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class MemoryModule {

    @Binds
    @Singleton
    abstract fun bindSummarizationEngine(
        impl: GemmaSummarizationEngine
    ): SummarizationEngine

    @Binds
    @Singleton
    abstract fun bindSummaryModelSource(
        impl: SummaryModelLoader
    ): SummaryModelSource

    @Binds
    @Singleton
    abstract fun bindKeywordExtractionEngine(
        impl: RuleBasedKeywordExtractionEngine
    ): KeywordExtractionEngine

    @Binds
    @Singleton
    abstract fun bindMemoryBuilder(
        impl: MemoryBuilderImpl
    ): MemoryBuilder

    @Binds
    @Singleton
    abstract fun bindMemoryIdGenerator(
        impl: UuidMemoryIdGenerator
    ): MemoryIdGenerator

    @Binds
    @Singleton
    abstract fun bindMemorySearchEngine(
        impl: MemorySearchEngineImpl
    ): MemorySearchEngine

    @Binds
    @Singleton
    abstract fun bindReminderEngine(
        impl: DeterministicReminderEngine
    ): ReminderEngine

    @Binds
    @Singleton
    abstract fun bindRepeatedQuestionDetector(
        impl: RepeatedQuestionDetectorImpl
    ): RepeatedQuestionDetector

    @Binds
    @Singleton
    abstract fun bindConversationMemoryPipeline(
        impl: ConversationMemoryPipelineImpl
    ): ConversationMemoryPipeline

    @Binds
    @Singleton
    abstract fun bindReminderCreator(
        impl: ReminderCreatorImpl
    ): ReminderCreator

    @Binds
    @Singleton
    abstract fun bindReminderIdGenerator(
        impl: UuidReminderIdGenerator
    ): ReminderIdGenerator
}
