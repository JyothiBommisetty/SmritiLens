package com.smritilens.re_lens.feature.conversation.audio

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.navigation.compose.hiltViewModel
import com.smritilens.re_lens.core.ui.components.AppScaffold
import com.smritilens.re_lens.core.ui.components.PrimaryButton
import com.smritilens.re_lens.core.ui.components.SecondaryButton
import com.smritilens.re_lens.core.ui.theme.Spacing
import java.util.Locale

@Composable
fun AudioCaptureScreen(onBack: () -> Unit) {
    val viewModel: AudioCaptureViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsState()
    val elapsedMillis by viewModel.elapsedMillis.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> viewModel.onPermissionResult(granted) }

    LaunchedEffect(errorMessage) {
        errorMessage?.let {
            snackbarHostState.showSnackbar(it, duration = SnackbarDuration.Short)
            viewModel.clearError()
        }
    }

    AppScaffold(title = "Audio Capture", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.LG),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = stateLabel(uiState),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(Spacing.MD))
            Text(
                text = formatDuration(elapsedMillis),
                style = MaterialTheme.typography.displaySmall,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(Spacing.XL))
            when (uiState) {
                AudioCaptureState.PermissionRequired -> PrimaryButton(
                    text = "Grant Permission",
                    onClick = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                )

                AudioCaptureState.Ready,
                AudioCaptureState.Stopped -> PrimaryButton(
                    text = "Start Recording",
                    onClick = { viewModel.startRecording() }
                )

                AudioCaptureState.Recording -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    SecondaryButton(
                        text = "Pause",
                        onClick = { viewModel.pauseRecording() }
                    )
                    Spacer(modifier = Modifier.height(Spacing.MD))
                    PrimaryButton(
                        text = "Stop",
                        onClick = { viewModel.stopRecording() }
                    )
                }

                AudioCaptureState.Paused -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    PrimaryButton(
                        text = "Resume",
                        onClick = { viewModel.resumeRecording() }
                    )
                    Spacer(modifier = Modifier.height(Spacing.MD))
                    SecondaryButton(
                        text = "Stop",
                        onClick = { viewModel.stopRecording() }
                    )
                }
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

private fun stateLabel(state: AudioCaptureState): String = when (state) {
    AudioCaptureState.PermissionRequired -> "Microphone permission is required."
    AudioCaptureState.Ready -> "Ready to record"
    AudioCaptureState.Recording -> "Recording…"
    AudioCaptureState.Paused -> "Paused"
    AudioCaptureState.Stopped -> "Recording stopped"
}

private fun formatDuration(elapsedMillis: Long): String {
    val totalSeconds = elapsedMillis / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    val hours = minutes / 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes % 60, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
