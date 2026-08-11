package com.smritilens.re_lens

import android.app.Application
import com.smritilens.re_lens.feature.conversation.durability.ConversationArtifactDurabilityCoordinator
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class MemoryAssistantApplication : Application() {

    @Inject
    lateinit var conversationDurability: ConversationArtifactDurabilityCoordinator

    override fun onCreate() {
        super.onCreate()
        conversationDurability.start()
    }
}
