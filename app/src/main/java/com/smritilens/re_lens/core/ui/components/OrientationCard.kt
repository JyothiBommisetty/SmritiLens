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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.smritilens.re_lens.core.ui.theme.CornerRadius
import com.smritilens.re_lens.core.ui.theme.Dimensions
import com.smritilens.re_lens.core.ui.theme.Elevations
import com.smritilens.re_lens.core.ui.theme.Spacing
import com.smritilens.re_lens.core.ui.theme.cardBody
import com.smritilens.re_lens.core.ui.theme.clockDisplay

@Composable
fun OrientationCard(
    dayText: String,
    dateText: String,
    timeText: String,
    modifier: Modifier = Modifier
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimensions.CardContentPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = dayText,
                style = MaterialTheme.typography.headlineMedium,
                color = colors.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(Spacing.XS))
            Text(
                text = dateText,
                style = MaterialTheme.typography.cardBody(),
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(Spacing.SM))
            Text(
                text = timeText,
                style = MaterialTheme.typography.clockDisplay(),
                color = colors.primary,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}
