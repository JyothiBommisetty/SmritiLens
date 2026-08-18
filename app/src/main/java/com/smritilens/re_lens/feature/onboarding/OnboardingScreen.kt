package com.smritilens.re_lens.feature.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.smritilens.re_lens.core.ui.components.AppScaffold
import com.smritilens.re_lens.core.ui.components.PrimaryButton
import com.smritilens.re_lens.core.ui.components.SecondaryButton
import com.smritilens.re_lens.core.ui.theme.CornerRadius
import com.smritilens.re_lens.core.ui.theme.Dimensions
import com.smritilens.re_lens.core.ui.theme.Spacing
import com.smritilens.re_lens.core.ui.theme.cardBody

@Composable
fun OnboardingScreen(
    onBack: () -> Unit,
    onGetStarted: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val completionSuccess by viewModel.completionSuccess.collectAsState()
    val content = uiState as? OnboardingUiState.Content ?: return

    LaunchedEffect(completionSuccess) {
        when (completionSuccess) {
            true -> {
                viewModel.clearCompletionResult()
                onGetStarted()
            }
            false -> viewModel.clearCompletionResult()
            null -> Unit
        }
    }

    AppScaffold(title = "Get Started", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.MD),
            verticalArrangement = Arrangement.spacedBy(Spacing.LG)
        ) {
            Text(
                text = content.introTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = content.introBody,
                style = MaterialTheme.typography.cardBody(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            content.items.forEach { item ->
                OnboardingFeatureCard(
                    title = item.title,
                    description = item.description
                )
            }
            Text(
                text = content.privacyNote,
                style = MaterialTheme.typography.cardBody(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(Spacing.SM))
            PrimaryButton(
                text = "Get started",
                onClick = { viewModel.complete() },
                modifier = Modifier.fillMaxWidth()
            )
            SecondaryButton(
                text = "Back",
                onClick = onBack,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun OnboardingFeatureCard(
    title: String,
    description: String
) {
    Surface(
        shape = RoundedCornerShape(CornerRadius.Large),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(Dimensions.CardContentPadding)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(Spacing.XS))
            Text(
                text = description,
                style = MaterialTheme.typography.cardBody(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
