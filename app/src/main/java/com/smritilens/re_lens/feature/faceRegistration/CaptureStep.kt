package com.smritilens.re_lens.feature.faceRegistration

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.smritilens.re_lens.core.ui.components.AppScaffold
import com.smritilens.re_lens.core.ui.components.PrimaryButton
import com.smritilens.re_lens.core.ui.components.SecondaryButton
import com.smritilens.re_lens.core.ui.theme.CornerRadius
import com.smritilens.re_lens.core.ui.theme.Dimensions
import com.smritilens.re_lens.core.ui.theme.Spacing
import com.smritilens.re_lens.core.ui.theme.cardBody
import com.smritilens.re_lens.core.ui.theme.sectionHeaderTitle

@Composable
fun CaptureStep(
    personName: String,
    step: FaceCaptureStep,
    stepNumber: Int,
    totalSteps: Int,
    progress: CaptureProgress,
    currentStepCaptured: Boolean,
    onExit: () -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onCapture: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    AppScaffold(title = "Capture Faces", onBack = onExit) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.MD),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.LG)
            ) {
                CaptureProgressIndicator(progress = progress)

                Text(
                    text = "Step $stepNumber of $totalSteps",
                    style = MaterialTheme.typography.sectionHeaderTitle(),
                    color = colors.onSurface,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = step.instruction,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurface,
                    textAlign = TextAlign.Center
                )

                IllustrationPlaceholder(label = step.displayName)

                Text(
                    text = "Required angle: ${step.displayName}",
                    style = MaterialTheme.typography.cardBody(),
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Capturing faces for $personName",
                    style = MaterialTheme.typography.cardBody(),
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                if (currentStepCaptured) {
                    Surface(
                        shape = RoundedCornerShape(CornerRadius.Large),
                        color = colors.secondaryContainer,
                        contentColor = colors.onSecondaryContainer
                    ) {
                        Text(
                            text = "This angle is captured. Tap Next to continue.",
                            style = MaterialTheme.typography.cardBody(),
                            modifier = Modifier.padding(Spacing.MD),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = Spacing.MD, vertical = Spacing.MD)
            ) {
                PrimaryButton(
                    text = "Capture ${step.displayName}",
                    onClick = onCapture,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(Spacing.SM))
                SecondaryButton(
                    text = "Skip",
                    onClick = {},
                    enabled = false,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(Spacing.SM))
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.MD)) {
                    SecondaryButton(
                        text = "Back",
                        onClick = onBack,
                        modifier = Modifier.weight(1f)
                    )
                    PrimaryButton(
                        text = if (stepNumber == totalSteps) "Preview" else "Next",
                        onClick = onNext,
                        enabled = currentStepCaptured,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun IllustrationPlaceholder(label: String) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.size(Dimensions.IllustrationPlaceholderSize),
        shape = RoundedCornerShape(CornerRadius.Large),
        color = colors.surfaceContainerHigh,
        contentColor = colors.onSurfaceVariant,
        border = BorderStroke(width = 1.dp, color = colors.outlineVariant)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.onSurface,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(Spacing.XS))
                Text(
                    text = "Illustration placeholder",
                    style = MaterialTheme.typography.cardBody(),
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
