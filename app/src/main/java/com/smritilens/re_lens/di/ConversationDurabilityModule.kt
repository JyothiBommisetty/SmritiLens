package com.smritilens.re_lens.di

import android.content.Context
import com.smritilens.re_lens.core.memory.pipeline.ConversationMemoryPipeline
import com.smritilens.re_lens.core.memory.reminder.ReminderEngine
import com.smritilens.re_lens.domain.repository.ReminderRepository
import com.smritilens.re_lens.feature.conversation.durability.ConversationArtifactDurabilityCoordinator
import com.smritilens.re_lens.feature.conversation.durability.ConversationArtifactDurabilityStore
import com.smritilens.re_lens.feature.conversation.durability.ConversationArtifactProcessor
import com.smritilens.re_lens.feature.conversation.durability.FileConversationArtifactDurabilityStore
import com.smritilens.re_lens.feature.conversation.session.ConversationMemoryProcessor
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton

/**
 * Hilt wiring for Task 5.8 conversation-artifact durability: the file-backed
 * staging store (in `filesDir/conversation_artifact_staging`) and the
 * application-lived processor. No new dependencies, no schema change.
 */
@Module
@InstallIn(SingletonComponent::class)
object ConversationDurabilityModule {

    @Provides
    @Singleton
    fun provideConversationArtifactDurabilityStore(
        @ApplicationContext context: Context
    ): ConversationArtifactDurabilityStore =
        FileConversationArtifactDurabilityStore(
            File(context.filesDir, STAGING_DIR_NAME)
        )

    @Provides
    @Singleton
    fun provideConversationArtifactDurabilityCoordinator(
        store: ConversationArtifactDurabilityStore,
        pipeline: ConversationMemoryPipeline,
        reminderEngine: ReminderEngine,
        reminderRepository: ReminderRepository
    ): ConversationArtifactDurabilityCoordinator =
        ConversationArtifactProcessor(
            store = store,
            memoryProcessor = ConversationMemoryProcessor(pipeline),
            reminderEngine = reminderEngine,
            reminderRepository = reminderRepository
        )

    private const val STAGING_DIR_NAME = "conversation_artifact_staging"
}
