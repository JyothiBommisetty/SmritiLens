package com.smritilens.re_lens.feature.people

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.smritilens.re_lens.core.ui.components.SectionHeader
import com.smritilens.re_lens.core.ui.components.SecondaryButton
import com.smritilens.re_lens.core.ui.theme.Spacing
import com.smritilens.re_lens.core.ui.theme.cardBody

@Composable
fun PersonForm(
    name: String,
    relationship: String,
    notes: String,
    nameError: Boolean,
    relationshipError: Boolean,
    onNameChange: (String) -> Unit,
    onRelationshipChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.MD),
        verticalArrangement = Arrangement.spacedBy(Spacing.LG)
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            label = { Text(text = "Name") },
            isError = nameError,
            supportingText = {
                if (nameError) Text(text = "Name is required.")
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = relationship,
            onValueChange = onRelationshipChange,
            label = { Text(text = "Relationship") },
            isError = relationshipError,
            supportingText = {
                if (relationshipError) Text(text = "Relationship is required.")
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = notes,
            onValueChange = onNotesChange,
            label = { Text(text = "Notes") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth()
        )

        CaptureFacesSection()
    }
}

@Composable
fun CaptureFacesSection(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = modifier.fillMaxWidth()) {
        SectionHeader(title = "Capture Faces")
        Spacer(modifier = Modifier.height(Spacing.SM))
        SecondaryButton(
            text = "Capture Faces",
            onClick = {},
            enabled = false,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(Spacing.SM))
        Text(
            text = "Available after camera module is implemented.",
            style = MaterialTheme.typography.cardBody(),
            color = colors.onSurfaceVariant,
            fontWeight = FontWeight.Normal
        )
    }
}
