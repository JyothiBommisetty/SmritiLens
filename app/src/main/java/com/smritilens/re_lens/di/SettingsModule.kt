package com.smritilens.re_lens.di

import com.smritilens.re_lens.core.settings.AppPreferences
import com.smritilens.re_lens.data.local.settings.DataStorePreferences
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SettingsModule {

    @Binds
    @Singleton
    abstract fun bindAppPreferences(impl: DataStorePreferences): AppPreferences
}
