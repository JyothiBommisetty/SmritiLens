package com.smritilens.re_lens.feature.recognition

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.smritilens.re_lens.core.ui.components.AppScaffold
import com.smritilens.re_lens.core.ui.components.LoadingIndicator
import com.smritilens.re_lens.core.ui.components.PrimaryButton
import com.smritilens.re_lens.core.ui.components.SecondaryButton
import com.smritilens.re_lens.core.ui.theme.CornerRadius
import com.smritilens.re_lens.core.ui.theme.Spacing
import com.smritilens.re_lens.core.vision.model.DetectedFace

@Composable
fun RecognitionScreen(
    onBack: () -> Unit,
    onStartConversation: (String) -> Unit
) {
    val viewModel: RecognitionViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsState()
    val detectedFaces by viewModel.detectedFaces.collectAsState()
    val isRecognizing by viewModel.isRecognizing.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(errorMessage) {
        errorMessage?.let {
            snackbarHostState.showSnackbar(it, duration = SnackbarDuration.Short)
            viewModel.clearError()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> viewModel.onPermissionResult(granted) }

    val previewView = remember { PreviewView(context) }

    val shouldBind = uiState == RecognitionUiState.LoadingCamera
    LaunchedEffect(shouldBind, previewView, lifecycleOwner) {
        if (shouldBind) {
            viewModel.bindPreview(lifecycleOwner, previewView)
        }
    }

    AppScaffold(title = "Who Is This?", onBack = onBack) {
        when (val state = uiState) {
            RecognitionUiState.PermissionRequired -> PermissionRequiredContent(
                onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) }
            )
            RecognitionUiState.LoadingCamera -> LoadingIndicator(label = "Starting camera…")
            RecognitionUiState.CameraPreview -> PreviewContent(
                previewView = previewView,
                detectedFaces = detectedFaces,
                isRecognizing = isRecognizing,
                onRecognize = viewModel::recognize
            )
            RecognitionUiState.Recognizing -> PreviewContent(
                previewView = previewView,
                detectedFaces = detectedFaces,
                isRecognizing = true,
                onRecognize = viewModel::recognize
            )
            RecognitionUiState.CameraUnavailable -> CameraUnavailableContent(onBack = onBack)
            is RecognitionUiState.Recognized -> ResultContent(
                status = ResultKind.RECOGNIZED,
                title = state.personName,
                subtitle = state.relationship,
                detail = "Confidence ${state.confidencePercent}% · matched ${state.matchedAngle} angle",
                personId = state.personId,
                onStartConversation = onStartConversation,
                onRetry = viewModel::retry,
                onBack = onBack
            )
            is RecognitionUiState.NotRecognized -> ResultContent(
                status = ResultKind.NOT_RECOGNIZED,
                title = "Unknown person",
                subtitle = state.reason,
                detail = "Best confidence ${state.confidencePercent}%",
                onRetry = viewModel::retry,
                onBack = onBack
            )
            is RecognitionUiState.Failed -> ResultContent(
                status = ResultKind.ERROR,
                title = "Recognition failed",
                subtitle = state.message,
                detail = null,
                onRetry = viewModel::retry,
                onBack = onBack
            )
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun PreviewContent(
    previewView: PreviewView,
    detectedFaces: List<DetectedFace>,
    isRecognizing: Boolean,
    onRecognize: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize()
        )
        FaceOverlay(detectedFaces, modifier = Modifier.fillMaxSize())
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(Spacing.MD),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.MD)
        ) {
            PrimaryButton(
                text = if (isRecognizing) "Recognizing…" else "Recognize",
                onClick = onRecognize,
                enabled = !isRecognizing,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun FaceOverlay(
    detectedFaces: List<DetectedFace>,
    modifier: Modifier = Modifier
) {
    val overlayDescription = if (detectedFaces.isEmpty()) {
        "Face tracking: no face in view"
    } else {
        "Face tracking: ${detectedFaces.size} face(s) in view"
    }
    Canvas(
        modifier = modifier.semantics {
            contentDescription = overlayDescription
            liveRegion = LiveRegionMode.Assertive
        }
    ) {
        val width = size.width
        val height = size.height
        detectedFaces.forEach { face ->
            val box = face.boundingBox
            drawRect(
                color = HighlightColor,
                topLeft = Offset(box.left * width, box.top * height),
                size = Size(box.width * width, box.height * height),
                style = Stroke(width = FaceBoxStrokeWidth.toPx())
            )
        }
    }
}

@Composable
private fun ResultContent(
    status: ResultKind,
    title: String,
    subtitle: String,
    detail: String?,
    personId: String? = null,
    onStartConversation: ((String) -> Unit)? = null,
    onRetry: () -> Unit,
    onBack: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(Spacing.LG),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.MD)
    ) {
        Surface(
            shape = RoundedCornerShape(CornerRadius.Large),
            color = when (status) {
                ResultKind.RECOGNIZED -> colors.secondaryContainer
                ResultKind.NOT_RECOGNIZED -> colors.tertiaryContainer
                ResultKind.ERROR -> colors.errorContainer
            },
            contentColor = colors.onSecondaryContainer,
            modifier = Modifier.size(ConfidenceTileSize)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(text = title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            }
        }
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurface,
            textAlign = TextAlign.Center
        )
        if (detail != null) {
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        Spacer(modifier = Modifier.height(Spacing.SM))
        if (status == ResultKind.RECOGNIZED && personId != null && onStartConversation != null) {
            PrimaryButton(
                text = "Start Conversation",
                onClick = { onStartConversation(personId) },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(Spacing.SM))
        }
        PrimaryButton(
            text = "Try Again",
            onClick = onRetry,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(Spacing.SM))
        SecondaryButton(
            text = "Back",
            onClick = onBack,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun PermissionRequiredContent(onRequestPermission: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(Spacing.LG),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.MD)
    ) {
        Text(
            text = "Camera permission required",
            style = MaterialTheme.typography.titleMedium,
            color = colors.onSurface,
            textAlign = TextAlign.Center
        )
        SecondaryButton(
            text = "Allow Camera Access",
            onClick = onRequestPermission,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun CameraUnavailableContent(onBack: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(Spacing.LG),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.MD)
    ) {
        Text(
            text = "Camera unavailable",
            style = MaterialTheme.typography.titleMedium,
            color = colors.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(Spacing.SM))
        SecondaryButton(
            text = "Back",
            onClick = onBack,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private enum class ResultKind {
    RECOGNIZED,
    NOT_RECOGNIZED,
    ERROR
}

private val HighlightColor = Color(0xFF4CAF50)
private val FaceBoxStrokeWidth = 3.dp
private val ConfidenceTileSize = 160.dp