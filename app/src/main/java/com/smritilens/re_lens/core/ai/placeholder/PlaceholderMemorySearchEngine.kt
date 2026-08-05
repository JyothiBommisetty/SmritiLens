package com.smritilens.re_lens.core.ai.placeholder

import com.smritilens.re_lens.core.ai.contracts.MemorySearchEngine
import com.smritilens.re_lens.core.ai.models.MemorySearchQuery
import com.smritilens.re_lens.core.ai.models.MemorySearchResult
import com.smritilens.re_lens.core.common.OperationResult

class PlaceholderMemorySearchEngine : MemorySearchEngine {
    override suspend fun search(query: MemorySearchQuery): OperationResult<List<MemorySearchResult>> =
        throw UnsupportedOperationException("Not implemented yet.")
}
