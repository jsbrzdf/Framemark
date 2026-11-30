package com.example.framemark.ui.editor.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.framemark.domain.model.BrandLogoSelection
import com.example.framemark.domain.model.CameraBrandMatcher
import com.example.framemark.domain.model.FrameLayout
import com.example.framemark.domain.model.FramePalette
import com.example.framemark.domain.model.FrameStyle
import com.example.framemark.domain.model.PhotoExifData
import com.example.framemark.domain.model.WatermarkConfig
import kotlin.math.roundToInt

@Composable
fun ControlPanel(
    exif: PhotoExifData?,
    config: WatermarkConfig,
    isResolvingLocation: Boolean = false,
    hasLocationPermission: Boolean = true,
    onRequestLocationPermission: () -> Unit = {},
    onConfigChange: (WatermarkConfig) -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = config.style
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Text(
            text = "读取结果",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = summary(exif, config),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        SectionLabel("边框")
        FrameStyleRow(
            selected = style,
            onSelect = { chosen ->
                onConfigChange(
                    config.copy(
                        style = chosen,
                        frameRatio = chosen.suggestedRatio,
                    ),
                )
            },
        )
        Spacer(Modifier.height(12.dp))
        LabeledSlider(
            label = "边框比例",
            valueLabel = "${(config.frameRatio.coerceIn(style.minRatio, style.maxRatio) * 100).roundToInt()}%",
            value = config.frameRatio.coerceIn(style.minRatio, style.maxRatio),
            valueRange = style.minRatio..style.maxRatio,
            onValueChange = { onConfigChange(config.copy(frameRatio = it)) },
        )
        if (style.showsMetadata) {
            LabeledSlider(
                label = "字号",
                valueLabel = "${(config.textScale * 100).roundToInt()}%",
                value = config.textScale.coerceIn(FrameLayout.MIN_TEXT_SCALE, FrameLayout.MAX_TEXT_SCALE),
                valueRange = FrameLayout.MIN_TEXT_SCALE..FrameLayout.MAX_TEXT_SCALE,
                onValueChange = { onConfigChange(config.copy(textScale = it)) },
            )
        }
        SectionLabel(if (style == FrameStyle.Atmosphere) "氛围色调" else "配色")
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            FramePalette.entries.forEach { palette ->
                PaletteDot(
                    palette = palette,
                    selected = config.palette == palette,
                    onClick = { onConfigChange(config.copy(palette = palette)) },
                )
            }
        }
        if (style.showsMetadata) {
            SectionLabel("品牌 Logo")
            BrandLogoSection(
                exif = exif,
                config = config,
                onConfigChange = onConfigChange,
            )
            SectionLabel("签名与地点")
            SignatureAndLocationSection(
                exif = exif,
                config = config,
                isResolvingLocation = isResolvingLocation,
                hasLocationPermission = hasLocationPermission,
                onRequestLocationPermission = onRequestLocationPermission,
                onConfigChange = onConfigChange,
            )
            SectionLabel("信息")
            toggles(config).forEach { toggle ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = toggle.label,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = toggle.checked,
                        onCheckedChange = { checked -> onConfigChange(toggle.update(config, checked)) },
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun FrameStyleRow(
    selected: FrameStyle,
    onSelect: (FrameStyle) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FrameStyle.entries.forEach { style ->
            val active = style == selected
            val shape = RoundedCornerShape(999.dp)
            Box(
                modifier = Modifier
                    .clip(shape)
                    .background(
                        if (active) MaterialTheme.colorScheme.secondary else Color.Transparent,
                    )
                    .border(
                        width = 1.dp,
                        color = if (active) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.outline
                        },
                        shape = shape,
                    )
                    .clickable(onClickLabel = style.label, onClick = { onSelect(style) })
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = style.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (active) {
                        MaterialTheme.colorScheme.onSecondary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Spacer(Modifier.height(4.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(
            text = valueLabel,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        colors = sliderColors(),
    )
}

@Composable
private fun sliderColors() = SliderDefaults.colors(
    thumbColor = MaterialTheme.colorScheme.secondary,
    activeTrackColor = MaterialTheme.colorScheme.primary,
    inactiveTrackColor = MaterialTheme.colorScheme.outline,
)

@Composable
private fun SectionLabel(text: String) {
    Spacer(Modifier.height(16.dp))
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(8.dp))
    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun PaletteDot(
    palette: FramePalette,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        BoxDot(
            color = Color(palette.background),
            selected = selected,
            onClick = onClick,
            label = palette.label,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = palette.label,
            style = MaterialTheme.typography.bodySmall,
            color = if (selected) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

@Composable
private fun BoxDot(
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
) {
    val ring = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    Spacer(
        modifier = Modifier
            .size(if (selected) 34.dp else 30.dp)
            .clip(CircleShape)
            .background(color)
            .border(width = if (selected) 2.dp else 1.dp, color = ring, shape = CircleShape)
            .clickable(onClickLabel = label, onClick = onClick),
    )
}

@Composable
private fun BrandLogoSection(
    exif: PhotoExifData?,
    config: WatermarkConfig,
    onConfigChange: (WatermarkConfig) -> Unit,
) {
    val detected = CameraBrandMatcher.detect(exif)
    val subtitle = when {
        !config.showLogo -> "已隐藏品牌 Logo"
        config.brandLogo != BrandLogoSelection.Auto -> "手动指定：${config.brandLogo.label}"
        detected != null -> "已自动识别：${detected.label}"
        exif != null -> "未识别到支持品牌，可手动选择"
        else -> "支持自动识别 LUMIX / 三星 / 小米"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "显示品牌标识",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Switch(
            checked = config.showLogo,
            onCheckedChange = { checked -> onConfigChange(config.copy(showLogo = checked)) },
        )
    }
    if (config.showLogo) {
        Spacer(Modifier.height(10.dp))
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            BrandLogoSelection.entries.forEachIndexed { index, option ->
                SegmentedButton(
                    selected = config.brandLogo == option,
                    onClick = { onConfigChange(config.copy(brandLogo = option)) },
                    shape = SegmentedButtonDefaults.itemShape(index, BrandLogoSelection.entries.size),
                    icon = {},
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.secondary,
                        activeContentColor = MaterialTheme.colorScheme.onSecondary,
                        inactiveContainerColor = Color.Transparent,
                        inactiveContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    label = {
                        Text(
                            text = option.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun SignatureAndLocationSection(
    exif: PhotoExifData?,
    config: WatermarkConfig,
    isResolvingLocation: Boolean,
    hasLocationPermission: Boolean,
    onRequestLocationPermission: () -> Unit,
    onConfigChange: (WatermarkConfig) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        cursorColor = MaterialTheme.colorScheme.primary,
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "自定义签名",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (config.showSignature) "纯文字显示，自动本地记住" else "已隐藏签名",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Switch(
            checked = config.showSignature,
            onCheckedChange = { checked -> onConfigChange(config.copy(showSignature = checked)) },
        )
    }
    if (config.showSignature) {
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = config.signature,
            onValueChange = { value ->
                if (value.length <= 40) onConfigChange(config.copy(signature = value))
            },
            placeholder = {
                Text(
                    text = "输入签名，如昵称或署名",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium,
            shape = RoundedCornerShape(10.dp),
            colors = textFieldColors,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            trailingIcon = if (config.signature.isNotEmpty()) {
                {
                    TextButton(onClick = { onConfigChange(config.copy(signature = "")) }) {
                        Text("清空", style = MaterialTheme.typography.labelSmall)
                    }
                }
            } else {
                null
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }

    Spacer(Modifier.height(12.dp))
    val gpsPlace = exif?.location
    val gpsCoords = exif?.coordinatesLabel
    val locationSubtitle = when {
        !config.showLocation -> "已隐藏地点"
        isResolvingLocation -> "正在根据 GPS 解析拍摄地点…"
        gpsPlace != null -> "已识别 GPS：$gpsPlace（可手动修改）"
        gpsCoords != null -> "读取到 GPS（$gpsCoords），可手动输入地名"
        !hasLocationPermission -> "未授权媒体位置权限，系统已屏蔽照片 GPS"
        exif != null -> "照片无 GPS，可手动输入地点"
        else -> "自动尝试读取 GPS，也可手动输入"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "拍摄地点",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = locationSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Switch(
            checked = config.showLocation,
            onCheckedChange = { checked -> onConfigChange(config.copy(showLocation = checked)) },
        )
    }
    if (config.showLocation) {
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = config.location,
            onValueChange = { value ->
                if (value.length <= 40) onConfigChange(config.copy(location = value))
            },
            placeholder = {
                Text(
                    text = "输入地点，如 杭州 / Tokyo",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium,
            shape = RoundedCornerShape(10.dp),
            colors = textFieldColors,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            trailingIcon = if (config.location.isNotEmpty()) {
                {
                    TextButton(onClick = { onConfigChange(config.copy(location = "")) }) {
                        Text("清空", style = MaterialTheme.typography.labelSmall)
                    }
                }
            } else {
                null
            },
            modifier = Modifier.fillMaxWidth(),
        )
        if (!hasLocationPermission) {
            Spacer(Modifier.height(8.dp))
            val chipShape = RoundedCornerShape(999.dp)
            Box(
                modifier = Modifier
                    .clip(chipShape)
                    .border(1.dp, MaterialTheme.colorScheme.primary, chipShape)
                    .clickable(onClick = onRequestLocationPermission)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "授权读取原图 GPS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        val quickFillValue = when {
            gpsPlace != null && config.location.trim() != gpsPlace -> gpsPlace
            gpsPlace == null && gpsCoords != null && config.location.trim() != gpsCoords -> gpsCoords
            else -> null
        }
        val quickFillLabel = when {
            gpsPlace != null && config.location.trim() != gpsPlace -> "填入 GPS：$gpsPlace"
            gpsPlace == null && gpsCoords != null && config.location.trim() != gpsCoords -> "填入坐标：$gpsCoords"
            else -> null
        }
        if (quickFillValue != null && quickFillLabel != null) {
            Spacer(Modifier.height(8.dp))
            val chipShape = RoundedCornerShape(999.dp)
            Box(
                modifier = Modifier
                    .clip(chipShape)
                    .border(1.dp, MaterialTheme.colorScheme.outline, chipShape)
                    .clickable { onConfigChange(config.copy(location = quickFillValue)) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = quickFillLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

private data class ToggleSpec(
    val label: String,
    val checked: Boolean,
    val update: (WatermarkConfig, Boolean) -> WatermarkConfig,
)

private fun toggles(config: WatermarkConfig): List<ToggleSpec> = listOf(
    ToggleSpec("相机型号", config.showCamera) { current, checked -> current.copy(showCamera = checked) },
    ToggleSpec("镜头型号", config.showLens) { current, checked -> current.copy(showLens = checked) },
    ToggleSpec("焦距", config.showFocalLength) { current, checked -> current.copy(showFocalLength = checked) },
    ToggleSpec("35mm 等效焦距", config.prefer35mm) { current, checked -> current.copy(prefer35mm = checked) },
    ToggleSpec("光圈", config.showAperture) { current, checked -> current.copy(showAperture = checked) },
    ToggleSpec("快门", config.showShutter) { current, checked -> current.copy(showShutter = checked) },
    ToggleSpec("ISO", config.showIso) { current, checked -> current.copy(showIso = checked) },
    ToggleSpec("拍摄日期", config.showDate) { current, checked -> current.copy(showDate = checked) },
)

private fun summary(exif: PhotoExifData?, config: WatermarkConfig): String {
    if (!config.style.showsMetadata) return "极简纯色等宽边框，不显示照片信息与品牌 Logo"
    if (exif == null) return "选择照片后，这里会显示读到的拍摄参数"
    val parts = buildList {
        if (config.showCamera) exif.cameraLabel?.let(::add)
        if (config.showLens) exif.lens?.let(::add)
        exif.exposureLine(config, separator = " · ").takeIf { it.isNotBlank() }?.let(::add)
        if (config.showDate) exif.capturedAt?.let(::add)
        config.activeLocation?.let(::add)
        config.activeSignature?.let(::add)
    }
    return parts.joinToString(" · ").ifBlank { "这张照片没有可用的 EXIF，仍会生成边框" }
}
