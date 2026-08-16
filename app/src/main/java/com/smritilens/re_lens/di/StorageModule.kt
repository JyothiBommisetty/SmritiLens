package com.smritilens.re_lens.di

import com.smritilens.re_lens.core.security.ImageCipher
import com.smritilens.re_lens.core.storage.FileStorageManager
import com.smritilens.re_lens.data.local.security.KeystoreImageCipher
import com.smritilens.re_lens.data.local.storage.FileStorageManagerImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Hilt wiring for file lifecycle ownership and at-rest image encryption. */
@Module
@InstallIn(SingletonComponent::class)
abstract class StorageModule {

    @Binds
    @Singleton
    abstract fun bindFileStorageManager(
        impl: FileStorageManagerImpl
    ): FileStorageManager

    @Binds
    @Singleton
    abstract fun bindImageCipher(
        impl: KeystoreImageCipher
    ): ImageCipher
}
