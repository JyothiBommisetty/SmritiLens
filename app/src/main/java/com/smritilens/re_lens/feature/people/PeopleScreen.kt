package com.smritilens.re_lens.feature.people

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.smritilens.re_lens.core.ui.components.AppScaffold
import com.smritilens.re_lens.core.ui.components.EmptyState
import com.smritilens.re_lens.core.ui.components.LoadingIndicator
import com.smritilens.re_lens.core.ui.theme.Spacing

@Composable
fun PeopleScreen(
    onBack: () -> Unit,
    onPersonClick: (String) -> Unit,
    onAddPerson: () -> Unit
) {
    val viewModel: PeopleViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsState()

    AppScaffold(
        title = "People",
        onBack = onBack,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddPerson,
                icon = {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Add person"
                    )
                },
                text = { Text(text = "Add Person") }
            )
        }
    ) {
        when (val state = uiState) {
            PeopleUiState.Loading -> LoadingIndicator(label = "Loading")

            is PeopleUiState.Error -> EmptyState(
                title = "Something went wrong",
                description = state.message
            )

            is PeopleUiState.Content -> {
                if (state.people.isEmpty()) {
                    EmptyState(
                        title = "No people yet",
                        description = "Add someone you know so SmritiLens can recognize them."
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = Spacing.MD,
                            top = Spacing.MD,
                            end = Spacing.MD,
                            bottom = Spacing.XXL
                        ),
                        verticalArrangement = Arrangement.spacedBy(Spacing.MD)
                    ) {
                        items(state.people, key = { it.id }) { person ->
                            PersonCard(
                                person = person,
                                onClick = { onPersonClick(person.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}
