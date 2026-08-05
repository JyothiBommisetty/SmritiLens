package com.smritilens.re_lens.core.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.smritilens.re_lens.core.ui.theme.Spacing
import com.smritilens.re_lens.core.ui.theme.clockDisplay
import com.smritilens.re_lens.core.ui.theme.clockLabel

@Composable
fun LargeClock(
    timeText: String,
    modifier: Modifier = Modifier,
    label: String? = null
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = timeText,
            style = MaterialTheme.typography.clockDisplay(),
            color = colors.primary,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
        if (label != null) {
            Spacer(modifier = Modifier.height(Spacing.SM))
            Text(
                text = label,
                style = MaterialTheme.typography.clockLabel(),
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
