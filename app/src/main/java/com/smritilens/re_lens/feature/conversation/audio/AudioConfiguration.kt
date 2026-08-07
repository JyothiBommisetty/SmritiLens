package com.smritilens.re_lens.feature.conversation.audio

import android.media.AudioFormat

/**
 * Fixed capture contract for the audio pipeline.
 *
 * The pipeline is locked to 16 kHz / mono / 16-bit linear PCM, which is the
 * exact format Vosk's acoustic model consumes natively, so future speech
 * recognition can feed raw [PCMChunk]s straight into the recognizer without
 * any resampling or re-encoding.
 */
object AudioConfiguration {

    /** Nominal sample rate in Hz. Vosk models are trained at 16 kHz. */
    const val SAMPLE_RATE_HZ: Int = 16_000

    /** Number of interleaved channels; always 1 (mono). */
    const val CHANNEL_COUNT: Int = 1

    /** Android channel mask matching [CHANNEL_COUNT]. */
    val CHANNEL_IN: Int = AudioFormat.CHANNEL_IN_MONO

    /** 16-bit signed little-endian linear PCM. */
    val ENCODING: Int = AudioFormat.ENCODING_PCM_16BIT

    /** Bytes per PCM frame (mono, 16-bit). */
    const val BYTES_PER_FRAME: Int = 2

    /**
     * Number of frames read per [PCMChunk]. At 16 kHz this is a 256 ms slice
     * (4,096 frames), a comfortable granularity for real-time consumers such
     * as Vosk's streaming recognizer.
     */
    const val CHUNK_SIZE_FRAMES: Int = 4_096
}
