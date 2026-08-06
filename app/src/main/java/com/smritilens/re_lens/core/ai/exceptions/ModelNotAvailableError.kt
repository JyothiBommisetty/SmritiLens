package com.smritilens.re_lens.core.ai.exceptions

/**
 * Raised when the on-device model required for an AI capability is not
 * present in `assets` (or failed to load). Features map this to a
 * user-facing `OperationResult.Error` rather than crashing.
 */
class ModelNotAvailableError(
    message: String,
    cause: Throwable? = null
) : AIError(message, cause)