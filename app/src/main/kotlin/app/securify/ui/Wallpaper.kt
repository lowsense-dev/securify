package app.securify.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.materialkolor.quantize.QuantizerCelebi
import com.materialkolor.score.Score
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private const val MAX_WALLPAPER_DIM = 2048

@Immutable
data class LoadedWallpaper(
    val path: String = "",
    val bitmap: ImageBitmap? = null,
    val extractedSeed: Int? = null,
)

@Immutable
data class SurfaceGlassStyle(
    val wallpaperActive: Boolean = false,
    val blurDp: Float = 18f,
    val containerAlpha: Float = 0.72f,
)

@Immutable
data class LiveAppearanceOverride(
    val scale: Float,
    val offsetX: Float,
    val offsetY: Float,
    val wallpaperBlurDp: Float,
    val dim: Float,
    val blurDp: Float,
    val containerAlpha: Float,
)

/**
 * Exact cover-fit geometry for panning & zooming [bitmapWidth]x[bitmapHeight] inside [viewportWidth]x[viewportHeight]
 * without ever detaching the image from the viewport edges.
 */
data class WallpaperLayoutMetrics(
    val drawWidthPx: Float,
    val drawHeightPx: Float,
    val maxTxPx: Float,
    val maxTyPx: Float,
)

fun computeWallpaperMetrics(
    viewportWidth: Float,
    viewportHeight: Float,
    bitmapWidth: Int,
    bitmapHeight: Int,
    userScale: Float,
): WallpaperLayoutMetrics {
    val vw = viewportWidth.coerceAtLeast(1f)
    val vh = viewportHeight.coerceAtLeast(1f)
    val bw = bitmapWidth.coerceAtLeast(1).toFloat()
    val bh = bitmapHeight.coerceAtLeast(1).toFloat()
    val coverScale = maxOf(vw / bw, vh / bh)
    val s = userScale.coerceIn(1f, 4f)
    val drawW = bw * coverScale * s
    val drawH = bh * coverScale * s
    return WallpaperLayoutMetrics(
        drawWidthPx = drawW,
        drawHeightPx = drawH,
        maxTxPx = ((drawW - vw) * 0.5f).coerceAtLeast(0f),
        maxTyPx = ((drawH - vh) * 0.5f).coerceAtLeast(0f),
    )
}

val LocalHazeState = compositionLocalOf<HazeState?> { null }
val LocalGlassStyle = compositionLocalOf { SurfaceGlassStyle() }

object WallpaperStore {
    val loaded = MutableStateFlow(LoadedWallpaper())
    val liveOverride = MutableStateFlow<LiveAppearanceOverride?>(null)

    suspend fun ensureLoaded(ctx: Context, path: String) {
        if (path.isBlank()) {
            if (loaded.value.path.isNotEmpty()) loaded.value = LoadedWallpaper()
            return
        }
        if (loaded.value.path == path && loaded.value.bitmap != null) return
        val result = withContext(Dispatchers.IO) {
            val file = File(ctx.filesDir, path)
            if (!file.exists()) return@withContext LoadedWallpaper()
            val bmp = decodeFileScaled(file) ?: return@withContext LoadedWallpaper()
            val seed = extractSeedArgb(bmp)
            LoadedWallpaper(path = path, bitmap = bmp.asImageBitmap(), extractedSeed = seed)
        }
        loaded.value = result
    }

    suspend fun importFromUri(ctx: Context, uri: Uri, previousPath: String): String? = withContext(Dispatchers.IO) {
        val bmp = decodeUriScaled(ctx, uri) ?: return@withContext null
        val name = "wallpaper_${System.currentTimeMillis()}.jpg"
        val outFile = File(ctx.filesDir, name)
        val ok = runCatching {
            FileOutputStream(outFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 92, fos)
                fos.fd.sync()
            }
            true
        }.getOrDefault(false)
        if (!ok) {
            outFile.delete()
            return@withContext null
        }
        if (previousPath.isNotBlank() && previousPath != name) {
            runCatching { File(ctx.filesDir, previousPath).delete() }
        }
        val seed = extractSeedArgb(bmp)
        loaded.value = LoadedWallpaper(path = name, bitmap = bmp.asImageBitmap(), extractedSeed = seed)
        name
    }

    suspend fun clear(ctx: Context, path: String) = withContext(Dispatchers.IO) {
        if (path.isNotBlank()) runCatching { File(ctx.filesDir, path).delete() }
        loaded.value = LoadedWallpaper()
    }

    suspend fun readRawBytes(ctx: Context, path: String): ByteArray? = withContext(Dispatchers.IO) {
        if (path.isBlank()) return@withContext null
        val file = File(ctx.filesDir, path)
        if (!file.exists()) return@withContext null
        runCatching { file.readBytes() }.getOrNull()
    }

    suspend fun importFromBytes(ctx: Context, bytes: ByteArray, previousPath: String): String? = withContext(Dispatchers.IO) {
        val name = "wallpaper_${System.currentTimeMillis()}.jpg"
        val outFile = File(ctx.filesDir, name)
        val ok = runCatching {
            FileOutputStream(outFile).use { fos ->
                fos.write(bytes)
                fos.fd.sync()
            }
            true
        }.getOrDefault(false)
        if (!ok) {
            outFile.delete()
            return@withContext null
        }
        val bmp = decodeFileScaled(outFile)
        if (bmp == null) {
            outFile.delete()
            return@withContext null
        }
        if (previousPath.isNotBlank() && previousPath != name) {
            runCatching { File(ctx.filesDir, previousPath).delete() }
        }
        val seed = extractSeedArgb(bmp)
        loaded.value = LoadedWallpaper(path = name, bitmap = bmp.asImageBitmap(), extractedSeed = seed)
        name
    }

    /** Extracts a tasteful Material Color Utilities seed using QuantizerCelebi + Score on a 96px thumbnail. */
    private fun extractSeedArgb(bitmap: Bitmap): Int? = runCatching {
        val maxDim = maxOf(bitmap.width, bitmap.height).coerceAtLeast(1)
        val scale = (96f / maxDim).coerceAtMost(1f)
        val sw = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val sh = (bitmap.height * scale).toInt().coerceAtLeast(1)
        val thumb = Bitmap.createScaledBitmap(bitmap, sw, sh, true)
        val pixels = IntArray(sw * sh)
        thumb.getPixels(pixels, 0, sw, 0, 0, sw, sh)
        if (thumb !== bitmap) thumb.recycle()
        val quantized = QuantizerCelebi.quantize(pixels, 64)
        Score.score(quantized, 1).firstOrNull()
    }.getOrNull()

    private fun decodeUriScaled(ctx: Context, uri: Uri): Bitmap? = runCatching {
        if (Build.VERSION.SDK_INT >= 28) {
            val src = ImageDecoder.createSource(ctx.contentResolver, uri)
            ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val w = info.size.width
                val h = info.size.height
                val maxSide = maxOf(w, h)
                if (maxSide > MAX_WALLPAPER_DIM) {
                    val ratio = MAX_WALLPAPER_DIM.toFloat() / maxSide
                    decoder.setTargetSize((w * ratio).toInt().coerceAtLeast(1), (h * ratio).toInt().coerceAtLeast(1))
                }
            }
        } else {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            val maxSide = maxOf(opts.outWidth, opts.outHeight)
            var sample = 1
            while (maxSide / sample > MAX_WALLPAPER_DIM) sample *= 2
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
        }
    }.getOrNull()

    private fun decodeFileScaled(file: File): Bitmap? = runCatching {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, opts)
        val maxSide = maxOf(opts.outWidth, opts.outHeight)
        var sample = 1
        while (maxSide / sample > MAX_WALLPAPER_DIM) sample *= 2
        BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            },
        )
    }.getOrNull()
}

@Composable
fun WallpaperBackdrop(
    enabled: Boolean,
    path: String,
    scale: Float,
    offsetX: Float,
    offsetY: Float,
    wallpaperBlur: Float,
    dim: Float,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val loaded by WallpaperStore.loaded.collectAsState()
    val live by WallpaperStore.liveOverride.collectAsState()
    LaunchedEffect(path, enabled) {
        if (enabled && path.isNotBlank()) WallpaperStore.ensureLoaded(ctx, path)
    }

    val effectiveScale = (live?.scale ?: scale).coerceIn(1f, 4f)
    val effectiveOffsetX = live?.offsetX ?: offsetX
    val effectiveOffsetY = live?.offsetY ?: offsetY
    val effectiveWallpaperBlur = (live?.wallpaperBlurDp ?: wallpaperBlur).coerceIn(0f, 36f)
    val effectiveDim = (live?.dim ?: dim).coerceIn(0f, 0.75f)

    val bitmap = if (enabled) loaded.bitmap else null
    val bgColor = MaterialTheme.colorScheme.background
    val scrimColor = MaterialTheme.colorScheme.surface

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .hazeSource(hazeState)
            .background(bgColor),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            val vw = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val vh = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            val metrics = computeWallpaperMetrics(vw, vh, bitmap.width, bitmap.height, effectiveScale)
            val tx = (effectiveOffsetX * vw).coerceIn(-metrics.maxTxPx, metrics.maxTxPx)
            val ty = (effectiveOffsetY * vh).coerceIn(-metrics.maxTyPx, metrics.maxTyPx)
            val drawWDp = with(density) { metrics.drawWidthPx.toDp() }
            val drawHDp = with(density) { metrics.drawHeightPx.toDp() }

            val blurMod = if (effectiveWallpaperBlur > 0.5f) {
                Modifier.blur(effectiveWallpaperBlur.dp, BlurredEdgeTreatment.Rectangle)
            } else {
                Modifier
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .then(blurMod),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .requiredSize(drawWDp, drawHDp)
                        .graphicsLayer {
                            translationX = tx
                            translationY = ty
                        },
                )
            }
            if (effectiveDim > 0.005f) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(scrimColor.copy(alpha = effectiveDim)),
                )
            }
        }
    }
}

/**
 * Applies authentic frosted-glass container blur + configurable opacity when a custom wallpaper is active,
 * or a crisp solid Material 3 SPEC_2025 surface fill otherwise.
 */
@Composable
fun Modifier.glassSurface(
    shape: Shape,
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
    alphaMultiplier: Float = 1f,
    borderAlpha: Float = 0.24f,
    blurOverride: Dp? = null,
): Modifier {
    val glass = LocalGlassStyle.current
    val hazeState = LocalHazeState.current
    if (!glass.wallpaperActive) {
        return this.clip(shape).background(color, shape)
    }

    val effectiveAlpha = (glass.containerAlpha * alphaMultiplier).coerceIn(0.08f, 1f)
    val effectiveBlur = blurOverride ?: glass.blurDp.coerceIn(0f, 36f).dp
    val tintColor = color.copy(alpha = effectiveAlpha)
    val strokeColor = MaterialTheme.colorScheme.outlineVariant.copy(
        alpha = (borderAlpha * (1.15f - effectiveAlpha * 0.6f)).coerceIn(0.06f, 0.4f),
    )

    val clipped = this.clip(shape)
    val surfaced = if (hazeState != null && effectiveBlur > 0.5.dp) {
        val style = remember(effectiveBlur, tintColor, color, effectiveAlpha) {
            HazeBlurStyle {
                blurRadius(effectiveBlur)
                backgroundColor(color.copy(alpha = (effectiveAlpha + 0.12f).coerceAtMost(0.95f)))
                colorEffects(listOf(HazeColorEffect.tint(tintColor)))
                noiseFactor(0.025f)
            }
        }
        clipped.hazeBlur(input = HazeInput.Sources(hazeState), style = style)
    } else {
        clipped.background(tintColor, shape)
    }
    return surfaced.border(0.75.dp, strokeColor, shape)
}

@Composable
fun adaptiveContainerColor(
    solidColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    alphaMultiplier: Float = 1f,
): Color {
    val glass = LocalGlassStyle.current
    return if (!glass.wallpaperActive) solidColor
    else solidColor.copy(alpha = (glass.containerAlpha * alphaMultiplier).coerceIn(0.10f, 1f))
}
