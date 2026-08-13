package com.smritilens.re_lens.feature.caregiverSetup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.navigation.compose.hiltViewModel
import com.smritilens.re_lens.core.ui.components.AppScaffold
import com.smritilens.re_lens.core.ui.components.LoadingIndicator
import com.smritilens.re_lens.core.ui.components.PrimaryButton
import com.smritilens.re_lens.core.ui.components.SecondaryButton
import com.smritilens.re_lens.core.ui.theme.Spacing
import com.smritilens.re_lens.core.ui.theme.cardBody

@Composable
fun CaregiverSetupScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: CaregiverSetupViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    AppScaffold(title = "Caregiver Contact", onBack = onBack) {
        when {
            uiState.isLoading -> LoadingIndicator(label = "Loading caregiver contact")

            uiState.isSaved -> SavedContent(uiState = uiState, onSaved = onSaved)

            else -> CaregiverContactForm(
                uiState = uiState,
                onNameChange = viewModel::onNameChange,
                onPhoneChange = viewModel::onPhoneChange,
                onSubmit = viewModel::onSubmit,
                onBack = onBack
            )
        }
    }
}

@Composable
private fun CaregiverContactForm(
    uiState: CaregiverSetupUiState,
    onNameChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.MD),
        verticalArrangement = Arrangement.spacedBy(Spacing.LG)
    ) {
        Text(
            text = "This contact is shown on the Emergency screen. It is stored only on this device.",
            style = MaterialTheme.typography.cardBody(),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = uiState.name,
            onValueChange = onNameChange,
            label = { Text(text = "Caregiver name") },
            isError = uiState.nameError,
            supportingText = {
                if (uiState.nameError) Text(text = "Name is required.")
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = uiState.phone,
            onValueChange = onPhoneChange,
            label = { Text(text = "Caregiver phone (optional)") },
            isError = uiState.phoneError,
            supportingText = {
                if (uiState.phoneError) Text(text = "Enter a valid phone number.")
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth()
        )
        uiState.errorMessage?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.cardBody(),
                color = MaterialTheme.colorScheme.error
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.MD)
        ) {
            SecondaryButton(
                text = "Cancel",
                onClick = onBack,
                enabled = !uiState.isSaving,
                modifier = Modifier.weight(1f)
            )
            PrimaryButton(
                text = if (uiState.isSaving) "Saving…" else "Save",
                onClick = onSubmit,
                enabled = !uiState.isSaving,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SavedContent(
    uiState: CaregiverSetupUiState,
    onSaved: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.MD),
        verticalArrangement = Arrangement.spacedBy(Spacing.LG)
    ) {
        Text(
            text = "Caregiver contact saved.",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = if (uiState.phone.isBlank()) {
                uiState.name
            } else {
                "${uiState.name}\n${uiState.phone}"
            },
            style = MaterialTheme.typography.cardBody(),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(Spacing.SM))
        PrimaryButton(
            text = "Done",
            onClick = onSaved,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
