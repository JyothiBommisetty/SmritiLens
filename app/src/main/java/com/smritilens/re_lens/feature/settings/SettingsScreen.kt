package com.smritilens.re_lens.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.smritilens.re_lens.core.provisioning.ModelStatus
import com.smritilens.re_lens.core.provisioning.ModelStatusItem
import com.smritilens.re_lens.core.ui.components.AppScaffold
import com.smritilens.re_lens.core.ui.components.LoadingIndicator
import com.smritilens.re_lens.core.ui.components.SecondaryButton
import com.smritilens.re_lens.core.ui.components.SectionHeader
import com.smritilens.re_lens.core.ui.theme.CornerRadius
import com.smritilens.re_lens.core.ui.theme.Dimensions
import com.smritilens.re_lens.core.ui.theme.Spacing
import com.smritilens.re_lens.core.ui.theme.cardBody
import com.smritilens.re_lens.core.ui.theme.cardTitle

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onNavigateToCaregiverSetup: () -> Unit,
    onNavigateToStorage: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    AppScaffold(title = "Settings", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.MD),
            verticalArrangement = Arrangement.spacedBy(Spacing.MD)
        ) {
            SectionHeader(
                title = "On-device AI models",
                subtitle = "Voice, summaries and face recognition run fully on device."
            )
            when (val state = uiState) {
                SettingsUiState.Loading -> LoadingIndicator(label = "Checking models")
                is SettingsUiState.Ready -> {
                    state.models.forEach { item -> ModelStatusRow(item) }
                    SecondaryButton(
                        text = "Check again",
                        onClick = viewModel::refresh,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            SectionHeader(
                title = "Caregiver",
                subtitle = "Emergency contact shown on the Emergency screen."
            )
            SecondaryButton(
                text = "Caregiver contact",
                onClick = onNavigateToCaregiverSetup,
                modifier = Modifier.fillMaxWidth()
            )
            SectionHeader(
                title = "Caregiver sync",
                subtitle = "Sharing memories and reminders with a paired device."
            )
            SyncStatusRow(uiState)
            SectionHeader(
                title = "Data",
                subtitle = "Storage used on this device and temporary capture files."
            )
            SecondaryButton(
                text = "Storage",
                onClick = onNavigateToStorage,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SyncStatusRow(uiState: SettingsUiState) {
    if (uiState !is SettingsUiState.Ready) return
    val colors = MaterialTheme.colorScheme
    val status = uiState.syncStatus
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(CornerRadius.Large),
        colors = CardDefaults.cardColors(
            containerColor = colors.surfaceVariant,
            contentColor = colors.onSurface
        )
    ) {
        Column(modifier = Modifier.padding(Dimensions.CardContentPadding)) {
            Text(
                text = status.availability.name,
                style = MaterialTheme.typography.cardTitle(),
                color = colors.onSurface
            )
            Spacer(modifier = Modifier.height(Spacing.XS))
            Text(
                text = status.message,
                style = MaterialTheme.typography.cardBody(),
                color = colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ModelStatusRow(item: ModelStatusItem) {
    val colors = MaterialTheme.colorScheme
    val statusColor = when (item.status) {
        ModelStatus.READY,
        ModelStatus.AVAILABLE -> colors.primary

        ModelStatus.LOADING -> colors.onSurfaceVariant

        ModelStatus.MISSING,
        ModelStatus.INVALID -> colors.error
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(CornerRadius.Large),
        colors = CardDefaults.cardColors(
            containerColor = colors.surfaceVariant,
            contentColor = colors.onSurface
        )
    ) {
        Column(modifier = Modifier.padding(Dimensions.CardContentPadding)) {
            Text(
                text = item.displayName,
                style = MaterialTheme.typography.cardTitle(),
                color = colors.onSurface
            )
            Spacer(modifier = Modifier.height(Spacing.XS))
            Text(
                text = item.status.name,
                style = MaterialTheme.typography.labelLarge,
                color = statusColor
            )
            Spacer(modifier = Modifier.height(Spacing.XS))
            Text(
                text = item.message,
                style = MaterialTheme.typography.cardBody(),
                color = colors.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(Spacing.XS))
            Text(
                text = item.location,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        }
    }
}
