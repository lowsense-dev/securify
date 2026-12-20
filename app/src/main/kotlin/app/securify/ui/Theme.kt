package app.securify.ui

import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.securify.core.BRAND_ACCENT_ARGB
import app.securify.core.ColorStyle
import app.securify.core.Store
import app.securify.core.ThemeMode
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.material3.DynamicMaterialExpressiveTheme
import dev.chrisbanes.haze.rememberHazeState

data class AccentPreset(
    val argb: Int,
    val nameRes: Int,
)

/** Curated, tasteful Material 3 2025 seeds (0 = Dynamic: wallpaper / Monet / Securify Teal). */
val ACCENT_PRESETS = listOf(
    0,                   // Dynamic
    BRAND_ACCENT_ARGB,   // Securify Emerald Teal (#0E7A6A)
    0xFF1A73E8.toInt(),  // Pixel Cobalt Blue
    0xFF5B5BD6.toInt(),  // Iris Indigo
    0xFF2E7D5B.toInt(),  // Forest Sage
    0xFF7C4DFF.toInt(),  // Amethyst Violet
    0xFFC85A32.toInt(),  // Warm Terracotta
    0xFFB83B68.toInt(),  // Berry Rose
    0xFF475569.toInt(),  // Slate Neutral
)

private val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

private val ExpressiveTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.4).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.3).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.1).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.15.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.3.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp,
    ),
)

private fun ColorStyle.toPaletteStyle(): PaletteStyle = when (this) {
    ColorStyle.TONAL_SPOT -> PaletteStyle.TonalSpot
    ColorStyle.EXPRESSIVE -> PaletteStyle.Expressive
    ColorStyle.VIBRANT -> PaletteStyle.Vibrant
    ColorStyle.NEUTRAL -> PaletteStyle.Neutral
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SecurifyTheme(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val config = LocalConfiguration.current
    val prefs = Store.state.collectAsState().value.prefs
    val loadedWallpaper by WallpaperStore.loaded.collectAsState()

    LaunchedEffect(prefs.wallpaperEnabled, prefs.wallpaperPath) {
        if (prefs.wallpaperEnabled && prefs.wallpaperPath.isNotBlank()) {
            WallpaperStore.ensureLoaded(ctx, prefs.wallpaperPath)
        }
    }

    val isDark = when (prefs.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val systemMonetSeed = remember(config) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { ctx.getColor(android.R.color.system_accent1_500) }.getOrNull()
        } else {
            null
        }
    }

    val wallpaperActive = prefs.wallpaperEnabled && loadedWallpaper.bitmap != null
    val resolvedSeedArgb = when {
        prefs.accentSeed != 0 -> prefs.accentSeed
        wallpaperActive && prefs.wallpaperDynamicColor && loadedWallpaper.extractedSeed != null ->
            loadedWallpaper.extractedSeed!!
        systemMonetSeed != null -> systemMonetSeed
        else -> BRAND_ACCENT_ARGB
    }

    val hazeState = rememberHazeState()
    val liveOverride by WallpaperStore.liveOverride.collectAsState()
    val glassStyle = remember(
        wallpaperActive,
        liveOverride?.blurDp ?: prefs.containerBlur,
        liveOverride?.containerAlpha ?: prefs.containerAlpha,
    ) {
        SurfaceGlassStyle(
            wallpaperActive = wallpaperActive,
            blurDp = liveOverride?.blurDp ?: prefs.containerBlur,
            containerAlpha = liveOverride?.containerAlpha ?: prefs.containerAlpha,
        )
    }

    val activity = ctx as? ComponentActivity
    SideEffect {
        activity?.enableEdgeToEdge(
            statusBarStyle = if (isDark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = if (isDark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
    }

    DynamicMaterialExpressiveTheme(
        seedColor = Color(resolvedSeedArgb),
        isDark = isDark,
        style = prefs.colorStyle.toPaletteStyle(),
        specVersion = ColorSpec.SpecVersion.SPEC_2025,
        motionScheme = MotionScheme.expressive(),
        shapes = ExpressiveShapes,
        typography = ExpressiveTypography,
        animate = true,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides MaterialTheme.colorScheme.onBackground,
            LocalHazeState provides hazeState,
            LocalGlassStyle provides glassStyle,
            content = content,
        )
    }
}
