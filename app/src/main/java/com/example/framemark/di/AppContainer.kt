package com.example.framemark.di

import android.content.Context
import com.example.framemark.data.repository.ImageRepository
import com.example.framemark.domain.usecase.ParseExifUseCase
import com.example.framemark.domain.usecase.RenderWatermarkUseCase

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val imageRepository: ImageRepository = ImageRepository(appContext)
    val parseExifUseCase: ParseExifUseCase = ParseExifUseCase(appContext)
    val renderWatermarkUseCase: RenderWatermarkUseCase = RenderWatermarkUseCase()
}
