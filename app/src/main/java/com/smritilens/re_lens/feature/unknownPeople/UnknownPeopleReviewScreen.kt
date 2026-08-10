package com.smritilens.re_lens.feature.unknownPeople

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.smritilens.re_lens.core.ui.components.PrimaryButton
import com.smritilens.re_lens.core.ui.components.SectionHeader
import com.smritilens.re_lens.core.ui.theme.CornerRadius
import com.smritilens.re_lens.core.ui.theme.Dimensions
import com.smritilens.re_lens.core.ui.theme.Elevations
import com.smritilens.re_lens.core.ui.theme.Spacing
import com.smritilens.re_lens.core.ui.theme.cardBody
import com.smritilens.re_lens.core.ui.theme.cardTitle

/**
 * Caregiver review queue for unrecognized faces. Shows only UNREVIEWED rows
 * (the rest are filtered in [UnknownPeopleReviewMapper.unreviewedQueue]) and
 * lets the caregiver approve (optionally with a label + relationship) or reject
 * each row. Reviewed rows disappear from the list automatically when the Room
 * Flow re-emits.
 *
 * The snapshot file is rendered as a safe placeholder: the project has no
 * image-loading infrastructure wired to this screen, so a missing, orphaned or
 * unreadable file never crashes the UI. The face embedding never reaches this
 * composable.
 */
@Composable
fun UnknownPeopleReviewScreen(onBack: () -> Unit) {
    val viewModel: UnknownPeopleReviewViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsState()

    var selectedId by remember { mutableStateOf<String?>(null) }
    var showApproveDialog by remember { mutableStateOf(false) }
    var showRejectDialog by remember { mutableStateOf(false) }

    val readyPeople = (uiState as? UnknownPeopleReviewUiState.Ready)?.people.orEmpty()
    val selected = readyPeople.firstOrNull { it.id == selectedId }

    AppScaffold(title = "Review Unknown People", onBack = onBack) {
        when (val state = uiState) {
            UnknownPeopleReviewUiState.Loading -> LoadingIndicator(label = "Loading unknown people…")

            UnknownPeopleReviewUiState.Empty -> EmptyState(
                title = "No unknown people to review",
                description = "New unrecognized faces will appear here."
            )

            is UnknownPeopleReviewUiState.Error -> EmptyState(title = state.message)

            is UnknownPeopleReviewUiState.Ready ->
                if (selected == null) {
                    ReviewList(people = state.people, onPersonClick = { selectedId = it })
                } else {
                    ReviewDetail(
                        item = selected,
                        onApprove = { showApproveDialog = true },
                        onReject = { showRejectDialog = true }
                    )
                }
        }
    }

    if (showApproveDialog && selected != null) {
        ApprovePersonDialog(
            item = selected,
            onConfirm = { label, relationship ->
                showApproveDialog = false
                selectedId = null
                viewModel.approve(selected.id, label, relationship)
            },
            onDismiss = { showApproveDialog = false }
        )
    }

    if (showRejectDialog && selected != null) {
        ConfirmationDialog(
            title = "Reject unknown person?",
            message = "Reject this unknown person?",
            confirmText = "Reject",
            onConfirm = {
                showRejectDialog = false
                selectedId = null
                viewModel.reject(selected.id)
            },
            onDismiss = { showRejectDialog = false }
        )
    }
}

@Composable
private fun ReviewList(
    people: List<UnknownPeopleReviewUiState.UnknownPersonItem>,
    onPersonClick: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(Spacing.MD)
    ) {
        item {
            SectionHeader(
                title = "Unreviewed people",
                subtitle = "Faces that could not be matched yet"
            )
        }
        items(items = people, key = { it.id }) { item ->
            UnknownPersonRow(item = item, onClick = { onPersonClick(item.id) })
        }
    }
}

@Composable
private fun UnknownPersonRow(
    item: UnknownPeopleReviewUiState.UnknownPersonItem,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.MD),
        shape = RoundedCornerShape(CornerRadius.Large),
        colors = CardDefaults.cardColors(
            containerColor = colors.surfaceContainerLow,
            contentColor = colors.onSurface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = Elevations.Card)
    ) {
        Row(
            modifier = Modifier.padding(Dimensions.CardContentPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.cardTitle(),
                    color = colors.onSurface
                )
                Spacer(modifier = Modifier.height(Spacing.XS))
                Text(
                    text = item.createdDateText,
                    style = MaterialTheme.typography.cardBody(),
                    color = colors.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(Spacing.XS))
                Text(
                    text = item.confidenceText,
                    style = MaterialTheme.typography.cardBody(),
                    color = colors.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ReviewDetail(
    item: UnknownPeopleReviewUiState.UnknownPersonItem,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.MD, vertical = Spacing.MD),
        verticalArrangement = Arrangement.spacedBy(Spacing.LG)
    ) {
        SectionHeader(
            title = item.displayName,
            subtitle = "Detected ${item.createdDateText} · ${item.confidenceText}"
        )

        SnapshotPlaceholder(available = item.snapshotPath != null)

        SectionHeader(title = "Review")
        ReviewDetailsCard(item = item)

        PrimaryButton(
            text = "Approve",
            onClick = onApprove,
            modifier = Modifier.fillMaxWidth()
        )
        DangerButton(
            text = "Reject",
            onClick = onReject,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * Safe stand-in for the snapshot photo. No bitmap loading is wired in, so the
 * file's presence is the only signal used; a missing, orphaned or unreadable
 * file still renders a stable placeholder.
 */
@Composable
private fun SnapshotPlaceholder(available: Boolean) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(CornerRadius.Large),
        color = colors.surfaceContainerHigh,
        contentColor = colors.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .height(Dimensions.IllustrationPlaceholderSize)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Text(
                text = if (available) "Snapshot" else "Snapshot unavailable",
                style = MaterialTheme.typography.cardBody(),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ReviewDetailsCard(item: UnknownPeopleReviewUiState.UnknownPersonItem) {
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
            DetailLabel(text = "Confidence")
            DetailValue(text = item.confidenceText)
            Spacer(modifier = Modifier.height(Spacing.SM))
            DetailLabel(text = "Detected")
            DetailValue(text = item.createdDateText)
            Spacer(modifier = Modifier.height(Spacing.SM))
            DetailLabel(text = "Label")
            DetailValue(text = item.caregiverLabel ?: "Not set")
            Spacer(modifier = Modifier.height(Spacing.SM))
            DetailLabel(text = "Relationship")
            DetailValue(text = item.caregiverRelationship ?: "Not set")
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

@Composable
private fun ApprovePersonDialog(
    item: UnknownPeopleReviewUiState.UnknownPersonItem,
    onConfirm: (label: String?, relationship: String?) -> Unit,
    onDismiss: () -> Unit
) {
    var label by remember { mutableStateOf("") }
    var relationship by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(CornerRadius.Large),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = "Approve unknown person",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.MD)) {
                Text(
                    text = "Add an optional name and relationship for ${item.displayName}.",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(text = "Label / name (optional)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = relationship,
                    onValueChange = { relationship = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(text = "Relationship (optional)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(label, relationship) }) {
                Text(text = "Approve", style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Cancel", style = MaterialTheme.typography.labelLarge)
            }
        }
    )
}
