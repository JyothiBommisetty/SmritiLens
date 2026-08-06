package com.smritilens.re_lens.di

import com.smritilens.re_lens.core.ai.contracts.FaceEmbeddingEngine
import com.smritilens.re_lens.core.ai.contracts.SpeechRecognitionEngine
import com.smritilens.re_lens.core.ai.contracts.SummarizationEngine
import com.smritilens.re_lens.core.ai.impl.GemmaSummarizationEngine
import com.smritilens.re_lens.core.ai.impl.TFLiteFaceEmbeddingEngine
import com.smritilens.re_lens.core.ai.impl.VoskSpeechRecognitionEngine
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AiModule {

    @Binds
    @Singleton
    abstract fun bindFaceEmbeddingEngine(
        impl: TFLiteFaceEmbeddingEngine
    ): FaceEmbeddingEngine

    @Binds
    @Singleton
    abstract fun bindSpeechRecognitionEngine(
        impl: VoskSpeechRecognitionEngine
    ): SpeechRecognitionEngine

    @Binds
    @Singleton
    abstract fun bindSummarizationEngine(
        impl: GemmaSummarizationEngine
    ): SummarizationEngine
}