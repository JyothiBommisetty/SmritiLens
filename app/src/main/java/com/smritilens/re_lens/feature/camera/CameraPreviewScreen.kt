package com.smritilens.re_lens.feature.camera

import android.Manifest
import androidx.camera.view.PreviewView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import com.smritilens.re_lens.core.ui.components.AppScaffold
import com.smritilens.re_lens.core.ui.components.LoadingIndicator
import com.smritilens.re_lens.core.ui.components.PrimaryButton
import com.smritilens.re_lens.core.ui.components.SecondaryButton
import com.smritilens.re_lens.core.ui.theme.CornerRadius
import com.smritilens.re_lens.core.ui.theme.Spacing

@Composable
fun CameraPreviewScreen(
    onBack: () -> Unit,
    angleName: String?,
    onCaptured: () -> Unit
) {
    val viewModel: CameraViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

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
                angleName = angleName,
                onCapture = onCaptured
            )
            CameraUiState.CameraUnavailable -> CameraUnavailableContent(onBack = onBack)
        }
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
    angleName: String?,
    onCapture: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize()
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(Spacing.MD),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.MD)
        ) {
            if (angleName != null) {
                val colors = MaterialTheme.colorScheme
                Surface(
                    shape = RoundedCornerShape(CornerRadius.Large),
                    color = colors.surfaceContainerHigh,
                    contentColor = colors.onSurface
                ) {
                    Text(
                        text = "Required angle: $angleName",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(Spacing.MD),
                        textAlign = TextAlign.Center
                    )
                }
            }
            PrimaryButton(
                text = if (angleName != null) "Capture $angleName" else "Capture",
                onClick = onCapture,
                modifier = Modifier.fillMaxWidth()
            )
        }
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
