package com.smritilens.re_lens.di

import com.smritilens.re_lens.core.storage.FileStorageManager
import com.smritilens.re_lens.data.local.storage.FileStorageManagerImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Hilt wiring for file lifecycle ownership. */
@Module
@InstallIn(SingletonComponent::class)
abstract class StorageModule {

    @Binds
    @Singleton
    abstract fun bindFileStorageManager(
        impl: FileStorageManagerImpl
    ): FileStorageManager
}
