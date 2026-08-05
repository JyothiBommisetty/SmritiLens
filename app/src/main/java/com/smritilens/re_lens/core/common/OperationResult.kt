package com.smritilens.re_lens.core.common

sealed interface OperationResult<out T> {
    data class Success<T>(val data: T) : OperationResult<T>

    data class Error(
        val message: String,
        val cause: Throwable? = null
    ) : OperationResult<Nothing>

    data object Loading : OperationResult<Nothing>
}
