package com.smritilens.re_lens.di

import com.smritilens.re_lens.feature.conversation.audio.AudioRecorder
import com.smritilens.re_lens.feature.conversation.audio.AudioRecorderImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class AudioModule {

    @Binds
    abstract fun bindAudioRecorder(impl: AudioRecorderImpl): AudioRecorder
}
