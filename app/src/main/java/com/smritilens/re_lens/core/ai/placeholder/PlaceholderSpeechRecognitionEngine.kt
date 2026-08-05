package com.smritilens.re_lens.core.ai.placeholder

import com.smritilens.re_lens.core.ai.contracts.SpeechRecognitionEngine
import com.smritilens.re_lens.core.ai.models.SpeechTranscript
import com.smritilens.re_lens.core.common.OperationResult

class PlaceholderSpeechRecognitionEngine : SpeechRecognitionEngine {
    override suspend fun recognizeSpeech(audioFilePath: String): OperationResult<SpeechTranscript> =
        throw UnsupportedOperationException("Not implemented yet.")
}
