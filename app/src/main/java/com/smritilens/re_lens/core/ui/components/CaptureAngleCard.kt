package com.smritilens.re_lens.core.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.smritilens.re_lens.core.ui.theme.CornerRadius
import com.smritilens.re_lens.core.ui.theme.Dimensions
import com.smritilens.re_lens.core.ui.theme.Elevations
import com.smritilens.re_lens.core.ui.theme.Spacing
import com.smritilens.re_lens.core.ui.theme.cardBody
import com.smritilens.re_lens.core.ui.theme.cardTitle

@Composable
fun CaptureAngleCard(
    title: String,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    description: String? = null
) {
    val colors = MaterialTheme.colorScheme
    val containerColor = if (isActive) colors.tertiaryContainer else colors.surfaceContainerHigh
    val contentColor = if (isActive) colors.onTertiaryContainer else colors.onSurface
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(CornerRadius.Large),
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = Elevations.Card)
    ) {
        Column(modifier = Modifier.padding(Dimensions.CardContentPadding)) {
            Text(
                text = title,
                style = MaterialTheme.typography.cardTitle(),
                color = contentColor
            )
            if (description != null) {
                Spacer(modifier = Modifier.height(Spacing.XS))
                Text(
                    text = description,
                    style = MaterialTheme.typography.cardBody(),
                    color = if (isActive) contentColor else colors.onSurfaceVariant
                )
            }
        }
    }
}
