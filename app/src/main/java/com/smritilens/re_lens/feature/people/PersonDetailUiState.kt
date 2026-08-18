package com.smritilens.re_lens.feature.people

import com.smritilens.re_lens.data.local.entity.MemoryEntity

data class PersonDetailUiState(
    val person: Person? = null,
    val memories: List<MemoryEntity> = emptyList(),
    val deleteErrorMessage: String? = null
)
