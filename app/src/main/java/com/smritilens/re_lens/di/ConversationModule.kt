package com.smritilens.re_lens.di

import com.smritilens.re_lens.feature.conversation.session.ConversationSession
import com.smritilens.re_lens.feature.conversation.session.ConversationSessionImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class ConversationModule {

    @Binds
    abstract fun bindConversationSession(
        impl: ConversationSessionImpl
    ): ConversationSession
}
