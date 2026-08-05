package com.smritilens.re_lens.core.ai.contracts

import com.smritilens.re_lens.core.ai.models.SpeechTranscript
import com.smritilens.re_lens.core.common.OperationResult

interface SpeechRecognitionEngine {
    suspend fun recognizeSpeech(audioFilePath: String): OperationResult<SpeechTranscript>
}
