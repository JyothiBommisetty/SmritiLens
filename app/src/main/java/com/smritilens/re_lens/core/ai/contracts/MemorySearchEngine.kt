package com.smritilens.re_lens.core.ai.contracts

import com.smritilens.re_lens.core.ai.models.MemorySearchQuery
import com.smritilens.re_lens.core.ai.models.MemorySearchResult
import com.smritilens.re_lens.core.common.OperationResult

interface MemorySearchEngine {
    suspend fun search(query: MemorySearchQuery): OperationResult<List<MemorySearchResult>>
}
