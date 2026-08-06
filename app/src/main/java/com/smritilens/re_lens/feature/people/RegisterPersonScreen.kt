package com.smritilens.re_lens.feature.people

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.smritilens.re_lens.core.ui.components.AppScaffold
import com.smritilens.re_lens.core.ui.components.PrimaryButton
import com.smritilens.re_lens.core.ui.components.SecondaryButton
import com.smritilens.re_lens.core.ui.theme.Spacing

@Composable
fun RegisterPersonScreen(
    onBack: () -> Unit,
    onSave: () -> Unit
) {
    val viewModel: RegisterPersonViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(uiState.isSaved) {
        if (uiState.isSaved) {
            onSave()
        }
    }

    AppScaffold(title = "Register Person", onBack = onBack) {
        Column(modifier = Modifier.fillMaxSize()) {
            PersonForm(
                name = uiState.name,
                relationship = uiState.relationship,
                notes = uiState.notes,
                nameError = uiState.nameError,
                relationshipError = uiState.relationshipError,
                onNameChange = viewModel::onNameChange,
                onRelationshipChange = viewModel::onRelationshipChange,
                onNotesChange = viewModel::onNotesChange,
                modifier = Modifier.weight(1f)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.MD, vertical = Spacing.MD),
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
                    onClick = viewModel::onSubmit,
                    enabled = !uiState.isSaving,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}