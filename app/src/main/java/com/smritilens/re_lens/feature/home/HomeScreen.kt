package com.smritilens.re_lens.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.smritilens.re_lens.core.ui.components.AppScaffold
import com.smritilens.re_lens.core.ui.components.EmergencyButton
import com.smritilens.re_lens.core.ui.components.EmptyState
import com.smritilens.re_lens.core.ui.components.LoadingIndicator
import com.smritilens.re_lens.core.ui.components.MemoryCard
import com.smritilens.re_lens.core.ui.components.OrientationCard
import com.smritilens.re_lens.core.ui.components.PositiveMemoryCard
import com.smritilens.re_lens.core.ui.components.QuickActionButton
import com.smritilens.re_lens.core.ui.components.ReminderCard
import com.smritilens.re_lens.core.ui.components.SectionHeader
import com.smritilens.re_lens.core.ui.theme.Spacing
import com.smritilens.re_lens.core.ui.theme.greetingText

@Composable
fun HomeScreen(
    onNavigateToOnboarding: () -> Unit,
    onNavigateToPeople: () -> Unit,
    onNavigateToRecognition: () -> Unit,
    onNavigateToConversation: () -> Unit,
    onNavigateToMemory: () -> Unit,
    onNavigateToReminders: () -> Unit,
    onNavigateToEmergency: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToUnknownPeopleReview: () -> Unit,
    onOpenMemory: (String) -> Unit
) {
    val viewModel: HomeViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsState()

    when (val state = uiState) {
        HomeUiState.Loading -> AppScaffold(title = "Home") {
            LoadingIndicator(label = "Loading")
        }

        is HomeUiState.Error -> AppScaffold(title = "Home") {
            EmptyState(
                title = "Something went wrong",
                description = state.message
            )
        }

        is HomeUiState.Dashboard -> DashboardScreen(
            state = state,
            onNavigateToOnboarding = onNavigateToOnboarding,
            onNavigateToPeople = onNavigateToPeople,
            onNavigateToRecognition = onNavigateToRecognition,
            onNavigateToConversation = onNavigateToConversation,
            onNavigateToMemory = onNavigateToMemory,
            onNavigateToReminders = onNavigateToReminders,
            onNavigateToEmergency = onNavigateToEmergency,
            onNavigateToSettings = onNavigateToSettings,
            onNavigateToUnknownPeopleReview = onNavigateToUnknownPeopleReview,
            onOpenMemory = onOpenMemory
        )
    }
}

@Composable
private fun DashboardScreen(
    state: HomeUiState.Dashboard,
    onNavigateToOnboarding: () -> Unit,
    onNavigateToPeople: () -> Unit,
    onNavigateToRecognition: () -> Unit,
    onNavigateToConversation: () -> Unit,
    onNavigateToMemory: () -> Unit,
    onNavigateToReminders: () -> Unit,
    onNavigateToEmergency: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToUnknownPeopleReview: () -> Unit,
    onOpenMemory: (String) -> Unit
) {
    AppScaffold(title = "Home") {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.MD),
                verticalArrangement = Arrangement.spacedBy(Spacing.LG)
            ) {
                Greeting(text = state.greeting)

                OrientationCard(
                    dayText = state.currentDay,
                    dateText = state.currentDate,
                    timeText = state.currentTime
                )

                SectionHeader(title = "Quick Start", subtitle = "What would you like to do right now?")
                QuickActionButton(
                    title = "Who Is This?",
                    subtitle = "Recognize the person in front of you",
                    onClick = onNavigateToRecognition
                )
                QuickActionButton(
                    title = "Start Conversation",
                    subtitle = "Chat and remember a moment",
                    onClick = onNavigateToConversation
                )

                SectionHeader(title = "Positive memory", subtitle = "A memory to hold on to")
                val positiveMemoryId = state.positiveMemoryId
                PositiveMemoryCard(
                    text = state.positiveMemory,
                    onClick = if (positiveMemoryId != null) {
                        { onOpenMemory(positiveMemoryId) }
                    } else {
                        null
                    }
                )

                SectionHeader(title = "Next reminder")
                val nextReminder = state.nextReminder
                if (nextReminder == null) {
                    EmptyState(
                        title = "No upcoming reminders",
                        description = "New reminders will appear here."
                    )
                } else {
                    ReminderCard(
                        title = nextReminder.title,
                        timeText = nextReminder.timeText,
                        status = nextReminder.status
                    )
                }

                SectionHeader(title = "Quick actions", subtitle = "What would you like to do?")
                QuickActionButton(
                    title = "How It Works",
                    subtitle = "A quick tour of SmritiLens",
                    onClick = onNavigateToOnboarding
                )
                QuickActionButton(
                    title = "Family & Friends",
                    subtitle = "View and manage the people you know",
                    onClick = onNavigateToPeople
                )
                QuickActionButton(
                    title = "Search Memory",
                    subtitle = "Find a past moment",
                    onClick = onNavigateToMemory
                )
                QuickActionButton(
                    title = "Reminders",
                    subtitle = "See your upcoming reminders",
                    onClick = onNavigateToReminders
                )
                QuickActionButton(
                    title = "Emergency",
                    subtitle = "Get help right away",
                    onClick = onNavigateToEmergency
                )
                QuickActionButton(
                    title = "Settings",
                    subtitle = "Check on-device AI models",
                    onClick = onNavigateToSettings
                )
                QuickActionButton(
                    title = "Review Unknown People",
                    subtitle = "Approve or reject unrecognized faces",
                    onClick = onNavigateToUnknownPeopleReview
                )

                SectionHeader(title = "Today's memories")
                if (state.todaysMemories.isEmpty()) {
                    EmptyState(
                        title = "No memories yet",
                        description = "Today's moments will appear here."
                    )
                } else {
                    state.todaysMemories.forEach { memory ->
                        MemoryCard(
                            title = memory.title,
                            summary = memory.summary,
                            dateText = memory.dateText,
                            keywords = memory.keywords,
                            onClick = { onOpenMemory(memory.memoryId) }
                        )
                    }
                }
            }

            EmergencyButton(
                text = "Emergency",
                onClick = onNavigateToEmergency,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.MD, vertical = Spacing.MD)
            )
        }
    }
}

@Composable
private fun Greeting(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.greetingText(),
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(top = Spacing.SM)
    )
}
