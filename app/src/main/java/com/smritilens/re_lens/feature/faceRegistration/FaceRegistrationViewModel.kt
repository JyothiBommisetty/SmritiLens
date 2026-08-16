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
import kotlinx.coroutines.launch

/**
 * Drives the 5-angle face registration wizard.
 *
 * All transition logic lives in [RegistrationFlowReducer] (pure JVM, tested
 * on the host). The ViewModel only supplies persisted state — embeddings and
 * captures from the repositories — so the wizard never fakes progress:
 * completion is derived from the embeddings actually persisted for the person
 * (via [FaceEmbeddingRepository]), which also makes it survive process death
 * and app restarts.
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

    private val _uiState = MutableStateFlow<FaceRegistrationUiState>(
        RegistrationFlowReducer.initial(personId, personName)
    )
    val uiState: StateFlow<FaceRegistrationUiState> = _uiState.asStateFlow()

    init {
        faceEmbeddingRepository.observeByPersonId(personId)
            .onEach { embeddings ->
                val completed = embeddings.map { it.captureAngle }.toSet()
                _completedAngles.value = completed
                _uiState.value = RegistrationFlowReducer.resumeToFirstUncaptured(
                    state = _uiState.value,
                    completedAngles = completed
                )
            }
            .launchIn(viewModelScope)

        faceCaptureRepository.observeByPersonId(personId)
            .onEach { captures ->
                _capturePaths.value = captures.associate { it.captureAngle to it.imagePath }
            }
            .launchIn(viewModelScope)
    }

    fun onNext() {
        _uiState.value = RegistrationFlowReducer.onNext(
            state = _uiState.value,
            completedAngles = _completedAngles.value,
            capturePaths = _capturePaths.value
        )
    }

    fun onBack() {
        _uiState.value = RegistrationFlowReducer.onBack(
            state = _uiState.value,
            completedAngles = _completedAngles.value
        )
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
        _uiState.value = RegistrationFlowReducer.retake(personId, personName)
    }

    /**
     * Reads the decrypted bytes of a persisted capture image for the preview
     * tiles. Legacy plaintext files and encrypted files are both handled by
     * [FileStorageManager.readImageBytes]; returns `null` when the image
     * cannot be read so the tile can render its placeholder.
     */
    fun readPreviewImageBytes(imagePath: String): ByteArray? =
        fileStorageManager.readImageBytes(File(imagePath))

    private companion object {
        const val KEY_PERSON_NAME = "personName"
        const val KEY_PERSON_ID = "personId"
    }
}
