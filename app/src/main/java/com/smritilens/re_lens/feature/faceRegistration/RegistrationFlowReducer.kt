package com.smritilens.re_lens.feature.faceRegistration

import com.smritilens.re_lens.core.model.CaptureAngle

/**
 * Pure transition logic for the 5-angle face registration wizard.
 *
 * Contains no Android, coroutine or repository dependencies, so the whole
 * wizard state machine (advance, back, resume to the first uncaptured angle,
 * retake) is unit-testable on the JVM. The ViewModel only feeds in the
 * persisted state and the reducer returns the next immutable state; it never
 * invents progress — completion is derived entirely from [completedAngles].
 */
object RegistrationFlowReducer {

    fun initial(personId: String, personName: String): FaceRegistrationUiState.Capture =
        captureState(
            personId = personId,
            personName = personName,
            step = FaceCaptureStep.ALL.first(),
            stepNumber = 1,
            completedCount = 0
        )

    /**
     * Advances to the next angle, or to [FaceRegistrationUiState.Preview] when
     * the wizard is on the last step. A step can only be passed once its angle
     * has a persisted embedding; anything else is a no-op.
     */
    fun onNext(
        state: FaceRegistrationUiState,
        completedAngles: Set<CaptureAngle>,
        capturePaths: Map<CaptureAngle, String>
    ): FaceRegistrationUiState {
        if (state !is FaceRegistrationUiState.Capture) return state
        if (state.currentStep.toAngle() !in completedAngles) return state

        val completedCount = completedAngles.size
        if (state.stepNumber >= state.totalSteps) {
            return FaceRegistrationUiState.Preview(
                personName = state.personName,
                previewItems = FaceCaptureStep.ALL.map { step ->
                    CapturePreviewItem(
                        step = step,
                        imagePath = capturePaths[step.toAngle()]
                    )
                },
                progress = CaptureProgress(
                    completedSteps = completedCount,
                    totalSteps = state.totalSteps
                )
            )
        }

        val nextNumber = state.stepNumber + 1
        return state.copy(
            currentStep = FaceCaptureStep.ALL[nextNumber - 1],
            stepNumber = nextNumber,
            progress = CaptureProgress(
                completedSteps = completedCount,
                totalSteps = state.totalSteps
            )
        )
    }

    /** Moves back one angle; a no-op on the first step or outside the wizard. */
    fun onBack(
        state: FaceRegistrationUiState,
        completedAngles: Set<CaptureAngle>
    ): FaceRegistrationUiState {
        if (state !is FaceRegistrationUiState.Capture || state.stepNumber <= 1) return state

        val previousNumber = state.stepNumber - 1
        return state.copy(
            currentStep = FaceCaptureStep.ALL[previousNumber - 1],
            stepNumber = previousNumber,
            progress = CaptureProgress(
                completedSteps = completedAngles.size,
                totalSteps = state.totalSteps
            )
        )
    }

    /**
     * Idempotent resume: positions the wizard on the first angle that has no
     * persisted embedding so a process-death restart continues where the user
     * left off. No-op when the wizard is already on that angle or is showing
     * the preview.
     */
    fun resumeToFirstUncaptured(
        state: FaceRegistrationUiState,
        completedAngles: Set<CaptureAngle>
    ): FaceRegistrationUiState {
        if (state !is FaceRegistrationUiState.Capture) return state

        val firstUncaptured = FaceCaptureStep.ALL.firstOrNull { it.toAngle() !in completedAngles }
            ?: return state
        val index = FaceCaptureStep.ALL.indexOf(firstUncaptured)
        if (index < 0 || index + 1 == state.stepNumber) return state

        return state.copy(
            currentStep = firstUncaptured,
            stepNumber = index + 1,
            progress = CaptureProgress(
                completedSteps = completedAngles.size,
                totalSteps = state.totalSteps
            )
        )
    }

    /** Fresh wizard state after a retake wipe. */
    fun retake(personId: String, personName: String): FaceRegistrationUiState.Capture =
        initial(personId, personName)

    fun captureState(
        personId: String,
        personName: String,
        step: FaceCaptureStep,
        stepNumber: Int,
        completedCount: Int
    ): FaceRegistrationUiState.Capture = FaceRegistrationUiState.Capture(
        personId = personId,
        personName = personName,
        currentStep = step,
        stepNumber = stepNumber,
        totalSteps = FaceCaptureStep.ALL.size,
        progress = CaptureProgress(
            completedSteps = completedCount,
            totalSteps = FaceCaptureStep.ALL.size
        )
    )

    private fun FaceCaptureStep.toAngle(): CaptureAngle = CaptureAngle.valueOf(name)
}
