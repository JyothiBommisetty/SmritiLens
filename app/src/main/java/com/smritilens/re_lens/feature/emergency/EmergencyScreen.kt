package com.smritilens.re_lens.feature.emergency

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.hilt.navigation.compose.hiltViewModel
import com.smritilens.re_lens.core.emergency.EmergencyContactActions
import com.smritilens.re_lens.core.ui.components.AppScaffold
import com.smritilens.re_lens.core.ui.components.EmptyState
import com.smritilens.re_lens.core.ui.components.LoadingIndicator
import com.smritilens.re_lens.core.ui.components.PrimaryButton
import com.smritilens.re_lens.core.ui.components.SectionHeader
import com.smritilens.re_lens.core.ui.theme.CornerRadius
import com.smritilens.re_lens.core.ui.theme.Dimensions
import com.smritilens.re_lens.core.ui.theme.Spacing
import com.smritilens.re_lens.core.ui.theme.cardBody
import com.smritilens.re_lens.core.ui.theme.cardTitle

@Composable
fun EmergencyScreen(
    onBack: () -> Unit,
    viewModel: EmergencyViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val uriHandler = LocalUriHandler.current
    var callError by remember { mutableStateOf<String?>(null) }

    AppScaffold(title = "Emergency", onBack = onBack) {
        when (val state = uiState) {
            EmergencyUiState.Loading -> LoadingIndicator(label = "Loading emergency information")

            is EmergencyUiState.Error -> EmptyState(title = state.message)

            is EmergencyUiState.Ready -> EmergencyContent(
                contact = state.contact,
                callError = callError,
                onCallCaregiver = {
                    val uri = EmergencyContactActions.dialPhoneUri(state.contact?.caregiverPhone)
                    if (uri != null) {
                        try {
                            uriHandler.openUri(uri)
                            callError = null
                        } catch (_: Exception) {
                            callError = DIALER_UNAVAILABLE_MESSAGE
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun EmergencyContent(
    contact: EmergencyContact?,
    callError: String?,
    onCallCaregiver: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.MD, vertical = Spacing.MD),
        verticalArrangement = Arrangement.spacedBy(Spacing.MD)
    ) {
        if (callError != null) {
            Text(
                text = callError,
                style = MaterialTheme.typography.cardBody(),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = Spacing.MD, vertical = Spacing.SM)
            )
        }
        SectionHeader(
            title = "Stay calm. Get help now.",
            subtitle = "If you are in immediate danger or need urgent medical help, contact local emergency services."
        )
        EmergencyGuidanceCard()
        CaregiverContactCard(contact, onCallCaregiver)
        SafetyStepsCard()
    }
}

@Composable
private fun EmergencyGuidanceCard() {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(CornerRadius.Large),
        colors = CardDefaults.cardColors(
            containerColor = colors.errorContainer,
            contentColor = colors.onErrorContainer
        )
    ) {
        Column(modifier = Modifier.padding(Dimensions.CardContentPadding)) {
            Text(
                text = "Emergency services",
                style = MaterialTheme.typography.cardTitle(),
                color = colors.onErrorContainer
            )
            Spacer(modifier = Modifier.height(Spacing.SM))
            Text(
                text = "Call your local emergency number now.",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.onErrorContainer
            )
            Spacer(modifier = Modifier.height(Spacing.SM))
            Text(
                text = "You can open your phone's dialer from this screen. No call is placed until you confirm it. Or ask someone nearby for help.",
                style = MaterialTheme.typography.cardBody(),
                color = colors.onErrorContainer
            )
        }
    }
}

@Composable
private fun CaregiverContactCard(
    contact: EmergencyContact?,
    onCallCaregiver: () -> Unit
) {
    InfoCard(title = "Caregiver contact") {
        if (contact == null) {
            Text(
                text = "No caregiver contact configured.",
                style = MaterialTheme.typography.cardBody(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Text(
                text = contact.caregiverName,
                style = MaterialTheme.typography.cardTitle(),
                color = MaterialTheme.colorScheme.onSurface
            )
            val phone = contact.caregiverPhone
            if (phone != null) {
                Spacer(modifier = Modifier.height(Spacing.XS))
                Text(
                    text = phone,
                    style = MaterialTheme.typography.cardBody(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val dialUri = EmergencyContactActions.dialPhoneUri(phone)
            if (dialUri != null) {
                Spacer(modifier = Modifier.height(Spacing.SM))
                PrimaryButton(
                    text = "Call caregiver",
                    onClick = onCallCaregiver,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun SafetyStepsCard() {
    InfoCard(title = "What to do") {
        Text(
            text = "1. Move to a safe place if you can.\n2. Call emergency services or ask someone nearby to call.\n3. Stay on the line and follow instructions.",
            style = MaterialTheme.typography.cardBody(),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun InfoCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(CornerRadius.Large),
        colors = CardDefaults.cardColors(
            containerColor = colors.surfaceVariant,
            contentColor = colors.onSurface
        )
    ) {
        Column(modifier = Modifier.padding(Dimensions.CardContentPadding)) {
            Text(
                text = title,
                style = MaterialTheme.typography.cardTitle(),
                color = colors.onSurface
            )
            Spacer(modifier = Modifier.height(Spacing.SM))
            content()
        }
    }
}

private const val DIALER_UNAVAILABLE_MESSAGE =
    "Could not open the dialer. Please call your caregiver or local emergency number directly."
