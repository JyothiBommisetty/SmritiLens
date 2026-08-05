package com.smritilens.re_lens.core.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.smritilens.re_lens.core.ui.theme.Spacing
import com.smritilens.re_lens.core.ui.theme.cardBody
import com.smritilens.re_lens.core.ui.theme.sectionHeaderTitle

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = modifier) {
        Text(
            text = title,
            style = MaterialTheme.typography.sectionHeaderTitle(),
            color = colors.onSurface
        )
        if (subtitle != null) {
            Spacer(modifier = Modifier.height(Spacing.XS))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.cardBody(),
                color = colors.onSurfaceVariant
            )
        }
    }
}
