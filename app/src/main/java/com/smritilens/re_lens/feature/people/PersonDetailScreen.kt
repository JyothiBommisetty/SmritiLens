package com.smritilens.re_lens.feature.people

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.navigation.compose.hiltViewModel
import com.smritilens.re_lens.core.ui.components.AppScaffold
import com.smritilens.re_lens.core.ui.components.ConfirmationDialog
import com.smritilens.re_lens.core.ui.components.DangerButton
import com.smritilens.re_lens.core.ui.components.EmptyState
import com.smritilens.re_lens.core.ui.components.LoadingIndicator
import com.smritilens.re_lens.core.ui.components.MemoryCard
import com.smritilens.re_lens.core.ui.components.PrimaryButton
import com.smritilens.re_lens.core.ui.components.SecondaryButton
import com.smritilens.re_lens.core.ui.components.SectionHeader
import com.smritilens.re_lens.core.ui.theme.CornerRadius
import com.smritilens.re_lens.core.ui.theme.Dimensions
import com.smritilens.re_lens.core.ui.theme.Elevations
import com.smritilens.re_lens.core.ui.theme.Spacing
import com.smritilens.re_lens.core.ui.theme.cardBody
import com.smritilens.re_lens.feature.home.HomeMemoryMapper
import java.time.LocalDate

@Composable
fun PersonDetailScreen(
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onDelete: () -> Unit,
    onCaptureFaces: (String, String) -> Unit,
    onStartConversation: (String) -> Unit,
    onOpenMemory: (String) -> Unit
) {
    val viewModel: PersonDetailViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsState()
    val deleteErrorMessage by viewModel.deleteErrorMessage.collectAsState()
    var showDeleteDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.isDeleted.collect { onDelete() }
    }

    val person = uiState.person

    AppScaffold(title = person?.name ?: "Person", onBack = onBack) {
        if (person == null) {
            LoadingIndicator(label = "Loading")
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.MD),
                verticalArrangement = Arrangement.spacedBy(Spacing.LG)
            ) {
                ProfileHeader(person = person)

                SectionHeader(title = "Details")
                DetailCard(person = person)

                SectionHeader(title = "Actions")
                PrimaryButton(
                    text = "Start Conversation",
                    onClick = { onStartConversation(person.id) },
                    modifier = Modifier.fillMaxWidth()
                )
                PrimaryButton(
                    text = "Edit",
                    onClick = { onEdit(person.id) },
                    modifier = Modifier.fillMaxWidth()
                )
                SecondaryButton(
                    text = "Capture Faces",
                    onClick = { onCaptureFaces(person.id, person.name) },
                    modifier = Modifier.fillMaxWidth()
                )
                DangerButton(
                    text = "Delete",
                    onClick = { showDeleteDialog = true },
                    modifier = Modifier.fillMaxWidth()
                )
                deleteErrorMessage?.let { error ->
                    Text(
                        text = error,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                SectionHeader(title = "Memories", subtitle = "Moments shared together")
                if (uiState.memories.isEmpty()) {
                    EmptyState(
                        title = "No memories yet",
                        description = "Memories from conversations will appear here."
                    )
                } else {
                    uiState.memories.forEach { entity ->
                        val memory = HomeMemoryMapper.toMemoryItem(entity, LocalDate.now())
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
        }
    }

    if (showDeleteDialog) {
        ConfirmationDialog(
            title = "Delete ${person?.name ?: "person"}?",
            message = "This person and their registered faces will be removed.",
            confirmText = "Delete",
            onConfirm = {
                showDeleteDialog = false
                viewModel.delete()
            },
            onDismiss = { showDeleteDialog = false }
        )
    }
}

@Composable
private fun ProfileHeader(person: Person) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = Spacing.MD),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = CircleShape,
            color = colors.primaryContainer,
            contentColor = colors.onPrimaryContainer,
            modifier = Modifier.size(Dimensions.ProfileAvatarSize)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Text(
                    text = person.initials(),
                    style = MaterialTheme.typography.headlineMedium
                )
            }
        }
        Spacer(modifier = Modifier.height(Spacing.SM))
        Text(
            text = person.name,
            style = MaterialTheme.typography.headlineSmall,
            color = colors.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(Spacing.XS))
        Text(
            text = person.relationship,
            style = MaterialTheme.typography.cardBody(),
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(Spacing.SM))
        CaregiverStatusBadge(status = person.approvalStatus)
    }
}

@Composable
private fun DetailCard(person: Person) {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(CornerRadius.Large),
        colors = CardDefaults.cardColors(
            containerColor = colors.surfaceContainerHigh,
            contentColor = colors.onSurface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = Elevations.Card)
    ) {
        Column(modifier = Modifier.padding(Dimensions.CardContentPadding)) {
            DetailLabel(text = "Registration date")
            DetailValue(text = person.registeredDate)
            Spacer(modifier = Modifier.height(Spacing.SM))
            DetailLabel(text = "Registered angles")
            DetailValue(text = "${person.registeredFaceAngles}")
            Spacer(modifier = Modifier.height(Spacing.SM))
            DetailLabel(text = "Approval status")
            CaregiverStatusBadge(status = person.approvalStatus)
            Spacer(modifier = Modifier.height(Spacing.SM))
            DetailLabel(text = "Notes")
            DetailValue(text = person.notes ?: "No notes added")
        }
    }
}

@Composable
private fun DetailLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.cardBody(),
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun DetailValue(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.cardBody(),
        color = MaterialTheme.colorScheme.onSurface
    )
}

private fun Person.initials(): String =
    name.split(" ")
        .filter { it.isNotBlank() }
        .mapNotNull { it.firstOrNull() }
        .take(2)
        .joinToString("") { it.uppercaseChar().toString() }
