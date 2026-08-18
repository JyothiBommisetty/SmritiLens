package com.smritilens.re_lens

import android.app.Application
import com.smritilens.re_lens.feature.conversation.durability.ConversationArtifactDurabilityCoordinator
import com.smritilens.re_lens.feature.reminderScheduling.ReminderSchedulingCoordinator
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class MemoryAssistantApplication : Application() {

    @Inject
    lateinit var conversationDurability: ConversationArtifactDurabilityCoordinator

    @Inject
    lateinit var reminderScheduling: ReminderSchedulingCoordinator

    override fun onCreate() {
        super.onCreate()
        System.loadLibrary("sqlcipher")
        conversationDurability.start()
        reminderScheduling.start()
    }
}
