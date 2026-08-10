package com.smritilens.re_lens.feature.conversation.session

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.navigation.compose.hiltViewModel
import com.smritilens.re_lens.core.ui.components.AppScaffold
import com.smritilens.re_lens.core.ui.components.PrimaryButton
import com.smritilens.re_lens.core.ui.components.SecondaryButton
import com.smritilens.re_lens.core.ui.theme.Spacing
import java.util.Locale

/**
 * The conversation capture screen: recording state, elapsed duration and the
 * live transcript, with Start / Pause / Resume / Stop controls. No summary, no
 * keywords — the recognizer's transcript is shown as-is.
 */
@Composable
fun ConversationCaptureScreen(onBack: () -> Unit) {
    val viewModel: ConversationCaptureViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsState()
    val elapsedMillis by viewModel.elapsedMillis.collectAsState()
    val liveTranscript by viewModel.liveTranscript.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val memoryMessage by viewModel.memoryMessage.collectAsState()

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

    LaunchedEffect(memoryMessage) {
        memoryMessage?.let {
            snackbarHostState.showSnackbar(it, duration = SnackbarDuration.Short)
            viewModel.clearMemoryMessage()
        }
    }

    AppScaffold(title = "Conversation", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(Spacing.LG),
            horizontalAlignment = Alignment.CenterHorizontally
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
            Spacer(modifier = Modifier.height(Spacing.LG))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(Spacing.MD),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = liveTranscript.ifBlank { transcriptPlaceholder(uiState) },
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Start
                    )
                }
            }
            Spacer(modifier = Modifier.height(Spacing.XL))
            when (uiState) {
                ConversationCaptureState.PermissionRequired -> PrimaryButton(
                    text = "Grant Permission",
                    onClick = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                )

                ConversationCaptureState.Ready,
                ConversationCaptureState.Stopped -> PrimaryButton(
                    text = "Start Conversation",
                    onClick = { viewModel.startSession() }
                )

                ConversationCaptureState.Recording -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    SecondaryButton(
                        text = "Pause",
                        onClick = { viewModel.pauseSession() }
                    )
                    Spacer(modifier = Modifier.height(Spacing.MD))
                    PrimaryButton(
                        text = "Stop",
                        onClick = { viewModel.stopSession() }
                    )
                }

                ConversationCaptureState.Paused -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    PrimaryButton(
                        text = "Resume",
                        onClick = { viewModel.resumeSession() }
                    )
                    Spacer(modifier = Modifier.height(Spacing.MD))
                    SecondaryButton(
                        text = "Stop",
                        onClick = { viewModel.stopSession() }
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

private fun stateLabel(state: ConversationCaptureState): String = when (state) {
    ConversationCaptureState.PermissionRequired -> "Microphone permission is required."
    ConversationCaptureState.Ready -> "Ready to start"
    ConversationCaptureState.Recording -> "Recording…"
    ConversationCaptureState.Paused -> "Paused"
    ConversationCaptureState.Stopped -> "Conversation ended"
}

private fun transcriptPlaceholder(state: ConversationCaptureState): String = when (state) {
    ConversationCaptureState.Recording -> "Listening…"
    ConversationCaptureState.Paused -> "Paused — no audio is being captured."
    else -> "The live transcript will appear here."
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
