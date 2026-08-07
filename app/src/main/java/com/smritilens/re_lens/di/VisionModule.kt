package com.smritilens.re_lens.di

import com.smritilens.re_lens.core.vision.FaceCropper
import com.smritilens.re_lens.core.vision.FaceCropperImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class VisionModule {

    @Binds
    abstract fun bindFaceCropper(impl: FaceCropperImpl): FaceCropper
}
