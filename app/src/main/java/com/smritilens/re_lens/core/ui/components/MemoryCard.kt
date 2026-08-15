package com.smritilens.re_lens.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import com.smritilens.re_lens.core.ui.theme.CornerRadius
import com.smritilens.re_lens.core.ui.theme.Dimensions
import com.smritilens.re_lens.core.ui.theme.Elevations
import com.smritilens.re_lens.core.ui.theme.Spacing
import com.smritilens.re_lens.core.ui.theme.cardBody
import com.smritilens.re_lens.core.ui.theme.cardTitle

@Composable
fun MemoryCard(
    title: String,
    summary: String,
    dateText: String,
    keywords: List<String>,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(CornerRadius.Large)
    val cardColors = CardDefaults.cardColors(
        containerColor = colors.surfaceContainerLow,
        contentColor = colors.onSurface
    )
    val elevation = CardDefaults.cardElevation(defaultElevation = Elevations.Card)
    val content: @Composable ColumnScope.() -> Unit = {
        Column(modifier = Modifier.padding(Dimensions.CardContentPadding)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.cardTitle(),
                    color = colors.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.cardBody(),
                    color = colors.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(Spacing.XS))
            Text(
                text = summary,
                style = MaterialTheme.typography.cardBody(),
                color = colors.onSurfaceVariant
            )
            if (keywords.isNotEmpty()) {
                Spacer(modifier = Modifier.height(Spacing.SM))
                KeywordTags(keywords = keywords)
            }
        }
    }
    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            colors = cardColors,
            elevation = elevation,
            content = content
        )
    } else {
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            colors = cardColors,
            elevation = elevation,
            content = content
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KeywordTags(keywords: List<String>) {
    val colors = MaterialTheme.colorScheme
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.XS),
        verticalArrangement = Arrangement.spacedBy(Spacing.XS)
    ) {
        keywords.forEach { keyword ->
            Surface(
                shape = RoundedCornerShape(CornerRadius.Small),
                color = colors.secondaryContainer,
                contentColor = colors.onSecondaryContainer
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
