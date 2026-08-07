package com.smritilens.re_lens.feature.conversation.audio

/**
 * One immutable slice of captured audio.
 *
 * @property timestamp wall-clock capture time in UTC milliseconds
 * @property sampleRate sample rate of [samples] in Hz (always
 *   [AudioConfiguration.SAMPLE_RATE_HZ] today)
 * @property samples mono 16-bit signed PCM samples, one entry per frame
 */
class PCMChunk(
    val timestamp: Long,
    val sampleRate: Int,
    val samples: ShortArray
) {

    /** Number of PCM frames contained in this chunk. */
    val frameCount: Int = samples.size

    /** Approximate duration of this chunk in milliseconds. */
    val durationMillis: Long = (samples.size * 1_000L) / sampleRate
}
