package com.smritilens.re_lens.di

import com.smritilens.re_lens.feature.camera.CameraController
import com.smritilens.re_lens.feature.camera.CameraControllerImpl
import com.smritilens.re_lens.feature.camera.FaceDetectionEngine
import com.smritilens.re_lens.feature.camera.MLKitFaceDetectionEngine
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class CameraModule {

    @Binds
    @Singleton
    abstract fun bindCameraController(impl: CameraControllerImpl): CameraController

    @Binds
    abstract fun bindFaceDetectionEngine(impl: MLKitFaceDetectionEngine): FaceDetectionEngine
}
