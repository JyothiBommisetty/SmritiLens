package com.smritilens.re_lens.feature.camera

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

@Composable
fun CameraPreviewScreen(
    onBack: () -> Unit,
    personId: String?,
    captureAngleName: String?,
    onCaptured: () -> Unit
) {
    val viewModel: CameraViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsState()
    val overlayState by viewModel.overlayState.collectAsState()
    val isCapturing by viewModel.isCapturing.collectAsState()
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

    val shouldBind = uiState == CameraUiState.LoadingCamera
    LaunchedEffect(shouldBind, previewView, lifecycleOwner) {
        if (shouldBind) {
            viewModel.bindPreview(lifecycleOwner, previewView)
        }
    }

    AppScaffold(title = "Camera", onBack = onBack) {
        when (val state = uiState) {
            CameraUiState.PermissionRequired -> PermissionRequiredContent(
                onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) }
            )
            CameraUiState.LoadingCamera -> LoadingContent()
            CameraUiState.CameraPreview -> PreviewContent(
                previewView = previewView,
                overlayState = overlayState,
                captureAngleName = captureAngleName,
                isCapturing = isCapturing,
                onCapture = {
                    viewModel.capturePhoto(
                        onCaptured = onCaptured,
                        onError = { }
                    )
                }
            )
            CameraUiState.CameraUnavailable -> CameraUnavailableContent(onBack = onBack)
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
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
        Text(
            text = "SmritiLens needs camera access to capture faces for recognition. " +
                "You can change this anytime in system settings.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(Spacing.SM))
        SecondaryButton(
            text = "Allow Camera Access",
            onClick = onRequestPermission,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun LoadingContent() {
    LoadingIndicator(label = "Starting camera…")
}

@Composable
private fun PreviewContent(
    previewView: PreviewView,
    overlayState: FaceOverlayState,
    captureAngleName: String?,
    isCapturing: Boolean,
    onCapture: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize()
        )
        FaceOverlay(
            state = overlayState,
            modifier = Modifier.fillMaxSize()
        )
        FaceStatusPanel(
            state = overlayState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(Spacing.MD)
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(Spacing.MD),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.MD)
        ) {
            if (captureAngleName != null) {
                val colors = MaterialTheme.colorScheme
                Surface(
                    shape = RoundedCornerShape(CornerRadius.Large),
                    color = colors.surfaceContainerHigh,
                    contentColor = colors.onSurface
                ) {
                    Text(
                        text = "Required angle: $captureAngleName",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(Spacing.MD),
                        textAlign = TextAlign.Center
                    )
                }
            }
            PrimaryButton(
                text = if (isCapturing) "Saving…" else
                    if (captureAngleName != null) "Capture $captureAngleName" else "Capture",
                onClick = onCapture,
                enabled = !isCapturing,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun FaceOverlay(
    state: FaceOverlayState,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        state.detectedFaces.forEach { face ->
            val box = face.boundingBox
            drawRect(
                color = FaceBoxGreen,
                topLeft = Offset(box.left * width, box.top * height),
                size = Size(box.width * width, box.height * height),
                style = Stroke(width = FaceBoxStrokeWidth.toPx())
            )
        }
    }
}

@Composable
private fun FaceStatusPanel(
    state: FaceOverlayState,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val face = state.detectedFaces.firstOrNull()
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(CornerRadius.Large),
        color = colors.surfaceContainerHigh.copy(alpha = SurfaceAlpha),
        contentColor = colors.onSurface
    ) {
        Column(
            modifier = Modifier.padding(Spacing.MD),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (face != null) "Face Detected" else "No Face Detected",
                style = MaterialTheme.typography.titleSmall,
                color = if (face != null) FaceBoxGreen else colors.onSurfaceVariant
            )
            if (face != null) {
                val pose = face.headPose
                Text(
                    text = "Head Yaw: ${pose.yawDegrees}°  " +
                        "Head Pitch: ${pose.pitchDegrees}°  " +
                        "Head Roll: ${pose.rollDegrees}°",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
        }
    }
}

private val FaceBoxGreen = Color(0xFF4CAF50)
private val FaceBoxStrokeWidth = 3.dp
private const val SurfaceAlpha = 0.9f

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
        Text(
            text = "No camera was detected on this device, or the camera could not " +
                "be started. Face registration is not possible right now.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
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
