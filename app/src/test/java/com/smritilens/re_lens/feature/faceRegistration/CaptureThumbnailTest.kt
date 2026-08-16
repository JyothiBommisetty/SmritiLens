package com.smritilens.re_lens.feature.faceRegistration

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM tests for [thumbnailSampleSize]: the downsampling factor must be a
 * power of two and keep the smaller decoded edge at least as large as the
 * target, and invalid input must fall back to no downsampling.
 */
class CaptureThumbnailTest {

    @Test
    fun smallerThanTarget_returnsOne() {
        assertEquals(1, thumbnailSampleSize(100, 100, 256))
        assertEquals(1, thumbnailSampleSize(200, 150, 256))
    }

    @Test
    fun exactlyAtTarget_returnsOne() {
        assertEquals(1, thumbnailSampleSize(256, 256, 256))
    }

    @Test
    fun exactlyDoubleTarget_returnsTwo() {
        assertEquals(2, thumbnailSampleSize(512, 512, 256))
    }

    @Test
    fun largePortrait_downSamplesByFour() {
        // 1920x1080 -> 480x270 at sample 4; halving once more would fall under.
        assertEquals(4, thumbnailSampleSize(1920, 1080, 256))
    }

    @Test
    fun largeLandscape_downSamplesByEight() {
        // 4000x3000 -> 500x375 at sample 8; halving again lands under 256.
        assertEquals(8, thumbnailSampleSize(4000, 3000, 256))
    }

    @Test
    fun resultKeepsSmallerEdgeAtOrAboveTarget() {
        // Property-style check across several sizes: the sampled-down smaller
        // edge must never drop below the target, unless the source itself was
        // already smaller (downsampling cannot enlarge).
        val sizes = listOf(
            1920 to 1080,
            4000 to 3000,
            3264 to 2448,
            1080 to 1920,
            800 to 600,
            500 to 250,
            12000 to 4000
        )
        val target = 256
        sizes.forEach { (width, height) ->
            val sample = thumbnailSampleSize(width, height, target)
            val sampledWidth = width / sample
            val sampledHeight = height / sample
            val sampledMin = minOf(sampledWidth, sampledHeight)
            val sourceMin = minOf(width, height)
            assertTrue(
                "sampled size ($sampledWidth x $sampledHeight) must keep the " +
                    "smaller edge >= $target for source $width x $height",
                sampledMin >= target || sourceMin < target
            )
            assertEquals(
                "sample must be a power of two for $width x $height",
                sample,
                Integer.highestOneBit(sample)
            )
        }
    }

    @Test
    fun invalidTarget_returnsOne() {
        assertEquals(1, thumbnailSampleSize(1920, 1080, 0))
        assertEquals(1, thumbnailSampleSize(1920, 1080, -1))
    }

    @Test
    fun invalidSource_returnsOne() {
        assertEquals(1, thumbnailSampleSize(0, 1080, 256))
        assertEquals(1, thumbnailSampleSize(1920, 0, 256))
        assertEquals(1, thumbnailSampleSize(-5, 1080, 256))
    }
}
