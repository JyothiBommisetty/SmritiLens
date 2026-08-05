package com.smritilens.re_lens.core.ai.exceptions

sealed class AIError(message: String, cause: Throwable? = null) : Exception(message, cause)
