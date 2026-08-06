package com.smritilens.re_lens.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.smritilens.re_lens.data.local.converter.FloatArrayConverter
import com.smritilens.re_lens.data.local.converter.LocalDateTimeConverter
import com.smritilens.re_lens.data.local.converter.StringListConverter
import com.smritilens.re_lens.data.local.dao.FaceCaptureDao
import com.smritilens.re_lens.data.local.dao.FaceEmbeddingDao
import com.smritilens.re_lens.data.local.dao.MemoryDao
import com.smritilens.re_lens.data.local.dao.PairConfigDao
import com.smritilens.re_lens.data.local.dao.PersonDao
import com.smritilens.re_lens.data.local.dao.QuestionLogDao
import com.smritilens.re_lens.data.local.dao.ReminderDao
import com.smritilens.re_lens.data.local.dao.UnknownPersonDao
import com.smritilens.re_lens.data.local.entity.FaceCaptureEntity
import com.smritilens.re_lens.data.local.entity.FaceEmbeddingEntity
import com.smritilens.re_lens.data.local.entity.MemoryEntity
import com.smritilens.re_lens.data.local.entity.PairConfigEntity
import com.smritilens.re_lens.data.local.entity.PersonEntity
import com.smritilens.re_lens.data.local.entity.QuestionLogEntity
import com.smritilens.re_lens.data.local.entity.ReminderEntity
import com.smritilens.re_lens.data.local.entity.UnknownPersonEntity

@Database(
    entities = [
        PersonEntity::class,
        FaceEmbeddingEntity::class,
        FaceCaptureEntity::class,
        MemoryEntity::class,
        ReminderEntity::class,
        UnknownPersonEntity::class,
        QuestionLogEntity::class,
        PairConfigEntity::class
    ],
    version = 2,
    exportSchema = true
)
@TypeConverters(
    LocalDateTimeConverter::class,
    FloatArrayConverter::class,
    StringListConverter::class
)
abstract class MemoryAssistantDatabase : RoomDatabase() {

    abstract fun personDao(): PersonDao

    abstract fun faceEmbeddingDao(): FaceEmbeddingDao

    abstract fun faceCaptureDao(): FaceCaptureDao

    abstract fun memoryDao(): MemoryDao

    abstract fun reminderDao(): ReminderDao

    abstract fun unknownPersonDao(): UnknownPersonDao

    abstract fun questionLogDao(): QuestionLogDao

    abstract fun pairConfigDao(): PairConfigDao
}
