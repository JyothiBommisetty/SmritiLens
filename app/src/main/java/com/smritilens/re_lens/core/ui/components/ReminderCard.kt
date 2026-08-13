package com.smritilens.re_lens.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.smritilens.re_lens.core.model.ReminderStatus
import com.smritilens.re_lens.core.ui.theme.CornerRadius
import com.smritilens.re_lens.core.ui.theme.Dimensions
import com.smritilens.re_lens.core.ui.theme.Elevations
import com.smritilens.re_lens.core.ui.theme.Spacing
import com.smritilens.re_lens.core.ui.theme.cardBody
import com.smritilens.re_lens.core.ui.theme.cardTitle
import com.smritilens.re_lens.core.ui.theme.statusLabel

@Composable
fun ReminderCard(
    title: String,
    timeText: String,
    status: ReminderStatus,
    modifier: Modifier = Modifier,
    onComplete: (() -> Unit)? = null,
    isCompleting: Boolean = false,
    onDelete: (() -> Unit)? = null,
    isDeleting: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(CornerRadius.Large),
        colors = CardDefaults.cardColors(
            containerColor = colors.surfaceContainerLow,
            contentColor = colors.onSurface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = Elevations.Card)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(Dimensions.CardContentPadding),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.cardTitle(),
                        color = colors.onSurface
                    )
                    Spacer(modifier = Modifier.height(Spacing.XS))
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.cardBody(),
                        color = colors.onSurfaceVariant
                    )
                }
                StatusBadge(status = status)
            }
            if (onComplete != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = Dimensions.CardContentPadding,
                            end = Dimensions.CardContentPadding,
                            bottom = Dimensions.CardContentPadding
                        ),
                    horizontalArrangement = Arrangement.End
                ) {
                    SecondaryButton(
                        text = if (isCompleting) "Marking done…" else "Mark done",
                        onClick = onComplete,
                        enabled = !isCompleting
                    )
                }
            }
            if (onDelete != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = Dimensions.CardContentPadding,
                            end = Dimensions.CardContentPadding,
                            bottom = Dimensions.CardContentPadding
                        ),
                    horizontalArrangement = Arrangement.End
                ) {
                    SecondaryButton(
                        text = if (isDeleting) "Deleting…" else "Delete",
                        onClick = onDelete,
                        enabled = !isDeleting
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusBadge(status: ReminderStatus) {
    val visuals = status.visuals()
    Surface(
        shape = RoundedCornerShape(CornerRadius.Small),
        color = visuals.containerColor,
        contentColor = visuals.contentColor
    ) {
        Text(
            text = visuals.label,
            style = MaterialTheme.typography.statusLabel(),
            modifier = Modifier.padding(horizontal = Spacing.SM, vertical = Spacing.XS)
        )
    }
}

private data class StatusVisuals(
    val label: String,
    val containerColor: Color,
    val contentColor: Color
)

@Composable
private fun ReminderStatus.visuals(): StatusVisuals {
    val scheme = MaterialTheme.colorScheme
    return when (this) {
        ReminderStatus.ACTIVE -> StatusVisuals(
            label = "Active",
            containerColor = scheme.primaryContainer,
            contentColor = scheme.onPrimaryContainer
        )
        ReminderStatus.COMPLETED -> StatusVisuals(
            label = "Completed",
            containerColor = scheme.secondaryContainer,
            contentColor = scheme.onSecondaryContainer
        )
        ReminderStatus.DISMISSED -> StatusVisuals(
            label = "Dismissed",
            containerColor = scheme.surfaceContainerHighest,
            contentColor = scheme.onSurfaceVariant
        )
        ReminderStatus.CANCELLED -> StatusVisuals(
            label = "Cancelled",
            containerColor = scheme.errorContainer,
            contentColor = scheme.onErrorContainer
        )
    }
}
