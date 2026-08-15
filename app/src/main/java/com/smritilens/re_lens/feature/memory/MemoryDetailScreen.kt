package com.smritilens.re_lens.feature.memory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.smritilens.re_lens.core.ui.components.AppScaffold
import com.smritilens.re_lens.core.ui.components.EmptyState
import com.smritilens.re_lens.core.ui.components.LoadingIndicator
import com.smritilens.re_lens.core.ui.components.SectionHeader
import com.smritilens.re_lens.core.ui.theme.CornerRadius
import com.smritilens.re_lens.core.ui.theme.Dimensions
import com.smritilens.re_lens.core.ui.theme.Elevations
import com.smritilens.re_lens.core.ui.theme.Spacing
import com.smritilens.re_lens.core.ui.theme.cardBody

/**
 * Read-only memory detail screen. Displays the persisted memory's full summary,
 * keywords, date/time, associated person, source, location and importance, plus
 * the positive/pending-review flags when the model exposes them. No editing or
 * deletion. A deleted memory renders a safe "Memory not found" empty state.
 */
@Composable
fun MemoryDetailScreen(onBack: () -> Unit) {
    val viewModel: MemoryDetailViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsState()

    AppScaffold(title = "Memory", onBack = onBack) {
        when (val state = uiState) {
            MemoryDetailUiState.Loading -> LoadingIndicator(label = "Loading")

            is MemoryDetailUiState.Content -> MemoryDetailContent(item = state.item)

            MemoryDetailUiState.NotFound -> EmptyState(
                title = "Memory not found",
                description = "This memory may have been removed."
            )

            is MemoryDetailUiState.Error -> EmptyState(title = state.message)
        }
    }
}

@Composable
private fun MemoryDetailContent(item: MemoryDetailItem) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.MD),
        verticalArrangement = Arrangement.spacedBy(Spacing.LG)
    ) {
        Column(modifier = Modifier.padding(top = Spacing.MD)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.headlineSmall,
                color = colors.onSurface
            )
            Spacer(modifier = Modifier.height(Spacing.XS))
            Text(
                text = "${item.dateText} • ${item.timeText}",
                style = MaterialTheme.typography.cardBody(),
                color = colors.onSurfaceVariant
            )
        }

        SectionHeader(title = "Memory")
        Text(
            text = item.summary,
            style = MaterialTheme.typography.cardBody(),
            color = colors.onSurface
        )

        if (item.keywords.isNotEmpty()) {
            SectionHeader(title = "Keywords")
            KeywordTags(keywords = item.keywords)
        }

        if (item.isPositiveMemory == true || item.isPendingReview) {
            SectionHeader(title = "Status")
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.SM)) {
                if (item.isPositiveMemory == true) {
                    StatusTag(text = "Positive memory")
                }
                if (item.isPendingReview) {
                    StatusTag(text = "Pending review")
                }
            }
        }

        SectionHeader(title = "Details")
        DetailCard(item = item)
    }
}

@Composable
private fun DetailCard(item: MemoryDetailItem) {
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
            DetailLabel(text = "Person")
            DetailValue(text = item.personText)
            Spacer(modifier = Modifier.height(Spacing.SM))
            DetailLabel(text = "Source")
            DetailValue(text = item.sourceText)
            if (item.locationText != null) {
                Spacer(modifier = Modifier.height(Spacing.SM))
                DetailLabel(text = "Location")
                DetailValue(text = item.locationText)
            }
            Spacer(modifier = Modifier.height(Spacing.SM))
            DetailLabel(text = "Importance")
            DetailValue(text = item.importanceText ?: "Not rated")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KeywordTags(keywords: List<String>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.XS),
        verticalArrangement = Arrangement.spacedBy(Spacing.XS)
    ) {
        keywords.forEach { keyword ->
            Surface(
                shape = RoundedCornerShape(CornerRadius.Small),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            ) {
                Text(
                    text = keyword,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = Spacing.SM, vertical = Spacing.XS)
                )
            }
        }
    }
}

@Composable
private fun StatusTag(text: String) {
    Surface(
        shape = RoundedCornerShape(CornerRadius.Small),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = Spacing.SM, vertical = Spacing.XS)
        )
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
