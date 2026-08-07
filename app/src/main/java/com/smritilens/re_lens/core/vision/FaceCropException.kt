package com.smritilens.re_lens.core.vision

/**
 * Typed failure from the face-cropping pipeline.
 *
 * @property type The failure category (see [Type]).
 */
class FaceCropException(
    val type: Type,
    message: String? = null,
    cause: Throwable? = null
) : Exception(message, cause) {

    enum class Type {
        /** The frame has no usable pixel data (e.g. already closed). */
        UNAVAILABLE_PIXELS,

        /** The computed crop region is empty or degenerate. */
        EMPTY_REGION,

        /** The frame could not be decoded into a bitmap. */
        DECODE_FAILURE,

        /** The detected face's bounding box is malformed or out of range. */
        INVALID_FACE,

        /** A bitmap allocation failed (low memory). */
        ALLOCATION_FAILURE
    }
}
