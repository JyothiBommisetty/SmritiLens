package com.smritilens.re_lens.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.smritilens.re_lens.core.common.Constants
import com.smritilens.re_lens.data.local.dao.FaceCaptureDao
import com.smritilens.re_lens.data.local.dao.FaceEmbeddingDao
import com.smritilens.re_lens.data.local.dao.MemoryDao
import com.smritilens.re_lens.data.local.dao.PairConfigDao
import com.smritilens.re_lens.data.local.dao.PersonDao
import com.smritilens.re_lens.data.local.dao.QuestionLogDao
import com.smritilens.re_lens.data.local.dao.ReminderDao
import com.smritilens.re_lens.data.local.dao.UnknownPersonDao
import com.smritilens.re_lens.data.local.database.DatabaseEncryptionMigrator
import com.smritilens.re_lens.data.local.database.MemoryAssistantDatabase
import com.smritilens.re_lens.data.local.security.DatabaseKeyManager
import com.smritilens.re_lens.data.repository.FaceCaptureRepositoryImpl
import com.smritilens.re_lens.data.repository.FaceEmbeddingRepositoryImpl
import com.smritilens.re_lens.data.repository.MemoryRepositoryImpl
import com.smritilens.re_lens.data.repository.PairConfigRepositoryImpl
import com.smritilens.re_lens.data.repository.PersonRepositoryImpl
import com.smritilens.re_lens.data.repository.QuestionLogRepositoryImpl
import com.smritilens.re_lens.data.repository.ReminderRepositoryImpl
import com.smritilens.re_lens.data.repository.UnknownPersonRepositoryImpl
import com.smritilens.re_lens.domain.repository.FaceCaptureRepository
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
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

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
    abstract fun bindFaceCaptureRepository(impl: FaceCaptureRepositoryImpl): FaceCaptureRepository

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
        fun provideDatabaseKeyManager(@ApplicationContext context: Context): DatabaseKeyManager =
            DatabaseKeyManager(context)

        @Provides
        @Singleton
        fun provideDatabaseEncryptionMigrator(
            @ApplicationContext context: Context
        ): DatabaseEncryptionMigrator = DatabaseEncryptionMigrator(context)

        @Provides
        @Singleton
        fun provideDatabase(
            @ApplicationContext context: Context,
            keyManager: DatabaseKeyManager,
            encryptionMigrator: DatabaseEncryptionMigrator
        ): MemoryAssistantDatabase {
            val passphrase = keyManager.passphraseBytes()
            encryptionMigrator.runIfNeeded(passphrase)
            return Room.databaseBuilder(
                context,
                MemoryAssistantDatabase::class.java,
                Constants.DATABASE_NAME
            )
                .openHelperFactory(SupportOpenHelperFactory(passphrase))
                .addMigrations(MIGRATION_1_2)
                .build()
        }

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `face_captures` (
                        `captureId` TEXT NOT NULL,
                        `personId` TEXT NOT NULL,
                        `captureAngle` TEXT NOT NULL,
                        `imagePath` TEXT NOT NULL,
                        `createdAt` TEXT NOT NULL,
                        PRIMARY KEY(`captureId`),
                        FOREIGN KEY(`personId`) REFERENCES `people`(`personId`)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_face_captures_personId` " +
                        "ON `face_captures` (`personId`)"
                )
            }
        }

        @Provides
        fun provideFaceCaptureDao(database: MemoryAssistantDatabase): FaceCaptureDao =
            database.faceCaptureDao()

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
