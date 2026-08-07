package com.smritilens.re_lens.di

import com.smritilens.re_lens.core.ai.contracts.FaceEmbeddingEngine
import com.smritilens.re_lens.core.ai.contracts.FaceRecognitionEngine
import com.smritilens.re_lens.core.ai.contracts.SpeechRecognitionEngine
import com.smritilens.re_lens.core.ai.contracts.SummarizationEngine
import com.smritilens.re_lens.core.ai.impl.FaceRecognitionConfig
import com.smritilens.re_lens.core.ai.impl.FaceRecognitionEngineImpl
import com.smritilens.re_lens.core.ai.impl.GemmaSummarizationEngine
import com.smritilens.re_lens.core.ai.impl.TFLiteFaceEmbeddingEngine
import com.smritilens.re_lens.core.ai.impl.VoskSpeechRecognitionEngine
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Named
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
    abstract fun bindFaceRecognitionEngine(
        impl: FaceRecognitionEngineImpl
    ): FaceRecognitionEngine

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

    companion object {

        /** Supplies the tuned recognition threshold to [FaceRecognitionEngineImpl]. */
        @Provides
        @Named(FaceRecognitionEngineImpl.MATCH_THRESHOLD_QUALIFIER)
        fun provideFaceMatchThreshold(): Float = FaceRecognitionConfig.DEFAULT_MATCH_THRESHOLD
    }
}