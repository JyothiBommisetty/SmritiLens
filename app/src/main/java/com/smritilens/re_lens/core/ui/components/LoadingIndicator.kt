package com.smritilens.re_lens.core.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.smritilens.re_lens.core.ui.theme.Dimensions
import com.smritilens.re_lens.core.ui.theme.Spacing
import com.smritilens.re_lens.core.ui.theme.cardBody

@Composable
fun LoadingIndicator(
    modifier: Modifier = Modifier,
    label: String? = null
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(
                modifier = Modifier.size(Dimensions.LoadingIndicatorSize),
                color = colors.primary
            )
            if (label != null) {
                Spacer(modifier = Modifier.height(Spacing.SM))
                Text(
                    text = label,
                    style = MaterialTheme.typography.cardBody(),
                    color = colors.onSurfaceVariant
                )
            }
        }
    }
}
