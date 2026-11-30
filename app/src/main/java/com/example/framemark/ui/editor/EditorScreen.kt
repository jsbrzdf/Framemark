package com.example.framemark.ui.editor

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.framemark.domain.model.FrameLayout
import com.example.framemark.domain.model.PhotoExifData
import com.example.framemark.domain.model.WatermarkConfig
import com.example.framemark.ui.common.LoadingOverlay
import com.example.framemark.ui.editor.components.ControlPanel
import com.example.framemark.ui.editor.components.WatermarkPreview
import com.example.framemark.ui.theme.FramemarkTheme
import com.example.framemark.ui.theme.Signal

@Composable
fun EditorRoute(viewModel: EditorViewModel) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var hasMediaLocationPermission by remember {
        mutableStateOf(context.hasMediaLocationPermissions())
    }
    var promptedForPicker by remember { mutableStateOf(false) }
    var launchPickerAfterPermission by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.onEvent(EditorEvent.PhotoPicked(uri))
    }
    val openPicker = {
        picker.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        hasMediaLocationPermission = context.hasMediaLocationPermissions()
        if (launchPickerAfterPermission) {
            launchPickerAfterPermission = false
            openPicker()
        }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.noticeToken) {
        val message = state.notice ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.onEvent(EditorEvent.NoticeConsumed)
    }
    EditorScreen(
        state = state,
        snackbarHostState = snackbarHostState,
        hasLocationPermission = hasMediaLocationPermission,
        onPick = {
            if (!hasMediaLocationPermission && !promptedForPicker) {
                promptedForPicker = true
                launchPickerAfterPermission = true
                permissionLauncher.launch(mediaLocationPermissions())
            } else {
                openPicker()
            }
        },
        onRequestLocationPermission = {
            launchPickerAfterPermission = false
            permissionLauncher.launch(mediaLocationPermissions())
        },
        onEvent = viewModel::onEvent,
    )
}

private fun mediaLocationPermissions(): Array<String> {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.ACCESS_MEDIA_LOCATION,
        )
    } else {
        arrayOf(
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.ACCESS_MEDIA_LOCATION,
        )
    }
}

private fun Context.hasMediaLocationPermissions(): Boolean {
    return mediaLocationPermissions().all { permission ->
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
    }
}

@Composable
fun EditorScreen(
    state: EditorUiState,
    snackbarHostState: SnackbarHostState,
    hasLocationPermission: Boolean = true,
    onPick: () -> Unit,
    onRequestLocationPermission: () -> Unit = {},
    onEvent: (EditorEvent) -> Unit,
) {
    val ready = state.photoUri != null && state.imageWidth > 0 && state.imageHeight > 0
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(Modifier.fillMaxSize()) {
            TopBar(
                canExport = state.canExport,
                canClear = state.hasPhoto && !state.isExporting && !state.isParsing,
                onPick = onPick,
                onExport = { onEvent(EditorEvent.Export) },
                onClear = { onEvent(EditorEvent.ClearPhoto) },
                modifier = Modifier.windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
                    ),
                ),
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
            ) {
                if (ready) {
                    PreviewFrame(
                        state = state,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else if (!state.isParsing) {
                    EmptyState(
                        onPick = onPick,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding(),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                shadowElevation = 12.dp,
            ) {
                ControlPanel(
                    exif = state.exif,
                    config = state.config,
                    isResolvingLocation = state.isResolvingLocation,
                    hasLocationPermission = hasLocationPermission,
                    onRequestLocationPermission = onRequestLocationPermission,
                    onConfigChange = { onEvent(EditorEvent.ConfigChanged(it)) },
                    modifier = Modifier
                        .heightIn(max = 390.dp)
                        .windowInsetsPadding(
                            WindowInsets.navigationBars.only(
                                WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal,
                            ),
                        ),
                )
            }
        }
        LoadingOverlay(
            visible = state.isParsing || state.isExporting,
            message = if (state.isExporting) "正在按原图像素导出…" else "正在读取拍摄参数…",
        )
    }
}

@Composable
private fun TopBar(
    canExport: Boolean,
    canClear: Boolean,
    onPick: () -> Unit,
    onExport: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(8.dp)
                        .background(Signal),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "FRAME MARK",
                    style = MaterialTheme.typography.labelSmall,
                    color = Signal,
                )
            }
            Text(
                text = "摄影边框",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        if (canClear) {
            TextButton(onClick = onClear) {
                Text("清除")
            }
        }
        TextButton(onClick = onPick) {
            Text("选图")
        }
        Spacer(Modifier.width(4.dp))
        Button(
            onClick = onExport,
            enabled = canExport,
        ) {
            Text("保存")
        }
    }
}

@Composable
private fun PreviewFrame(
    state: EditorUiState,
    modifier: Modifier = Modifier,
) {
    val uri = state.photoUri ?: return
    BoxWithConstraints(
        modifier = modifier.padding(horizontal = 24.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        val metrics = FrameLayout.measure(state.imageWidth, state.imageHeight, state.config)
        val aspect = metrics.canvasWidth.toFloat() / metrics.canvasHeight.toFloat()
        val fittedWidth = maxHeight * aspect
        val width = if (fittedWidth < maxWidth) fittedWidth else maxWidth
        WatermarkPreview(
            uri = uri,
            imageWidth = state.imageWidth,
            imageHeight = state.imageHeight,
            exif = state.exif ?: PhotoExifData.Empty,
            config = state.config,
            backdropBitmap = state.backdropBitmap,
            modifier = Modifier
                .width(width)
                .shadow(18.dp, RectangleShape, clip = false),
        )
    }
}

@Composable
private fun EmptyState(
    onPick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.padding(24.dp), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outline,
                    shape = RoundedCornerShape(8.dp),
                )
                .clickable(onClick = onPick)
                .padding(horizontal = 28.dp, vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "选择一张照片",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "自动读取相机、镜头、焦距、光圈、快门、ISO 和拍摄时间，在底部或四周生成可导出的摄影边框。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun EditorScreenPreview() {
    FramemarkTheme {
        EditorScreen(
            state = EditorUiState(config = WatermarkConfig()),
            snackbarHostState = SnackbarHostState(),
            onPick = {},
            onEvent = {},
        )
    }
}
