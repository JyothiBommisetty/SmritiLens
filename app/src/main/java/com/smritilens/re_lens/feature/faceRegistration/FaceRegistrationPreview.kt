package com.smritilens.re_lens.feature.faceRegistration

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.smritilens.re_lens.core.ui.components.AppScaffold
import com.smritilens.re_lens.core.ui.components.PrimaryButton
import com.smritilens.re_lens.core.ui.components.SecondaryButton
import com.smritilens.re_lens.core.ui.components.SectionHeader
import com.smritilens.re_lens.core.ui.theme.CornerRadius
import com.smritilens.re_lens.core.ui.theme.Dimensions
import com.smritilens.re_lens.core.ui.theme.Elevations
import com.smritilens.re_lens.core.ui.theme.Spacing
import com.smritilens.re_lens.core.ui.theme.cardBody
import com.smritilens.re_lens.core.ui.theme.cardTitle
import com.smritilens.re_lens.core.ui.theme.statusLabel

@Composable
fun FaceRegistrationPreview(
    personName: String,
    previewItems: List<CapturePreviewItem>,
    progress: CaptureProgress,
    thumbnailBytesLoader: (String) -> ByteArray?,
    onRetake: () -> Unit,
    onFinish: () -> Unit,
    onCancel: () -> Unit
) {
    AppScaffold(title = "Face Preview", onBack = onCancel) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.MD),
                verticalArrangement = Arrangement.spacedBy(Spacing.LG)
            ) {
                CaptureProgressIndicator(progress = progress)

                SectionHeader(
                    title = "All angles captured",
                    subtitle = "Review the captured faces for $personName."
                )

                previewItems.forEach { item ->
                    PreviewThumbnail(
                        step = item.step,
                        imagePath = item.imagePath,
                        thumbnailBytesLoader = thumbnailBytesLoader
                    )
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = Spacing.MD, vertical = Spacing.MD)
            ) {
                SecondaryButton(
                    text = "Retake",
                    onClick = onRetake,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(Spacing.SM))
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.MD)) {
                    SecondaryButton(
                        text = "Cancel",
                        onClick = onCancel,
                        modifier = Modifier.weight(1f)
                    )
                    PrimaryButton(
                        text = "Finish",
                        onClick = onFinish,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewThumbnail(
    step: FaceCaptureStep,
    imagePath: String?,
    thumbnailBytesLoader: (String) -> ByteArray?
) {
    val colors = MaterialTheme.colorScheme
    val bitmap = remember(imagePath, thumbnailBytesLoader) {
        imagePath?.let { thumbnailBytesLoader(it) }
            ?.let { decodeCaptureThumbnail(it, CAPTURE_THUMBNAIL_TARGET_SIZE) }
    }
    DisposableEffect(bitmap) {
        onDispose { bitmap?.recycle() }
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(CornerRadius.Large),
        colors = CardDefaults.cardColors(
            containerColor = colors.surfaceContainerLow,
            contentColor = colors.onSurface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = Elevations.Card)
    ) {
        Row(
            modifier = Modifier.padding(Dimensions.CardContentPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(Dimensions.ThumbnailSize),
                shape = RoundedCornerShape(CornerRadius.Medium),
                color = colors.surfaceContainerHigh,
                contentColor = colors.onSurfaceVariant,
                border = BorderStroke(width = 1.dp, color = colors.outlineVariant)
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Captured ${step.displayName} face",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Text(
                            text = "Image",
                            style = MaterialTheme.typography.cardBody(),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(Spacing.MD))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = step.displayName,
                    style = MaterialTheme.typography.cardTitle(),
                    color = colors.onSurface
                )
                Spacer(modifier = Modifier.height(Spacing.XS))
                Text(
                    text = "Face angle registered",
                    style = MaterialTheme.typography.cardBody(),
                    color = colors.onSurfaceVariant
                )
            }
            CapturedBadge()
        }
    }
}

@Composable
private fun CapturedBadge() {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(CornerRadius.Small),
        color = colors.secondaryContainer,
        contentColor = colors.onSecondaryContainer
    ) {
        Text(
            text = "Captured",
            style = MaterialTheme.typography.statusLabel(),
            modifier = Modifier.padding(horizontal = Spacing.SM, vertical = Spacing.XS)
        )
    }
}
