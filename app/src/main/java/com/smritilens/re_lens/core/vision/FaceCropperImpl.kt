package com.smritilens.re_lens.core.vision

import android.graphics.Bitmap
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.Rect
import android.media.Image
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageProxy
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import com.smritilens.re_lens.core.ai.impl.FaceModelLoader
import com.smritilens.re_lens.core.vision.model.AlignedFaceImage
import com.smritilens.re_lens.core.vision.model.BoundingBox
import com.smritilens.re_lens.core.vision.model.DetectedFace
import com.smritilens.re_lens.core.vision.model.FaceCropResult
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Default [FaceCropper].
 *
 * Pipeline: decode the `YUV_420_888` frame to an `ARGB_8888` bitmap, rotate it
 * upright (no-op for 0°), crop the face region defined by the normalized
 * [BoundingBox] with symmetric padding and clamping, make it square, and resize
 * to the FaceNet input size ([FaceModelLoader.INPUT_SIZE]). Only the returned
 * bitmap survives; every intermediate bitmap is recycled.
 *
 * The [FaceModelLoader.INPUT_SIZE] reference is a deliberate read-only contract
 * pin: it keeps the crop size in sync with the FaceNet input the
 * `core/ai` pipeline expects. No FaceNet inference happens here.
 */
class FaceCropperImpl @Inject constructor() : FaceCropper {

    @ExperimentalGetImage
    override suspend fun crop(
        imageProxy: ImageProxy,
        detectedFace: DetectedFace
    ): FaceCropResult = withContext(Dispatchers.Default) {
        val rotation = imageProxy.imageInfo.rotationDegrees
        val source = decodeToArgb8888(imageProxy)
        try {
            val uprightWidth = uprightDimension(source.width, source.height, rotation)
            val uprightHeight = uprightDimension(source.height, source.width, rotation)
            val upright = rotateToUpright(source, rotation)
            try {
                val cropRect = computeCropRect(
                    box = detectedFace.boundingBox,
                    frameWidth = uprightWidth,
                    frameHeight = uprightHeight
                )
                val square = cropSquare(upright, cropRect)
                val output = resizeToModelInput(square)
                val result = FaceCropResult(
                    image = AlignedFaceImage(
                        bitmap = output,
                        width = output.width,
                        height = output.height,
                        rotationApplied = rotation.toFloat(),
                        cropRect = cropRect
                    ),
                    sourceWidth = uprightWidth,
                    sourceHeight = uprightHeight,
                    rotationAppliedDegrees = rotation
                )
                if (square !== output) square.recycle()
                result
            } finally {
                if (upright !== source) upright.recycle()
            }
        } finally {
            source.recycle()
        }
    }

    /** Frame dimension after the CameraX rotation has been applied. */
    private fun uprightDimension(primary: Int, secondary: Int, rotation: Int): Int =
        if (rotation % 180 == 0) primary else secondary

    @ExperimentalGetImage
    private fun decodeToArgb8888(imageProxy: ImageProxy): Bitmap {
        val image = imageProxy.image
            ?: throw FaceCropException(
                FaceCropException.Type.UNAVAILABLE_PIXELS,
                "The frame is no longer available for cropping."
            )
        return try {
            yuv420ToArgb8888(image)
        } catch (e: FaceCropException) {
            throw e
        } catch (e: Exception) {
            throw FaceCropException(
                FaceCropException.Type.DECODE_FAILURE,
                "Could not decode the frame to a bitmap.",
                e
            )
        }
    }

    private fun rotateToUpright(source: Bitmap, rotation: Int): Bitmap {
        if (rotation == 0) return source
        return try {
            Bitmap.createBitmap(
                source,
                0,
                0,
                source.width,
                source.height,
                Matrix().apply { postRotate(rotation.toFloat()) },
                true
            )
        } catch (e: OutOfMemoryError) {
            throw FaceCropException(
                FaceCropException.Type.ALLOCATION_FAILURE,
                "Not enough memory to rotate the frame upright.",
                e
            )
        }
    }

    /**
     * Converts the normalized box into an upright, square pixel region with
     * symmetric head margin, clamped to the frame.
     */
    private fun computeCropRect(
        box: BoundingBox,
        frameWidth: Int,
        frameHeight: Int
    ): Rect {
        if (frameWidth <= 0 || frameHeight <= 0) {
            throw FaceCropException(
                FaceCropException.Type.EMPTY_REGION,
                "The frame has no cropable pixels."
            )
        }
        val left = box.left
        val top = box.top
        val right = box.right
        val bottom = box.bottom
        if (!isValidNormalizedBox(left, top, right, bottom)) {
            throw FaceCropException(
                FaceCropException.Type.INVALID_FACE,
                "The face bounding box is malformed or out of range."
            )
        }

        val boxLeft = left * frameWidth
        val boxTop = top * frameHeight
        val boxRight = right * frameWidth
        val boxBottom = bottom * frameHeight
        val padding = PADDING_RATIO * maxOf(boxRight - boxLeft, boxBottom - boxTop)

        val paddedLeft = (boxLeft - padding).toInt().coerceIn(0, frameWidth - 1)
        val paddedTop = (boxTop - padding).toInt().coerceIn(0, frameHeight - 1)
        val paddedRight = (boxRight + padding).toInt().coerceIn(1, frameWidth)
        val paddedBottom = (boxBottom + padding).toInt().coerceIn(1, frameHeight)

        val paddedWidth = paddedRight - paddedLeft
        val paddedHeight = paddedBottom - paddedTop
        if (paddedWidth <= 0 || paddedHeight <= 0) {
            throw FaceCropException(
                FaceCropException.Type.EMPTY_REGION,
                "The padded face region collapsed to nothing."
            )
        }

        val side = minOf(maxOf(paddedWidth, paddedHeight), minOf(frameWidth, frameHeight))
        val centerX = paddedLeft + paddedWidth / 2f
        val centerY = paddedTop + paddedHeight / 2f
        val squareLeft = (centerX - side / 2f).toInt().coerceIn(0, frameWidth - side)
        val squareTop = (centerY - side / 2f).toInt().coerceIn(0, frameHeight - side)
        return Rect(squareLeft, squareTop, squareLeft + side, squareTop + side)
    }

    private fun isValidNormalizedBox(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float
    ): Boolean = left.isFinite() && top.isFinite() && right.isFinite() && bottom.isFinite() &&
        left >= 0f && top >= 0f && right <= 1f && bottom <= 1f &&
        left < right && top < bottom

    private fun cropSquare(upright: Bitmap, rect: Rect): Bitmap {
        if (rect.width() <= 0 || rect.height() <= 0 ||
            rect.left < 0 || rect.top < 0 ||
            rect.right > upright.width || rect.bottom > upright.height
        ) {
            throw FaceCropException(
                FaceCropException.Type.EMPTY_REGION,
                "The crop region is outside the frame."
            )
        }
        return try {
            Bitmap.createBitmap(upright, rect.left, rect.top, rect.width(), rect.height())
        } catch (e: OutOfMemoryError) {
            throw FaceCropException(
                FaceCropException.Type.ALLOCATION_FAILURE,
                "Not enough memory to crop the face.",
                e
            )
        }
    }

    private fun resizeToModelInput(square: Bitmap): Bitmap {
        val size = FaceModelLoader.INPUT_SIZE
        if (square.width == size && square.height == size) return square
        return try {
            square.scale(size, size, true)
        } catch (e: OutOfMemoryError) {
            throw FaceCropException(
                FaceCropException.Type.ALLOCATION_FAILURE,
                "Not enough memory to resize the face crop.",
                e
            )
        }
    }

    /** Decodes a `YUV_420_888` [Image] into an `ARGB_8888` [Bitmap]. */
    private fun yuv420ToArgb8888(image: Image): Bitmap {
        if (image.format != ImageFormat.YUV_420_888 || image.planes.size < 3) {
            throw FaceCropException(
                FaceCropException.Type.DECODE_FAILURE,
                "Unsupported frame format: ${image.format}."
            )
        }
        val width = image.width
        val height = image.height
        val bitmap = try {
            createBitmap(width, height, Bitmap.Config.ARGB_8888)
        } catch (e: OutOfMemoryError) {
            throw FaceCropException(
                FaceCropException.Type.ALLOCATION_FAILURE,
                "Not enough memory to allocate the decoded frame.",
                e
            )
        }

        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]
        val yBytes = readPlane(yPlane)
        val uBytes = readPlane(uPlane)
        val vBytes = readPlane(vPlane)
        val yRowStride = yPlane.rowStride
        val uRowStride = uPlane.rowStride
        val vRowStride = vPlane.rowStride
        val uPixelStride = uPlane.pixelStride
        val vPixelStride = vPlane.pixelStride

        val pixels = IntArray(width * height)
        var index = 0
        for (y in 0 until height) {
            val chromaY = y shr 1
            for (x in 0 until width) {
                val yIndex = y * yRowStride + x
                val uIndex = chromaY * uRowStride + (x shr 1) * uPixelStride
                val vIndex = chromaY * vRowStride + (x shr 1) * vPixelStride
                val yValue = if (yIndex < yBytes.size) yBytes[yIndex].toInt() and 0xFF else 16
                val uValue = if (uIndex < uBytes.size) (uBytes[uIndex].toInt() and 0xFF) - 128 else 0
                val vValue = if (vIndex < vBytes.size) (vBytes[vIndex].toInt() and 0xFF) - 128 else 0
                val y1192 = 1192 * yValue
                val r = clampByte((y1192 + 1634 * vValue) shr 10)
                val g = clampByte((y1192 - 833 * vValue - 400 * uValue) shr 10)
                val b = clampByte((y1192 + 2066 * uValue) shr 10)
                pixels[index++] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
        return bitmap
    }

    private fun readPlane(plane: Image.Plane): ByteArray {
        val buffer = plane.buffer
        buffer.rewind()
        return ByteArray(buffer.remaining()).also { buffer.get(it) }
    }

    private fun clampByte(value: Int): Int = value.coerceIn(0, 255)

    private companion object {
        /** Symmetric head margin added around the face, as a fraction of the largest face side. */
        const val PADDING_RATIO = 0.2f
    }
}
