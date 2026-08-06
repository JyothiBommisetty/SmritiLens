package com.smritilens.re_lens.core.ai.impl

/**
 * Wraps a genuine model-loading failure (e.g. a corrupt or invalid model
 * asset/directory). Distinct from "model absent" — callers must distinguish
 * a real load error from `ModelNotAvailable` when deciding what to report.
 */
internal class ModelLoadError(cause: Throwable) :
    Exception("Failed to load the model: ${cause.message}", cause)