package com.smritilens.re_lens.di

import com.smritilens.re_lens.core.speech.SpeechModelLoader
import com.smritilens.re_lens.core.speech.SpeechModelSource
import com.smritilens.re_lens.core.speech.SpeechRecognitionEngine
import com.smritilens.re_lens.core.speech.VoskSpeechRecognitionEngine
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class SpeechModule {

    @Binds
    abstract fun bindSpeechRecognitionEngine(
        impl: VoskSpeechRecognitionEngine
    ): SpeechRecognitionEngine

    @Binds
    abstract fun bindSpeechModelSource(
        impl: SpeechModelLoader
    ): SpeechModelSource
}
