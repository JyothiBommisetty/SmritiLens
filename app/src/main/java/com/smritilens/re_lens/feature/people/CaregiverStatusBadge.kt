package com.smritilens.re_lens.feature.people

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.smritilens.re_lens.core.model.CaregiverStatus
import com.smritilens.re_lens.core.ui.theme.CornerRadius
import com.smritilens.re_lens.core.ui.theme.Spacing
import com.smritilens.re_lens.core.ui.theme.statusLabel

@Composable
fun CaregiverStatusBadge(
    status: CaregiverStatus,
    modifier: Modifier = Modifier
) {
    val visuals = status.visuals()
    Surface(
        modifier = modifier,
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

private data class CaregiverStatusVisuals(
    val label: String,
    val containerColor: Color,
    val contentColor: Color
)

@Composable
private fun CaregiverStatus.visuals(): CaregiverStatusVisuals {
    val scheme = MaterialTheme.colorScheme
    return when (this) {
        CaregiverStatus.APPROVED -> CaregiverStatusVisuals(
            label = "Approved",
            containerColor = scheme.secondaryContainer,
            contentColor = scheme.onSecondaryContainer
        )
        CaregiverStatus.UNREVIEWED -> CaregiverStatusVisuals(
            label = "Unreviewed",
            containerColor = scheme.surfaceContainerHighest,
            contentColor = scheme.onSurfaceVariant
        )
        CaregiverStatus.REJECTED -> CaregiverStatusVisuals(
            label = "Rejected",
            containerColor = scheme.errorContainer,
            contentColor = scheme.onErrorContainer
        )
    }
}
