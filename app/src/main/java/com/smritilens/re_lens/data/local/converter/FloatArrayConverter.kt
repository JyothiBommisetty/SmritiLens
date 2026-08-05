package com.smritilens.re_lens.data.local.converter

import androidx.room.TypeConverter
import java.nio.ByteBuffer
import java.nio.ByteOrder

class FloatArrayConverter {

    @TypeConverter
    fun fromFloatArray(value: FloatArray): ByteArray {
        val buffer = ByteBuffer.allocate(value.size * Float.SIZE_BYTES)
        buffer.order(ByteOrder.BIG_ENDIAN).asFloatBuffer().put(value)
        return buffer.array()
    }

    @TypeConverter
    fun toFloatArray(value: ByteArray): FloatArray {
        val buffer = ByteBuffer.wrap(value).order(ByteOrder.BIG_ENDIAN)
        val result = FloatArray(value.size / Float.SIZE_BYTES)
        buffer.asFloatBuffer().get(result)
        return result
    }
}
