package com.smritilens.re_lens.feature.faceRegistration

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smritilens.re_lens.core.model.CaptureAngle
import com.smritilens.re_lens.core.storage.FileStorageManager
import com.smritilens.re_lens.domain.repository.FaceCaptureRepository
import com.smritilens.re_lens.domain.repository.FaceEmbeddingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Drives the 5-angle face registration wizard.
 *
 * The wizard never fakes progress: completion is derived from the embeddings
 * actually persisted for the person (via [FaceEmbeddingRepository]), so it
 * survives process death and app restarts. The step pointer only advances past
 * an angle once that angle's embedding exists, and "Next" is rejected for an
 * uncaptured angle.
 */
@HiltViewModel
class FaceRegistrationViewModel @Inject constructor(
    private val faceEmbeddingRepository: FaceEmbeddingRepository,
    private val faceCaptureRepository: FaceCaptureRepository,
    private val fileStorageManager: FileStorageManager,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val personId: String = savedStateHandle[KEY_PERSON_ID] ?: ""
    private val personName: String = savedStateHandle[KEY_PERSON_NAME] ?: ""

    private val _completedAngles = MutableStateFlow<Set<CaptureAngle>>(emptySet())
    val completedAngles: StateFlow<Set<CaptureAngle>> = _completedAngles.asStateFlow()

    /** CaptureAngle -> persisted image path, kept live from the captures table. */
    private val _capturePaths = MutableStateFlow<Map<CaptureAngle, String>>(emptyMap())

    private var resumeApplied = false

    private val _uiState = MutableStateFlow<FaceRegistrationUiState>(
        captureState(step = FaceCaptureStep.ALL.first(), stepNumber = 1, completedCount = 0)
    )
    val uiState: StateFlow<FaceRegistrationUiState> = _uiState.asStateFlow()

    init {
        faceEmbeddingRepository.observeByPersonId(personId)
            .onEach { embeddings ->
                val completed = embeddings.map { it.captureAngle }.toSet()
                _completedAngles.value = completed
                resumeToFirstUncaptured(completed)
            }
            .launchIn(viewModelScope)

        faceCaptureRepository.observeByPersonId(personId)
            .onEach { captures ->
                _capturePaths.value = captures.associate { it.captureAngle to it.imagePath }
            }
            .launchIn(viewModelScope)
    }

    fun onNext() {
        _uiState.update { state ->
            if (state !is FaceRegistrationUiState.Capture) return@update state
            if (state.currentStep.toAngle() !in _completedAngles.value) return@update state

            val completedCount = _completedAngles.value.count { angle ->
                FaceCaptureStep.ALL.any { it.toAngle() == angle }
            }
            if (state.stepNumber >= state.totalSteps) {
                FaceRegistrationUiState.Preview(
                    personName = state.personName,
                    previewItems = FaceCaptureStep.ALL.map { step ->
                        CapturePreviewItem(
                            step = step,
                            imagePath = _capturePaths.value[step.toAngle()]
                        )
                    },
                    progress = CaptureProgress(
                        completedSteps = completedCount,
                        totalSteps = state.totalSteps
                    )
                )
            } else {
                val nextNumber = state.stepNumber + 1
                state.copy(
                    currentStep = FaceCaptureStep.ALL[nextNumber - 1],
                    stepNumber = nextNumber,
                    progress = CaptureProgress(
                        completedSteps = completedCount,
                        totalSteps = state.totalSteps
                    )
                )
            }
        }
    }

    fun onBack() {
        _uiState.update { state ->
            if (state !is FaceRegistrationUiState.Capture || state.stepNumber <= 1) {
                return@update state
            }
            val previousNumber = state.stepNumber - 1
            state.copy(
                currentStep = FaceCaptureStep.ALL[previousNumber - 1],
                stepNumber = previousNumber,
                progress = CaptureProgress(
                    completedSteps = _completedAngles.value.size,
                    totalSteps = state.totalSteps
                )
            )
        }
    }

    /**
     * Wipes every persisted capture + embedding for the person, then restarts
     * the wizard at the first angle so enrolment can begin again from scratch.
     */
    fun onRetake() {
        viewModelScope.launch {
            faceCaptureRepository.deleteByPersonId(personId)
            faceEmbeddingRepository.deleteByPersonId(personId)
            // Old capture files are no longer referenced by any database row
            // after the deletes above; free them too so a retake does not leave
            // orphaned images under face_captures/{personId}/.
            fileStorageManager.deleteCapturesFor(personId)
        }
        _uiState.value = captureState(
            step = FaceCaptureStep.ALL.first(),
            stepNumber = 1,
            completedCount = 0
        )
    }

    /**
     * Reads the decrypted bytes of a persisted capture image for the preview
     * tiles. Legacy plaintext files and encrypted files are both handled by
     * [FileStorageManager.readImageBytes]; returns `null` when the image
     * cannot be read so the tile can render its placeholder.
     */
    fun readPreviewImageBytes(imagePath: String): ByteArray? =
        fileStorageManager.readImageBytes(File(imagePath))

    private fun resumeToFirstUncaptured(completed: Set<CaptureAngle>) {
        if (resumeApplied) return
        resumeApplied = true
        _uiState.update { state ->
            if (state !is FaceRegistrationUiState.Capture) return@update state
            val firstUncaptured = FaceCaptureStep.ALL.firstOrNull { it.toAngle() !in completed }
                ?: return@update state
            val index = FaceCaptureStep.ALL.indexOf(firstUncaptured)
            if (index >= 0 && index + 1 != state.stepNumber) {
                state.copy(
                    currentStep = firstUncaptured,
                    stepNumber = index + 1,
                    progress = CaptureProgress(
                        completedSteps = completed.size,
                        totalSteps = state.totalSteps
                    )
                )
            } else {
                state
            }
        }
    }

    private fun captureState(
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

    private companion object {
        const val KEY_PERSON_NAME = "personName"
        const val KEY_PERSON_ID = "personId"
    }
}
