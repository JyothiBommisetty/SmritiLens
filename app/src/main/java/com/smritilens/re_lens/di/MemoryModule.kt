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
}
