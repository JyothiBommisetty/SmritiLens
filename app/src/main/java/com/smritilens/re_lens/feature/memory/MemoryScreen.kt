package com.smritilens.re_lens.feature.memory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.hilt.navigation.compose.hiltViewModel
import com.smritilens.re_lens.core.ui.components.AppScaffold
import com.smritilens.re_lens.core.ui.components.EmptyState
import com.smritilens.re_lens.core.ui.components.LoadingIndicator
import com.smritilens.re_lens.core.ui.components.MemoryCard
import com.smritilens.re_lens.core.ui.components.PrimaryButton
import com.smritilens.re_lens.core.ui.theme.CornerRadius
import com.smritilens.re_lens.core.ui.theme.Dimensions
import com.smritilens.re_lens.core.ui.theme.Spacing
import com.smritilens.re_lens.core.ui.theme.cardBody
import java.time.LocalDate

/**
 * Patient-facing memory search screen. The query is entered in a single-line
 * field and submitted through an explicit "Search" action (button or IME
 * search key); each result is mapped with [MemoryResultMapper] and rendered
 * as a [MemoryCard], preserving the engine's ranked order. Tapping a result
 * opens the memory detail screen via [onOpenMemory].
 */
@Composable
fun MemoryScreen(
    onBack: () -> Unit,
    onOpenMemory: (String) -> Unit
) {
    val viewModel: MemoryViewModel = hiltViewModel()
    val query by viewModel.query.collectAsState()
    val uiState by viewModel.uiState.collectAsState()

    AppScaffold(title = "Memory", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = Spacing.MD, vertical = Spacing.MD),
            verticalArrangement = Arrangement.spacedBy(Spacing.MD)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = viewModel::onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(text = SEARCH_FIELD_LABEL) },
                placeholder = { Text(text = SEARCH_FIELD_PLACEHOLDER) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { viewModel.search() })
            )
            PrimaryButton(
                text = "Search",
                onClick = viewModel::search,
                modifier = Modifier.fillMaxWidth(),
                enabled = query.isNotBlank()
            )
            when (val state = uiState) {
                MemoryUiState.Idle -> CenteredStateContent {
                    EmptyState(
                        title = "Search your memories",
                        description = "Try a person, place, or keyword."
                    )
                }

                MemoryUiState.Loading -> CenteredStateContent {
                    LoadingIndicator(label = "Searching…")
                }

                is MemoryUiState.Success -> MemoryResultsList(
                    state = state,
                    today = LocalDate.now(),
                    onOpenMemory = onOpenMemory
                )

                is MemoryUiState.Empty -> CenteredStateContent {
                    EmptyState(
                        title = "No memories found",
                        description = "Try a different search."
                    )
                }

                is MemoryUiState.Error -> CenteredStateContent {
                    EmptyState(title = state.message)
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.CenteredStateContent(content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
        contentAlignment = Alignment.Center,
        content = content
    )
}

@Composable
private fun ColumnScope.MemoryResultsList(
    state: MemoryUiState.Success,
    today: LocalDate,
    onOpenMemory: (String) -> Unit
) {
    if (state.repeatCount != null) {
        RepeatedQuestionBanner(
            repeatCount = state.repeatCount,
            matchedQuery = state.matchedQuery,
            modifier = Modifier.fillMaxWidth()
        )
    }
    LazyColumn(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Spacing.MD)
    ) {
        items(items = state.results, key = { it.memory.memoryId }) { result ->
            val item = MemoryResultMapper.toMemoryItem(result, today)
            MemoryCard(
                title = item.title,
                summary = item.summary,
                dateText = item.dateText,
                keywords = item.keywords,
                onClick = { onOpenMemory(item.memoryId) }
            )
        }
    }
}

/**
 * Gentle informational banner shown above the results when the query repeated
 * a recently asked question. Deliberately non-alarming: standard theme colors,
 * no dialog, no notification, no navigation. When the matched row's stored
 * query text is available it is included as prior wording; otherwise a generic
 * "about this" phrasing is used.
 */
@Composable
private fun RepeatedQuestionBanner(
    repeatCount: Int,
    matchedQuery: String?,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(CornerRadius.Medium),
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer
    ) {
        Text(
            text = repeatedQueryMessage(repeatCount, matchedQuery),
            style = MaterialTheme.typography.cardBody(),
            modifier = Modifier.padding(Dimensions.CardContentPadding)
        )
    }
}

private fun repeatedQueryMessage(repeatCount: Int, matchedQuery: String?): String {
    val times = if (repeatCount == 1) "time" else "times"
    val prior = matchedQuery?.takeIf { it.isNotBlank() }
    return if (prior != null) {
        "You asked \"$prior\" recently ($repeatCount $times) — here's what you found."
    } else {
        "You asked about this recently ($repeatCount $times) — here's what you found."
    }
}

private const val SEARCH_FIELD_LABEL = "Search your memories"
private const val SEARCH_FIELD_PLACEHOLDER = "Try a person, place, or keyword"
