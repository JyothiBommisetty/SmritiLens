package com.smritilens.re_lens.core.ui.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.smritilens.re_lens.core.ui.theme.cardBody

@Composable
fun PositiveMemoryCard(
    text: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(CornerRadius.Large)
    val cardColors = CardDefaults.cardColors(
        containerColor = colors.tertiaryContainer,
        contentColor = colors.onTertiaryContainer
    )
    val elevation = CardDefaults.cardElevation(defaultElevation = Elevations.Card)
    val content: @Composable ColumnScope.() -> Unit = {
        Text(
            text = text,
            style = MaterialTheme.typography.cardBody(),
            color = colors.onTertiaryContainer,
            modifier = Modifier.padding(Dimensions.CardContentPadding)
        )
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
