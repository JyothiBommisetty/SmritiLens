package com.smritilens.re_lens.feature.faceRegistration

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.smritilens.re_lens.core.ui.theme.CornerRadius
import com.smritilens.re_lens.core.ui.theme.Dimensions
import com.smritilens.re_lens.core.ui.theme.Spacing

@Composable
fun CaptureProgressIndicator(
    progress: CaptureProgress,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.XS)
    ) {
        repeat(progress.totalSteps) { index ->
            val isCompleted = index < progress.completedSteps
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(Dimensions.ProgressIndicatorHeight)
                    .clip(RoundedCornerShape(CornerRadius.Small))
                    .background(if (isCompleted) colors.primary else colors.surfaceVariant)
            )
        }
    }
}
