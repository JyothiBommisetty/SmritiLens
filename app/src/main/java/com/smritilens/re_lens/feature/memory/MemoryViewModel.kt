package com.smritilens.re_lens.feature.memory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smritilens.re_lens.core.memory.question.QuestionLogOutcome
import com.smritilens.re_lens.core.memory.question.QuestionLogger
import com.smritilens.re_lens.core.memory.search.MemorySearchEngine
import com.smritilens.re_lens.core.memory.search.MemorySearchException
import com.smritilens.re_lens.core.memory.search.MemorySearchQuery
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDateTime
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Drives the memory search screen. Depends on the
 * [MemorySearchEngine] interface (never the repository, the DAO, the Room
 * database, or the engine implementation, and never bypasses the engine) and
 * records each successful query best-effort through [QuestionLogger]; a logging
 * failure never replaces or destroys the search result state. Search runs on an
 * explicit user action (no keystroke-driven or debounced search) with a fixed
 * result cap.
 */
@HiltViewModel
class MemoryViewModel @Inject constructor(
    private val searchEngine: MemorySearchEngine,
    private val questionLogger: QuestionLogger
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _uiState = MutableStateFlow<MemoryUiState>(MemoryUiState.Idle)
    val uiState: StateFlow<MemoryUiState> = _uiState.asStateFlow()

    fun onQueryChange(value: String) {
        _query.value = value
    }

    /** Clears the query and returns to [MemoryUiState.Idle]. */
    fun clearQuery() {
        _query.value = ""
        _uiState.value = MemoryUiState.Idle
    }

    /** Runs a search for the current query. A blank query stays [MemoryUiState.Idle]. */
    fun search() {
        val normalizedQuery = _query.value.trim()
        if (normalizedQuery.isEmpty()) {
            _uiState.value = MemoryUiState.Idle
            return
        }
        _uiState.value = MemoryUiState.Loading
        viewModelScope.launch {
            try {
                val results = searchEngine.search(
                    MemorySearchQuery(
                        textQuery = normalizedQuery,
                        limit = SEARCH_RESULT_LIMIT
                    )
                )
                val repeatContext = logQueryBestEffort(
                    query = normalizedQuery,
                    matchedMemoryId = results.firstOrNull()?.memory?.memoryId
                )
                _uiState.value = if (results.isEmpty()) {
                    MemoryUiState.Empty(query = normalizedQuery)
                } else {
                    MemoryUiState.Success(
                        results = results,
                        query = normalizedQuery,
                        repeatCount = repeatContext?.repeatCount,
                        matchedQuery = repeatContext?.matchedQuery
                    )
                }
            } catch (e: MemorySearchException) {
                _uiState.value = MemoryUiState.Error(message = messageFor(e))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = MemoryUiState.Error(message = UNABLE_TO_SEARCH_MESSAGE)
            }
        }
    }

    /**
     * Records the query through [QuestionLogger] best-effort, returning the
     * repeat context ([RepeatContext]) when it repeated a recently asked
     * question and `null` otherwise. Any non-cancellation failure is swallowed
     * here so a logging problem can never turn a successful search into an
     * error state.
     */
    private suspend fun logQueryBestEffort(
        query: String,
        matchedMemoryId: String?
    ): RepeatContext? =
        try {
            when (val outcome = questionLogger.log(query, LocalDateTime.now(), matchedMemoryId)) {
                is QuestionLogOutcome.RepeatLogged ->
                    RepeatContext(repeatCount = outcome.repeatCount, matchedQuery = outcome.matchedQuery)
                QuestionLogOutcome.LoggedNew,
                QuestionLogOutcome.Skipped,
                QuestionLogOutcome.Failed -> null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }

    /** Repeat context for a successfully matched repeated query. */
    private data class RepeatContext(
        val repeatCount: Int,
        val matchedQuery: String?
    )

    private fun messageFor(exception: MemorySearchException): String = when (exception) {
        is MemorySearchException.InvalidDateRange -> CHECK_DATES_MESSAGE
        is MemorySearchException.InvalidLimit -> UNABLE_TO_SEARCH_MESSAGE
    }

    private companion object {
        const val SEARCH_RESULT_LIMIT = 50

        const val CHECK_DATES_MESSAGE = "Please check your search dates."
        const val UNABLE_TO_SEARCH_MESSAGE = "Unable to search memories right now."
    }
}
