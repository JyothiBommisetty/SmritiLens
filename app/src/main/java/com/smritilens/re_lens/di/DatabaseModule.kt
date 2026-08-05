package com.smritilens.re_lens.di

import android.content.Context
import androidx.room.Room
import com.smritilens.re_lens.core.common.Constants
import com.smritilens.re_lens.data.local.dao.FaceEmbeddingDao
import com.smritilens.re_lens.data.local.dao.MemoryDao
import com.smritilens.re_lens.data.local.dao.PairConfigDao
import com.smritilens.re_lens.data.local.dao.PersonDao
import com.smritilens.re_lens.data.local.dao.QuestionLogDao
import com.smritilens.re_lens.data.local.dao.ReminderDao
import com.smritilens.re_lens.data.local.dao.UnknownPersonDao
import com.smritilens.re_lens.data.local.database.MemoryAssistantDatabase
import com.smritilens.re_lens.data.repository.FaceEmbeddingRepositoryImpl
import com.smritilens.re_lens.data.repository.MemoryRepositoryImpl
import com.smritilens.re_lens.data.repository.PairConfigRepositoryImpl
import com.smritilens.re_lens.data.repository.PersonRepositoryImpl
import com.smritilens.re_lens.data.repository.QuestionLogRepositoryImpl
import com.smritilens.re_lens.data.repository.ReminderRepositoryImpl
import com.smritilens.re_lens.data.repository.UnknownPersonRepositoryImpl
import com.smritilens.re_lens.domain.repository.FaceEmbeddingRepository
import com.smritilens.re_lens.domain.repository.MemoryRepository
import com.smritilens.re_lens.domain.repository.PairConfigRepository
import com.smritilens.re_lens.domain.repository.PersonRepository
import com.smritilens.re_lens.domain.repository.QuestionLogRepository
import com.smritilens.re_lens.domain.repository.ReminderRepository
import com.smritilens.re_lens.domain.repository.UnknownPersonRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DatabaseModule {

    @Binds
    @Singleton
    abstract fun bindPersonRepository(impl: PersonRepositoryImpl): PersonRepository

    @Binds
    @Singleton
    abstract fun bindFaceEmbeddingRepository(impl: FaceEmbeddingRepositoryImpl): FaceEmbeddingRepository

    @Binds
    @Singleton
    abstract fun bindMemoryRepository(impl: MemoryRepositoryImpl): MemoryRepository

    @Binds
    @Singleton
    abstract fun bindReminderRepository(impl: ReminderRepositoryImpl): ReminderRepository

    @Binds
    @Singleton
    abstract fun bindUnknownPersonRepository(impl: UnknownPersonRepositoryImpl): UnknownPersonRepository

    @Binds
    @Singleton
    abstract fun bindQuestionLogRepository(impl: QuestionLogRepositoryImpl): QuestionLogRepository

    @Binds
    @Singleton
    abstract fun bindPairConfigRepository(impl: PairConfigRepositoryImpl): PairConfigRepository

    companion object {

        @Provides
        @Singleton
        fun provideDatabase(@ApplicationContext context: Context): MemoryAssistantDatabase =
            Room.databaseBuilder(
                context,
                MemoryAssistantDatabase::class.java,
                Constants.DATABASE_NAME
            ).build()

        @Provides
        fun providePersonDao(database: MemoryAssistantDatabase): PersonDao =
            database.personDao()

        @Provides
        fun provideFaceEmbeddingDao(database: MemoryAssistantDatabase): FaceEmbeddingDao =
            database.faceEmbeddingDao()

        @Provides
        fun provideMemoryDao(database: MemoryAssistantDatabase): MemoryDao =
            database.memoryDao()

        @Provides
        fun provideReminderDao(database: MemoryAssistantDatabase): ReminderDao =
            database.reminderDao()

        @Provides
        fun provideUnknownPersonDao(database: MemoryAssistantDatabase): UnknownPersonDao =
            database.unknownPersonDao()

        @Provides
        fun provideQuestionLogDao(database: MemoryAssistantDatabase): QuestionLogDao =
            database.questionLogDao()

        @Provides
        fun providePairConfigDao(database: MemoryAssistantDatabase): PairConfigDao =
            database.pairConfigDao()
    }
}
