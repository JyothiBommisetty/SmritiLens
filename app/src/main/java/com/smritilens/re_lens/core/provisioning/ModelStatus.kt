package com.smritilens.re_lens.core.provisioning

/**
 * Lifecycle of one on-device AI model as far as the app can observe it without
 * running inference.
 *
 * - [MISSING]: no model file/directory exists in any provisioned location.
 * - [INVALID]: something exists where the model should be, but it is unusable
 *   (empty file, empty directory) and would fail to load.
 * - [AVAILABLE]: a non-empty model is present and will be loaded lazily on
 *   first use.
 * - [LOADING]: provisioning (copy/import) is in progress; reserved for future
 *   asynchronous provisioning.
 * - [READY]: the model's native runtime instance has been created and cached.
 */
enum class ModelStatus {
    MISSING,
    INVALID,
    AVAILABLE,
    LOADING,
    READY
}

/** Immutable, UI-safe description of one model's status. */
data class ModelStatusItem(
    val id: String,
    val displayName: String,
    val status: ModelStatus,
    val message: String,
    val location: String
)

/**
 * Pure decision logic for [ModelStatus] so it can be exercised in JVM unit
 * tests without Android or native model libraries.
 */
object ModelStatusEvaluator {

    /**
     * Resolves the status from three independent facts:
     *
     * @param isConfigured `true` when a model file/directory is present where
     *   the loader looks (internal storage or assets).
     * @param isInvalid `true` when the present model is empty and would fail
     *   to load. Only meaningful when [isConfigured] is `true`.
     * @param isLoaded `true` when the model's native runtime has already been
     *   created and cached by the loader.
     */
    fun resolve(
        isConfigured: Boolean,
        isInvalid: Boolean,
        isLoaded: Boolean
    ): ModelStatus = when {
        isLoaded -> ModelStatus.READY
        !isConfigured -> ModelStatus.MISSING
        isInvalid -> ModelStatus.INVALID
        else -> ModelStatus.AVAILABLE
    }
}
