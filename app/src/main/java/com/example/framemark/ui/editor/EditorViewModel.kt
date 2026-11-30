package com.example.framemark.ui.editor

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.framemark.data.repository.ImageRepository
import com.example.framemark.data.repository.LocationResolver
import com.example.framemark.data.repository.UserPreferencesRepository
import com.example.framemark.di.AppContainer
import com.example.framemark.domain.model.PhotoExifData
import com.example.framemark.domain.model.WatermarkConfig
import com.example.framemark.domain.usecase.ParseExifUseCase
import com.example.framemark.domain.usecase.RenderWatermarkUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class EditorUiState(
    val photoUri: Uri? = null,
    val exif: PhotoExifData? = null,
    val imageWidth: Int = 0,
    val imageHeight: Int = 0,
    val backdropBitmap: Bitmap? = null,
    val config: WatermarkConfig = WatermarkConfig(),
    val isParsing: Boolean = false,
    val isResolvingLocation: Boolean = false,
    val isExporting: Boolean = false,
    val notice: String? = null,
    val noticeToken: Long = 0,
) {
    val canExport: Boolean
        get() = photoUri != null && imageWidth > 0 && imageHeight > 0 && !isParsing && !isExporting

    val hasPhoto: Boolean
        get() = photoUri != null
}

sealed interface EditorEvent {
    data class PhotoPicked(val uri: Uri) : EditorEvent
    data class ConfigChanged(val config: WatermarkConfig) : EditorEvent
    data object Export : EditorEvent
    data object ClearPhoto : EditorEvent
    data object NoticeConsumed : EditorEvent
}

class EditorViewModel(
    private val parseExif: ParseExifUseCase,
    private val renderWatermark: RenderWatermarkUseCase,
    private val imageRepository: ImageRepository,
    private val locationResolver: LocationResolver,
    private val userPreferences: UserPreferencesRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        EditorUiState(
            config = run {
                val saved = userPreferences.loadSignature()
                WatermarkConfig(
                    signature = saved.signature,
                    showSignature = saved.showSignature,
                )
            },
        ),
    )
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private var loadGeneration = 0
    private var locationEditedForCurrentPhoto = false

    fun onEvent(event: EditorEvent) {
        when (event) {
            is EditorEvent.PhotoPicked -> {
                if (_uiState.value.isExporting) return
                load(event.uri)
            }
            is EditorEvent.ConfigChanged -> {
                val previous = _uiState.value.config
                if (event.config.location != previous.location) {
                    locationEditedForCurrentPhoto = true
                }
                if (event.config.signature != previous.signature ||
                    event.config.showSignature != previous.showSignature
                ) {
                    userPreferences.saveSignature(
                        signature = event.config.signature,
                        showSignature = event.config.showSignature,
                    )
                }
                _uiState.update { it.copy(config = event.config) }
            }
            EditorEvent.Export -> export()
            EditorEvent.ClearPhoto -> clear()
            EditorEvent.NoticeConsumed -> _uiState.update { it.copy(notice = null) }
        }
    }

    private fun load(uri: Uri) {
        val generation = ++loadGeneration
        locationEditedForCurrentPhoto = false
        _uiState.update {
            it.copy(
                photoUri = uri,
                exif = null,
                imageWidth = 0,
                imageHeight = 0,
                backdropBitmap = null,
                isParsing = true,
                isResolvingLocation = false,
            )
        }
        viewModelScope.launch {
            try {
                val localUri = withContext(Dispatchers.IO) { imageRepository.cachePhoto(uri) }
                val exif = withContext(Dispatchers.IO) { parseExif(localUri) }
                val size = withContext(Dispatchers.IO) { imageRepository.orientedSize(localUri) }
                val backdrop = withContext(Dispatchers.IO) { imageRepository.createPreviewBackdrop(localUri) }
                val shouldResolveGps = exif.latitude != null && exif.longitude != null
                _uiState.update { state ->
                    if (generation != loadGeneration) {
                        state
                    } else {
                        state.copy(
                            isParsing = false,
                            isResolvingLocation = shouldResolveGps,
                            photoUri = localUri,
                            exif = exif,
                            imageWidth = size.first,
                            imageHeight = size.second,
                            backdropBitmap = backdrop,
                        )
                    }
                }
                if (shouldResolveGps && generation == loadGeneration) {
                    resolveLocation(generation, exif.latitude!!, exif.longitude!!)
                }
            } catch (thrown: Throwable) {
                if (thrown is CancellationException) throw thrown
                _uiState.update { state ->
                    if (generation != loadGeneration) {
                        state
                    } else {
                        state.copy(
                            isParsing = false,
                            isResolvingLocation = false,
                            photoUri = null,
                            exif = null,
                            imageWidth = 0,
                            imageHeight = 0,
                            backdropBitmap = null,
                            notice = thrown.userNotice("无法读取这张照片"),
                            noticeToken = state.noticeToken + 1,
                        )
                    }
                }
            }
        }
    }

    private fun resolveLocation(generation: Int, latitude: Double, longitude: Double) {
        viewModelScope.launch {
            val place = locationResolver.resolvePlace(latitude, longitude)
            _uiState.update { state ->
                if (generation != loadGeneration) {
                    state
                } else {
                    val updatedExif = state.exif?.copy(location = place)
                    val updatedConfig = if (place != null && !locationEditedForCurrentPhoto) {
                        state.config.copy(location = place)
                    } else {
                        state.config
                    }
                    state.copy(
                        isResolvingLocation = false,
                        exif = updatedExif,
                        config = updatedConfig,
                    )
                }
            }
        }
    }

    private fun export() {
        val current = _uiState.value
        val uri = current.photoUri ?: return
        if (!current.canExport) return
        val exif = current.exif ?: PhotoExifData.Empty
        val config = current.config
        _uiState.update { it.copy(isExporting = true) }
        viewModelScope.launch {
            var decoded: Bitmap? = null
            var framed: Bitmap? = null
            try {
                val source = withContext(Dispatchers.IO) { imageRepository.decodeForExport(uri) }
                decoded = source
                val rendered = withContext(Dispatchers.Default) {
                    renderWatermark.render(source, exif, config)
                }
                framed = rendered
                if (rendered !== source) {
                    source.recycle()
                    decoded = null
                }
                withContext(Dispatchers.IO) { imageRepository.saveJpeg(rendered, exif) }
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        notice = "已保存到相册 Pictures/FrameMark",
                        noticeToken = it.noticeToken + 1,
                    )
                }
            } catch (thrown: Throwable) {
                if (thrown is CancellationException) throw thrown
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        notice = thrown.userNotice("导出失败，请重试"),
                        noticeToken = it.noticeToken + 1,
                    )
                }
            } finally {
                decoded?.takeUnless { it.isRecycled }?.recycle()
                framed?.takeUnless { it.isRecycled }?.recycle()
            }
        }
    }

    private fun clear() {
        if (_uiState.value.isExporting) return
        loadGeneration++
        locationEditedForCurrentPhoto = false
        val uri = _uiState.value.photoUri
        _uiState.update {
            it.copy(
                photoUri = null,
                exif = null,
                imageWidth = 0,
                imageHeight = 0,
                backdropBitmap = null,
                isParsing = false,
                isResolvingLocation = false,
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            imageRepository.deleteIfCached(uri)
        }
    }

    private fun Throwable.userNotice(fallback: String): String {
        return when (this) {
            is OutOfMemoryError -> "图片过大，内存不足"
            else -> message?.takeIf { it.isNotBlank() }?.take(80) ?: fallback
        }
    }
}

class EditorViewModelFactory(
    private val container: AppContainer,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(EditorViewModel::class.java)) {
            return EditorViewModel(
                parseExif = container.parseExifUseCase,
                renderWatermark = container.renderWatermarkUseCase,
                imageRepository = container.imageRepository,
                locationResolver = container.locationResolver,
                userPreferences = container.userPreferencesRepository,
            ) as T
        }
        error("Unknown ViewModel: ${modelClass.name}")
    }
}
