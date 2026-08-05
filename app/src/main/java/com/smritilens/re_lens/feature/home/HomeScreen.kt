package com.smritilens.re_lens.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.smritilens.re_lens.core.model.ReminderStatus
import com.smritilens.re_lens.core.ui.components.AppScaffold
import com.smritilens.re_lens.core.ui.components.ConfirmationDialog
import com.smritilens.re_lens.core.ui.components.DangerButton
import com.smritilens.re_lens.core.ui.components.EmptyState
import com.smritilens.re_lens.core.ui.components.InfoCard
import com.smritilens.re_lens.core.ui.components.LargeClock
import com.smritilens.re_lens.core.ui.components.LoadingIndicator
import com.smritilens.re_lens.core.ui.components.MemoryCard
import com.smritilens.re_lens.core.ui.components.OrientationCard
import com.smritilens.re_lens.core.ui.components.PrimaryButton
import com.smritilens.re_lens.core.ui.components.QuickActionButton
import com.smritilens.re_lens.core.ui.components.ReminderCard
import com.smritilens.re_lens.core.ui.components.SecondaryButton
import com.smritilens.re_lens.core.ui.components.SectionHeader
import com.smritilens.re_lens.core.ui.theme.Spacing

@Composable
fun HomeScreen(
    onNavigateToOnboarding: () -> Unit,
    onNavigateToPeople: () -> Unit,
    onNavigateToCamera: () -> Unit,
    onNavigateToConversation: () -> Unit,
    onNavigateToMemory: () -> Unit,
    onNavigateToReminders: () -> Unit,
    onNavigateToEmergency: () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    var showConfirmation by remember { mutableStateOf(false) }

    AppScaffold(title = "Home") {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.MD, vertical = Spacing.MD),
            verticalArrangement = Arrangement.spacedBy(Spacing.LG)
        ) {
            SectionHeader(title = "Clock", subtitle = "Always-on time display")
            LargeClock(timeText = "10:24", label = "Good morning")

            SectionHeader(title = "Buttons", subtitle = "Three-level action hierarchy")
            PrimaryButton(text = "Primary button", onClick = {})
            SecondaryButton(text = "Secondary button", onClick = {})
            DangerButton(text = "Danger button", onClick = {})
            QuickActionButton(
                title = "Quick action",
                subtitle = "Large target for frequent tasks",
                onClick = {}
            )

            SectionHeader(title = "Navigate", subtitle = "Every feature in one tap")
            QuickActionButton(title = "Onboarding", onClick = onNavigateToOnboarding)
            QuickActionButton(title = "People", onClick = onNavigateToPeople)
            QuickActionButton(title = "Camera", onClick = onNavigateToCamera)
            QuickActionButton(title = "Conversation", onClick = onNavigateToConversation)
            QuickActionButton(title = "Memory", onClick = onNavigateToMemory)
            QuickActionButton(title = "Reminders", onClick = onNavigateToReminders)
            QuickActionButton(title = "Emergency", onClick = onNavigateToEmergency)
            QuickActionButton(title = "Settings", onClick = onNavigateToSettings)

            SectionHeader(title = "Cards", subtitle = "Content containers")
            InfoCard(
                title = "Info card",
                description = "A neutral container for short, informational messages."
            )
            ReminderCard(
                title = "Morning medication",
                timeText = "8:00 AM",
                status = ReminderStatus.ACTIVE
            )
            MemoryCard(
                title = "Garden walk",
                summary = "A quiet walk through the garden on a sunny morning.",
                dateText = "Today",
                keywords = listOf("garden", "walk")
            )
            OrientationCard(
                title = "Front",
                description = "Position the camera facing the person.",
                isActive = true
            )

            SectionHeader(title = "Feedback", subtitle = "Progress and empty states")
            LoadingIndicator(label = "Processing")
            EmptyState(
                title = "Nothing here yet",
                description = "New content will appear here when it is available."
            )

            SectionHeader(title = "Dialog", subtitle = "Confirm important actions")
            SecondaryButton(text = "Show confirmation", onClick = { showConfirmation = true })
        }
    }

    if (showConfirmation) {
        ConfirmationDialog(
            title = "Delete this memory?",
            message = "This action cannot be undone.",
            confirmText = "Delete",
            dismissText = "Keep",
            onConfirm = { showConfirmation = false },
            onDismiss = { showConfirmation = false }
        )
    }
}
