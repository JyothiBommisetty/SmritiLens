package com.smritilens.re_lens.feature.storage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smritilens.re_lens.core.storage.FileStorageManager
import com.smritilens.re_lens.core.storage.StorageCategory
import com.smritilens.re_lens.core.storage.StorageLocations
import com.smritilens.re_lens.core.storage.StorageUsageScanner
import com.smritilens.re_lens.domain.repository.FaceCaptureRepository
import com.smritilens.re_lens.domain.repository.PersonRepository
import com.smritilens.re_lens.domain.repository.UnknownPersonRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Drives the Storage screen: measures each storage category and lets the user
 * remove capture files that are no longer referenced by any database row.
 *
 * ## Orphan semantics
 *
 * A file under `face_captures/` is orphaned when its absolute path is not in
 * `face_captures.imagePath`; a file under `recognition_captures/` is orphaned
 * when its absolute path is not in `unknown_people.snapshotPath` or
 * `people.snapshotPath`. Only those two image directories are ever purged —
 * conversation staging, AI models and the database are measured but never
 * touched, so the Task 5.8 durability guarantee and model provisioning are
 * preserved.
 *
 * Deletion goes exclusively through [FileStorageManager.delete], the single
 * owner of on-device file deletion. The purge is best-effort: a failed delete
 * is counted, never thrown, and never blocks the flow.
 */
@HiltViewModel
class StorageViewModel @Inject constructor(
    private val storageLocations: StorageLocations,
    private val fileStorageManager: FileStorageManager,
    private val faceCaptureRepository: FaceCaptureRepository,
    private val unknownPersonRepository: UnknownPersonRepository,
    private val personRepository: PersonRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<StorageUiState>(StorageUiState.Loading)
    val uiState: StateFlow<StorageUiState> = _uiState.asStateFlow()

    private var orphanedFiles: List<File> = emptyList()

    init {
        refresh()
    }

    /** Re-measures every category and rescans for orphaned capture files. */
    fun refresh() {
        viewModelScope.launch {
            _uiState.value = StorageUiState.Loading
            orphanedFiles = emptyList()
            try {
                _uiState.value = scanState()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = StorageUiState.Error(UNABLE_TO_LOAD_MESSAGE)
            }
        }
    }

    /**
     * Removes every currently detected orphaned capture file through
     * [FileStorageManager.delete], then re-scans so the report reflects the
     * freed space. Ignored while a purge is already in flight or when there is
     * nothing to remove.
     */
    fun purgeOrphans() {
        val current = _uiState.value as? StorageUiState.Ready ?: return
        if (current.isPurgeInProgress) return
        val targets = orphanedFiles
        if (targets.isEmpty()) return

        viewModelScope.launch {
            _uiState.update { state ->
                if (state is StorageUiState.Ready) {
                    state.copy(isPurgeInProgress = true, error = null)
                } else {
                    state
                }
            }
            try {
                var removedCount = 0
                var removedBytes = 0L
                var failedCount = 0
                for (file in targets) {
                    val bytes = file.length()
                    if (fileStorageManager.delete(file)) {
                        removedCount++
                        removedBytes += bytes
                    } else {
                        failedCount++
                    }
                }
                orphanedFiles = emptyList()
                val latest = scanState()
                _uiState.value = latest.copy(
                    isPurgeInProgress = false,
                    purgeResult = StorageUiState.StoragePurgeResult(
                        removedCount = removedCount,
                        removedBytes = removedBytes,
                        failedCount = failedCount
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { state ->
                    if (state is StorageUiState.Ready) {
                        state.copy(
                            isPurgeInProgress = false,
                            error = UNABLE_TO_PURGE_MESSAGE
                        )
                    } else {
                        state
                    }
                }
            }
        }
    }

    private suspend fun scanState(): StorageUiState.Ready {
        val referencedCapturePaths =
            faceCaptureRepository.observeAllImagePaths().first().toSet()
        val referencedRecognitionPaths = buildSet {
            unknownPersonRepository.observeAll().first().forEach { add(it.snapshotPath) }
            personRepository.observePeople().first().forEach {
                addAll(listOfNotNull(it.snapshotPath))
            }
        }
        val filesDir = storageLocations.filesDirectory
        val capturesRoot = File(filesDir, CAPTURES_DIRECTORY)
        val recognitionRoot = File(filesDir, RECOGNITION_DIRECTORY)
        val databaseFile = storageLocations.databaseFile

        val roots = mapOf(
            StorageCategory.FACE_CAPTURES to listOf(capturesRoot),
            StorageCategory.RECOGNITION_CAPTURES to listOf(recognitionRoot),
            StorageCategory.CONVERSATION_STAGING to listOf(File(filesDir, STAGING_DIRECTORY)),
            StorageCategory.AI_MODELS to listOf(
                File(filesDir, VOSK_MODEL_DIRECTORY),
                File(filesDir, GEMMA_MODEL_FILE),
                File(filesDir, FACE_MODEL_FILE)
            ),
            StorageCategory.DATABASE to listOf(
                databaseFile,
                File(databaseFile.path + WAL_SUFFIX),
                File(databaseFile.path + SHM_SUFFIX)
            )
        )

        val usage = withContext(Dispatchers.IO) { StorageUsageScanner.scan(roots) }
        val orphans = withContext(Dispatchers.IO) {
            StorageUsageScanner.findOrphanedCaptureFiles(
                capturesRoot = capturesRoot,
                recognitionRoot = recognitionRoot,
                referencedCapturePaths = referencedCapturePaths,
                referencedRecognitionPaths = referencedRecognitionPaths
            )
        }
        orphanedFiles = orphans
        return StorageUiState.Ready(
            categories = usage,
            orphanedCount = orphans.size,
            orphanedBytes = orphans.sumOf { it.length() }
        )
    }

    private companion object {
        const val CAPTURES_DIRECTORY = "face_captures"
        const val RECOGNITION_DIRECTORY = "recognition_captures"
        const val STAGING_DIRECTORY = "conversation_artifact_staging"
        const val VOSK_MODEL_DIRECTORY = "vosk-model"
        const val GEMMA_MODEL_FILE = "gemma_model.gguf"
        const val FACE_MODEL_FILE = "face_embedding.tflite"
        const val WAL_SUFFIX = "-wal"
        const val SHM_SUFFIX = "-shm"
        const val UNABLE_TO_LOAD_MESSAGE = "Unable to load storage usage."
        const val UNABLE_TO_PURGE_MESSAGE = "Unable to remove temporary files."
    }
}
