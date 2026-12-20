package app.securify.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurCircular
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dock
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.material3.FilledTonalToggleButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import app.securify.R
import app.securify.core.ColorStyle
import app.securify.core.NavBarLabels
import app.securify.core.NavBarLayout
import app.securify.core.NavBarStyle
import app.securify.core.Store
import app.securify.core.ThemeMode
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WallpaperStudioScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val prefs = Store.state.collectAsState().value.prefs
    val loaded by WallpaperStore.loaded.collectAsState()
    val hasWallpaper = prefs.wallpaperEnabled && loaded.bitmap != null

    var tab by rememberSaveable { mutableIntStateOf(0) } // 0 = Wallpaper, 1 = Colors, 2 = Navbar
    var controlsVisible by rememberSaveable { mutableStateOf(true) }
    var picking by remember { mutableStateOf(false) }
    var sampleSwitch by remember { mutableStateOf(true) }
    var previewNavIndex by remember { mutableIntStateOf(0) }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }

    var scale by remember(prefs.wallpaperPath, prefs.wallpaperScale) { mutableFloatStateOf(prefs.wallpaperScale) }
    var offsetX by remember(prefs.wallpaperPath, prefs.wallpaperOffsetX) { mutableFloatStateOf(prefs.wallpaperOffsetX) }
    var offsetY by remember(prefs.wallpaperPath, prefs.wallpaperOffsetY) { mutableFloatStateOf(prefs.wallpaperOffsetY) }
    var wallpaperBlur by remember(prefs.wallpaperBlur) { mutableFloatStateOf(prefs.wallpaperBlur) }
    var dim by remember(prefs.wallpaperDim) { mutableFloatStateOf(prefs.wallpaperDim) }
    var blurDp by remember(prefs.containerBlur) { mutableFloatStateOf(prefs.containerBlur) }
    var containerAlpha by remember(prefs.containerAlpha) { mutableFloatStateOf(prefs.containerAlpha) }

    fun pushLive() {
        WallpaperStore.liveOverride.value = LiveAppearanceOverride(
            scale = scale,
            offsetX = offsetX,
            offsetY = offsetY,
            wallpaperBlurDp = wallpaperBlur,
            dim = dim,
            blurDp = blurDp,
            containerAlpha = containerAlpha,
        )
    }

    fun persistLive() {
        Store.prefs {
            it.copy(
                wallpaperScale = scale.coerceIn(1f, 4f),
                wallpaperOffsetX = offsetX.coerceIn(-1.5f, 1.5f),
                wallpaperOffsetY = offsetY.coerceIn(-1.5f, 1.5f),
                wallpaperBlur = wallpaperBlur.coerceIn(0f, 36f),
                wallpaperDim = dim.coerceIn(0f, 0.75f),
                containerBlur = blurDp.coerceIn(0f, 36f),
                containerAlpha = containerAlpha.coerceIn(0.12f, 1f),
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            persistLive()
            WallpaperStore.liveOverride.value = null
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            picking = true
            val saved = WallpaperStore.importFromUri(ctx, uri, prefs.wallpaperPath)
            picking = false
            if (saved != null) {
                scale = 1f
                offsetX = 0f
                offsetY = 0f
                WallpaperStore.liveOverride.value = null
                Store.prefs {
                    it.copy(
                        wallpaperEnabled = true,
                        wallpaperPath = saved,
                        wallpaperScale = 1f,
                        wallpaperOffsetX = 0f,
                        wallpaperOffsetY = 0f,
                    )
                }
            } else {
                Toast.makeText(ctx, R.string.wallpaper_load_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val openPicker = {
        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    val c = MaterialTheme.colorScheme

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { canvasSize = it }
            .pointerInput(hasWallpaper, loaded.bitmap) {
                val bmp = loaded.bitmap
                if (!hasWallpaper || bmp == null) return@pointerInput
                detectTransformGestures { centroid, pan, zoom, _ ->
                    val w = canvasSize.width.coerceAtLeast(1).toFloat()
                    val h = canvasSize.height.coerceAtLeast(1).toFloat()
                    val oldScale = scale.coerceIn(1f, 4f)
                    val newScale = (oldScale * zoom).coerceIn(1f, 4f)
                    val scaleRatio = newScale / oldScale
                    val metrics = computeWallpaperMetrics(w, h, bmp.width, bmp.height, newScale)
                    val oldTx = offsetX * w
                    val oldTy = offsetY * h
                    val focusX = centroid.x - w * 0.5f
                    val focusY = centroid.y - h * 0.5f
                    val newTx = ((oldTx - focusX) * scaleRatio + focusX + pan.x).coerceIn(-metrics.maxTxPx, metrics.maxTxPx)
                    val newTy = ((oldTy - focusY) * scaleRatio + focusY + pan.y).coerceIn(-metrics.maxTyPx, metrics.maxTyPx)
                    scale = newScale
                    offsetX = (newTx / w).coerceIn(-1.5f, 1.5f)
                    offsetY = (newTy / h).coerceIn(-1.5f, 1.5f)
                    pushLive()
                }
            },
    ) {
        // Top floating bar over the live wallpaper canvas
        Row(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                Modifier
                    .glassSurface(CircleShape, c.surfaceContainerHigh, alphaMultiplier = 1.05f)
                    .clickable(onClick = {
                        persistLive()
                        onBack()
                    })
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.close), Modifier.size(20.dp), tint = c.onSurface)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.appearance), style = MaterialTheme.typography.titleMedium, color = c.onSurface)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (hasWallpaper && (scale != 1f || offsetX != 0f || offsetY != 0f)) {
                    FilledTonalIconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            scale = 1f
                            offsetX = 0f
                            offsetY = 0f
                            pushLive()
                            persistLive()
                        },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = adaptiveContainerColor(c.surfaceContainerHigh, 1.05f),
                            contentColor = c.onSurface,
                        ),
                    ) {
                        Icon(Icons.Rounded.RestartAlt, stringResource(R.string.wallpaper_reset), Modifier.size(20.dp))
                    }
                }
                Row(
                    Modifier
                        .glassSurface(CircleShape, c.secondaryContainer, alphaMultiplier = 1.05f)
                        .clickable { controlsVisible = !controlsVisible }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        if (controlsVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = c.onSecondaryContainer,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stringResource(if (controlsVisible) R.string.wallpaper_hide_controls else R.string.wallpaper_show_controls),
                        style = MaterialTheme.typography.labelLarge,
                        color = c.onSecondaryContainer,
                    )
                }
            }
        }

        // Gesture hint pill + live M3E glass container preview above the sheet
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 74.dp, start = 20.dp, end = 20.dp)
                .widthIn(max = 520.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (hasWallpaper) {
                Row(
                    Modifier
                        .glassSurface(CircleShape, c.surfaceContainerHigh)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.OpenWith, null, Modifier.size(15.dp), tint = c.primary)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stringResource(R.string.wallpaper_gesture_hint),
                        style = MaterialTheme.typography.labelMedium,
                        color = c.onSurface,
                    )
                }
            }

            // Live M3E preview above the sheet: container card or live bottom navigation bar
            AnimatedVisibility(visible = controlsVisible, enter = fadeIn(), exit = fadeOut()) {
                if (tab == 2) {
                    AppNavigationBar(
                        selectedIndex = previewNavIndex,
                        onSelect = { previewNavIndex = it },
                        style = prefs.navBarStyle,
                        labels = prefs.navBarLabels,
                        layout = prefs.navBarLayout,
                        showIndicator = prefs.navBarIndicator,
                        applyInsets = false,
                    )
                } else {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .glassSurface(RoundedCornerShape(24.dp), c.surfaceContainer)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(44.dp)
                                .clip(MaterialShapes.Cookie12Sided.toShape())
                                .background(c.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_shield),
                                contentDescription = null,
                                modifier = Modifier.size(22.dp),
                                tint = c.onPrimary,
                            )
                        }
                        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                            Text(
                                stringResource(R.string.wallpaper_preview_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = c.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                stringResource(
                                    R.string.wallpaper_preview_meta,
                                    blurDp.roundToInt(),
                                    (containerAlpha * 100f).roundToInt(),
                                ),
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = c.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        ExpressiveSwitch(
                            checked = sampleSwitch,
                            onCheckedChange = { sampleSwitch = it },
                        )
                    }
                }
            }
        }

        // Bottom floating M3E control sheet
        AnimatedVisibility(
            visible = controlsVisible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it / 2 } + fadeIn(),
            exit = slideOutVertically { it / 2 } + fadeOut(),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .glassSurface(RoundedCornerShape(28.dp), c.surfaceContainerHigh, alphaMultiplier = 1.08f)
                    .padding(16.dp),
            ) {
                // Connected M3E ButtonGroup tabs: Wallpaper / Colors / Navbar
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                ) {
                    val tabs = listOf(
                        Triple(0, R.string.wallpaper_tab, Icons.Rounded.Wallpaper),
                        Triple(1, R.string.colors_tab, Icons.Rounded.Palette),
                        Triple(2, R.string.navbar_tab, Icons.Rounded.Dock),
                    )
                    tabs.forEach { (idx, labelRes, icon) ->
                        val selected = tab == idx
                        FilledTonalToggleButton(
                            checked = selected,
                            onCheckedChange = { tab = idx },
                            modifier = Modifier.weight(1f),
                            shapes = when (idx) {
                                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                tabs.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                            },
                            colors = FilledTonalToggleButtonDefaults.colors(
                                containerColor = c.surfaceContainerHighest.copy(alpha = 0.72f),
                                contentColor = c.onSurfaceVariant,
                                checkedContainerColor = c.primaryContainer,
                                checkedContentColor = c.onPrimaryContainer,
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        ) {
                            Icon(icon, null, Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                stringResource(labelRes),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                AnimatedContent(targetState = tab, label = "studioTab") { activeTab ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (activeTab == 0) {
                            WallpaperControlsTab(
                                hasFile = prefs.wallpaperPath.isNotBlank(),
                                enabled = prefs.wallpaperEnabled,
                                picking = picking,
                                scale = scale,
                                wallpaperBlur = wallpaperBlur,
                                blurDp = blurDp,
                                containerAlpha = containerAlpha,
                                dim = dim,
                                onPick = openPicker,
                                onToggleEnabled = { on ->
                                    Store.prefs { it.copy(wallpaperEnabled = on) }
                                },
                                onRemove = {
                                    scope.launch {
                                        WallpaperStore.clear(ctx, prefs.wallpaperPath)
                                        scale = 1f; offsetX = 0f; offsetY = 0f
                                        WallpaperStore.liveOverride.value = null
                                        Store.prefs {
                                            it.copy(
                                                wallpaperEnabled = false,
                                                wallpaperPath = "",
                                                wallpaperScale = 1f,
                                                wallpaperOffsetX = 0f,
                                                wallpaperOffsetY = 0f,
                                            )
                                        }
                                    }
                                },
                                onScaleChange = { v ->
                                    scale = v
                                    val bmp = loaded.bitmap
                                    if (bmp != null) {
                                        val w = canvasSize.width.coerceAtLeast(1).toFloat()
                                        val h = canvasSize.height.coerceAtLeast(1).toFloat()
                                        val m = computeWallpaperMetrics(w, h, bmp.width, bmp.height, v)
                                        offsetX = ((offsetX * w).coerceIn(-m.maxTxPx, m.maxTxPx) / w).coerceIn(-1.5f, 1.5f)
                                        offsetY = ((offsetY * h).coerceIn(-m.maxTyPx, m.maxTyPx) / h).coerceIn(-1.5f, 1.5f)
                                    }
                                    pushLive()
                                },
                                onWallpaperBlurChange = { v -> wallpaperBlur = v; pushLive() },
                                onBlurChange = { v -> blurDp = v; pushLive() },
                                onAlphaChange = { v -> containerAlpha = v; pushLive() },
                                onDimChange = { v -> dim = v; pushLive() },
                                onCommit = ::persistLive,
                            )
                        } else if (activeTab == 1) {
                            ColorSpecControlsTab(
                                themeMode = prefs.themeMode,
                                colorStyle = prefs.colorStyle,
                                accentSeed = prefs.accentSeed,
                                wallpaperActive = hasWallpaper,
                                wallpaperDynamicColor = prefs.wallpaperDynamicColor,
                                onThemeMode = { m -> Store.prefs { it.copy(themeMode = m) } },
                                onColorStyle = { s -> Store.prefs { it.copy(colorStyle = s) } },
                                onAccentSeed = { seed -> Store.prefs { it.copy(accentSeed = seed) } },
                                onWallpaperDynamic = { v -> Store.prefs { it.copy(wallpaperDynamicColor = v) } },
                            )
                        } else {
                            NavBarControlsTab(
                                style = prefs.navBarStyle,
                                labels = prefs.navBarLabels,
                                layout = prefs.navBarLayout,
                                showIndicator = prefs.navBarIndicator,
                                onStyle = { s -> Store.prefs { it.copy(navBarStyle = s) } },
                                onLabels = { l -> Store.prefs { it.copy(navBarLabels = l) } },
                                onLayout = { l -> Store.prefs { it.copy(navBarLayout = l) } },
                                onIndicator = { v -> Store.prefs { it.copy(navBarIndicator = v) } },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WallpaperControlsTab(
    hasFile: Boolean,
    enabled: Boolean,
    picking: Boolean,
    scale: Float,
    wallpaperBlur: Float,
    blurDp: Float,
    containerAlpha: Float,
    dim: Float,
    onPick: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onRemove: () -> Unit,
    onScaleChange: (Float) -> Unit,
    onWallpaperBlurChange: (Float) -> Unit,
    onBlurChange: (Float) -> Unit,
    onAlphaChange: (Float) -> Unit,
    onDimChange: (Float) -> Unit,
    onCommit: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(
            onClick = onPick,
            enabled = !picking,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        ) {
            if (picking) {
                LoadingIndicator(Modifier.size(18.dp), color = c.onPrimary)
            } else {
                Icon(Icons.Rounded.PhotoLibrary, null, Modifier.size(18.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text(
                stringResource(if (hasFile) R.string.wallpaper_change else R.string.wallpaper_pick),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (hasFile) {
            ExpressiveSwitch(checked = enabled, onCheckedChange = onToggleEnabled)
            FilledTonalIconButton(
                onClick = onRemove,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = c.errorContainer,
                    contentColor = c.onErrorContainer,
                ),
            ) {
                Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.wallpaper_remove), Modifier.size(20.dp))
            }
        }
    }

    if (hasFile && enabled) {
        StudioSliderRow(
            icon = Icons.Rounded.ZoomIn,
            label = stringResource(R.string.wallpaper_zoom),
            valueText = "%.2f×".format(scale),
            value = scale,
            valueRange = 1f..4f,
            onValueChange = onScaleChange,
            onValueChangeFinished = onCommit,
        )
        StudioSliderRow(
            icon = Icons.Rounded.BlurCircular,
            label = stringResource(R.string.wallpaper_blur),
            valueText = "${wallpaperBlur.roundToInt()} dp",
            value = wallpaperBlur,
            valueRange = 0f..36f,
            onValueChange = onWallpaperBlurChange,
            onValueChangeFinished = onCommit,
        )
        StudioSliderRow(
            icon = Icons.Rounded.Contrast,
            label = stringResource(R.string.wallpaper_dim),
            valueText = "${(dim * 100f).roundToInt()}%",
            value = dim,
            valueRange = 0f..0.75f,
            onValueChange = onDimChange,
            onValueChangeFinished = onCommit,
        )
        StudioSliderRow(
            icon = Icons.Rounded.BlurOn,
            label = stringResource(R.string.container_blur),
            valueText = "${blurDp.roundToInt()} dp",
            value = blurDp,
            valueRange = 0f..36f,
            onValueChange = onBlurChange,
            onValueChangeFinished = onCommit,
        )
        StudioSliderRow(
            icon = Icons.Rounded.Opacity,
            label = stringResource(R.string.container_opacity),
            valueText = "${(containerAlpha * 100f).roundToInt()}%",
            value = containerAlpha,
            valueRange = 0.12f..1f,
            onValueChange = onAlphaChange,
            onValueChangeFinished = onCommit,
        )
    } else {
        Text(
            stringResource(R.string.wallpaper_empty_hint),
            style = MaterialTheme.typography.bodySmall,
            color = c.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun StudioSliderRow(
    icon: ImageVector,
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val sliderState = rememberSliderState(value = value, trackRange = valueRange)
    LaunchedEffect(value) {
        if (!sliderState.isDragging && sliderState.value != value) {
            sliderState.value = value
        }
    }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(18.dp), tint = c.primary)
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = c.onSurface, modifier = Modifier.weight(1f))
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(c.secondaryContainer)
                    .padding(horizontal = 10.dp, vertical = 3.dp),
            ) {
                Text(
                    valueText,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = c.onSecondaryContainer,
                )
            }
        }
        Slider(
            state = sliderState,
            onValueChange = {
                sliderState.value = it
                onValueChange(it)
            },
            onValueChangeFinished = onValueChangeFinished,
            modifier = Modifier.fillMaxWidth().height(36.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ColorSpecControlsTab(
    themeMode: ThemeMode,
    colorStyle: ColorStyle,
    accentSeed: Int,
    wallpaperActive: Boolean,
    wallpaperDynamicColor: Boolean,
    onThemeMode: (ThemeMode) -> Unit,
    onColorStyle: (ColorStyle) -> Unit,
    onAccentSeed: (Int) -> Unit,
    onWallpaperDynamic: (Boolean) -> Unit,
) {
    val c = MaterialTheme.colorScheme

    val toggleColors = FilledTonalToggleButtonDefaults.colors(
        containerColor = c.surfaceContainerHighest.copy(alpha = 0.78f),
        contentColor = c.onSurfaceVariant,
        checkedContainerColor = c.primaryContainer,
        checkedContentColor = c.onPrimaryContainer,
    )

    Text(stringResource(R.string.theme_mode), style = MaterialTheme.typography.labelLarge, color = c.primary)
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        val modes = listOf(
            Triple(ThemeMode.SYSTEM, R.string.theme_system, Icons.Rounded.BrightnessAuto),
            Triple(ThemeMode.LIGHT, R.string.theme_light, Icons.Rounded.LightMode),
            Triple(ThemeMode.DARK, R.string.theme_dark, Icons.Rounded.DarkMode),
        )
        modes.forEachIndexed { idx, (mode, labelRes, icon) ->
            FilledTonalToggleButton(
                checked = themeMode == mode,
                onCheckedChange = { onThemeMode(mode) },
                modifier = Modifier.weight(1f),
                shapes = when (idx) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    modes.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = toggleColors,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            ) {
                Icon(icon, null, Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text(stringResource(labelRes), style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }

    Text(stringResource(R.string.color_palette_style), style = MaterialTheme.typography.labelLarge, color = c.primary)
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        val styles = listOf(
            ColorStyle.TONAL_SPOT to R.string.palette_tonal,
            ColorStyle.EXPRESSIVE to R.string.palette_expressive,
            ColorStyle.VIBRANT to R.string.palette_vibrant,
            ColorStyle.NEUTRAL to R.string.palette_neutral,
        )
        styles.forEachIndexed { idx, (style, labelRes) ->
            FilledTonalToggleButton(
                checked = colorStyle == style,
                onCheckedChange = { onColorStyle(style) },
                modifier = Modifier.weight(1f),
                shapes = when (idx) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    styles.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = toggleColors,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
            ) {
                Text(stringResource(labelRes), style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }

    Text(stringResource(R.string.accent_color), style = MaterialTheme.typography.labelLarge, color = c.primary)
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ACCENT_PRESETS.forEach { presetArgb ->
            val selected = accentSeed == presetArgb
            AccentSwatch(
                argb = presetArgb,
                selected = selected,
                onClick = { onAccentSeed(presetArgb) },
            )
        }
    }

    if (wallpaperActive && accentSeed == 0) {
        Row(
            Modifier.fillMaxWidth().padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(stringResource(R.string.wallpaper_dynamic_color), style = MaterialTheme.typography.titleSmall, color = c.onSurface)
                Text(stringResource(R.string.wallpaper_dynamic_color_hint), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
            ExpressiveSwitch(checked = wallpaperDynamicColor, onCheckedChange = onWallpaperDynamic)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NavBarControlsTab(
    style: NavBarStyle,
    labels: NavBarLabels,
    layout: NavBarLayout,
    showIndicator: Boolean,
    onStyle: (NavBarStyle) -> Unit,
    onLabels: (NavBarLabels) -> Unit,
    onLayout: (NavBarLayout) -> Unit,
    onIndicator: (Boolean) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val toggleColors = FilledTonalToggleButtonDefaults.colors(
        containerColor = c.surfaceContainerHighest.copy(alpha = 0.78f),
        contentColor = c.onSurfaceVariant,
        checkedContainerColor = c.primaryContainer,
        checkedContentColor = c.onPrimaryContainer,
    )

    Text(stringResource(R.string.navbar_style), style = MaterialTheme.typography.labelLarge, color = c.primary)
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        val styles = listOf(
            NavBarStyle.FLOATING to R.string.navbar_floating,
            NavBarStyle.DOCKED to R.string.navbar_docked,
        )
        styles.forEachIndexed { idx, (s, labelRes) ->
            FilledTonalToggleButton(
                checked = style == s,
                onCheckedChange = { onStyle(s) },
                modifier = Modifier.weight(1f),
                shapes = if (idx == 0) ButtonGroupDefaults.connectedLeadingButtonShapes()
                else ButtonGroupDefaults.connectedTrailingButtonShapes(),
                colors = toggleColors,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            ) {
                Text(stringResource(labelRes), style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }

    Text(stringResource(R.string.navbar_labels), style = MaterialTheme.typography.labelLarge, color = c.primary)
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        val labelModes = listOf(
            NavBarLabels.ALWAYS to R.string.navbar_labels_always,
            NavBarLabels.SELECTED to R.string.navbar_labels_selected,
            NavBarLabels.HIDDEN to R.string.navbar_labels_hidden,
        )
        labelModes.forEachIndexed { idx, (m, labelRes) ->
            FilledTonalToggleButton(
                checked = labels == m,
                onCheckedChange = { onLabels(m) },
                modifier = Modifier.weight(1f),
                shapes = when (idx) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    labelModes.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = toggleColors,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
            ) {
                Text(stringResource(labelRes), style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }

    if (labels != NavBarLabels.HIDDEN) {
        Text(stringResource(R.string.navbar_layout), style = MaterialTheme.typography.labelLarge, color = c.primary)
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            val layouts = listOf(
                NavBarLayout.VERTICAL to R.string.navbar_layout_vertical,
                NavBarLayout.HORIZONTAL to R.string.navbar_layout_horizontal,
            )
            layouts.forEachIndexed { idx, (l, labelRes) ->
                FilledTonalToggleButton(
                    checked = layout == l,
                    onCheckedChange = { onLayout(l) },
                    modifier = Modifier.weight(1f),
                    shapes = if (idx == 0) ButtonGroupDefaults.connectedLeadingButtonShapes()
                    else ButtonGroupDefaults.connectedTrailingButtonShapes(),
                    colors = toggleColors,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                ) {
                    Text(stringResource(labelRes), style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }

    Row(
        Modifier.fillMaxWidth().padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(stringResource(R.string.navbar_indicator), style = MaterialTheme.typography.titleSmall, color = c.onSurface)
            Text(stringResource(R.string.navbar_indicator_hint), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        }
        ExpressiveSwitch(checked = showIndicator, onCheckedChange = onIndicator)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AccentSwatch(argb: Int, selected: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val morph = remember { Morph(MaterialShapes.Circle, MaterialShapes.Cookie9Sided) }
    val progress by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "swatchMorph",
    )
    val shape = MorphingPolygonShape(morph, progress)
    val fill = if (argb == 0) c.primaryContainer else Color(argb)
    val iconTint = if (argb == 0) c.onPrimaryContainer else Color.White

    Box(
        Modifier
            .size(46.dp)
            .clip(shape)
            .background(fill)
            .then(
                if (selected) Modifier.border(2.dp, c.onSurface.copy(alpha = 0.35f), shape)
                else Modifier,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        when {
            selected -> Icon(Icons.Rounded.Check, null, Modifier.size(20.dp), tint = iconTint)
            argb == 0 -> Icon(Icons.Rounded.AutoAwesome, stringResource(R.string.accent_dynamic), Modifier.size(20.dp), tint = iconTint)
        }
    }
}
