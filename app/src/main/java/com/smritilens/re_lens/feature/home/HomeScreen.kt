package com.smritilens.re_lens.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.smritilens.re_lens.core.ui.components.AppScaffold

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
    AppScaffold(title = "Home") {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = "Home Screen")
            NavigationButton(text = "Onboarding", onClick = onNavigateToOnboarding)
            NavigationButton(text = "People", onClick = onNavigateToPeople)
            NavigationButton(text = "Camera", onClick = onNavigateToCamera)
            NavigationButton(text = "Conversation", onClick = onNavigateToConversation)
            NavigationButton(text = "Memory", onClick = onNavigateToMemory)
            NavigationButton(text = "Reminders", onClick = onNavigateToReminders)
            NavigationButton(text = "Emergency", onClick = onNavigateToEmergency)
            NavigationButton(text = "Settings", onClick = onNavigateToSettings)
        }
    }
}

@Composable
private fun NavigationButton(
    text: String,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = Modifier.padding(vertical = 4.dp)
    ) {
        Text(text = text)
    }
}
