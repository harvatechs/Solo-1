package com.solostudio.enhancer.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import com.solostudio.enhancer.model.BrandConfig

data class SoloExtendedColors(
    val amberBg: Color,
    val amberFg: Color,
    val primaryTileBg: Color,
    val primaryTileFg: Color,
    val coralBg: Color,
    val coralFg: Color,
    val lavenderBg: Color,
    val lavenderFg: Color
)

val LocalSoloExtendedColors = staticCompositionLocalOf {
    SoloExtendedColors(
        amberBg = Color(0xFFF3CB5B),
        amberFg = Color(0xFF231A00),
        primaryTileBg = Color(0xFF4234CC),
        primaryTileFg = Color.White,
        coralBg = Color(0xFFEA4E89),
        coralFg = Color.White,
        lavenderBg = Color(0xFFD6CEFA),
        lavenderFg = Color(0xFF1A1160)
    )
}

private fun hslColor(h: Float, s: Float, l: Float): Color {
    val hue = ((h % 360f) + 360f) % 360f
    val sat = s.coerceIn(0f, 1f)
    val lig = l.coerceIn(0f, 1f)
    val intColor = ColorUtils.HSLToColor(floatArrayOf(hue, sat, lig))
    return Color(intColor)
}

fun buildM3ColorScheme(seedHex: String, dark: Boolean): Pair<ColorScheme, SoloExtendedColors> {
    val parsed = try {
        android.graphics.Color.parseColor(seedHex)
    } catch (_: Exception) {
        android.graphics.Color.parseColor("#4E3FE0")
    }
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(parsed, hsl)
    val h = hsl[0]
    val s = hsl[1].coerceIn(0.48f, 0.90f)
    val secH = (h + 24f) % 360f
    val terH = (h + 95f) % 360f

    return if (!dark) {
        val scheme = lightColorScheme(
            primary = hslColor(h, s, 0.45f),
            onPrimary = Color.White,
            primaryContainer = hslColor(h, (s + 0.06f).coerceAtMost(0.92f), 0.90f),
            onPrimaryContainer = hslColor(h, s, 0.16f),
            secondary = hslColor(secH, 0.28f, 0.42f),
            onSecondary = Color.White,
            secondaryContainer = hslColor(secH, 0.42f, 0.91f),
            onSecondaryContainer = hslColor(secH, 0.32f, 0.16f),
            tertiary = hslColor(terH, 0.74f, 0.48f),
            onTertiary = Color.White,
            tertiaryContainer = hslColor(terH, 0.76f, 0.92f),
            onTertiaryContainer = hslColor(terH, 0.60f, 0.18f),
            background = hslColor(h, 0.24f, 0.99f),
            onBackground = hslColor(h, 0.18f, 0.12f),
            surface = hslColor(h, 0.24f, 0.99f),
            onSurface = hslColor(h, 0.18f, 0.12f),
            surfaceVariant = hslColor(h, 0.20f, 0.93f),
            onSurfaceVariant = hslColor(h, 0.14f, 0.34f),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = hslColor(h, 0.24f, 0.97f),
            surfaceContainer = hslColor(h, 0.22f, 0.94f),
            surfaceContainerHigh = hslColor(h, 0.20f, 0.91f),
            surfaceContainerHighest = hslColor(h, 0.18f, 0.88f),
            outline = hslColor(h, 0.12f, 0.52f),
            outlineVariant = hslColor(h, 0.18f, 0.84f),
            error = Color(0xFFB3261E),
            onError = Color.White,
            errorContainer = Color(0xFFF9DEDC),
            onErrorContainer = Color(0xFF410E0B)
        )
        val ext = SoloExtendedColors(
            amberBg = Color(0xFFF3CB5B),
            amberFg = Color(0xFF231A00),
            primaryTileBg = hslColor(h, s, 0.40f),
            primaryTileFg = Color.White,
            coralBg = Color(0xFFEA4E89),
            coralFg = Color.White,
            lavenderBg = hslColor(h, s.coerceAtMost(0.80f), 0.84f),
            lavenderFg = hslColor(h, s, 0.16f)
        )
        scheme to ext
    } else {
        val scheme = darkColorScheme(
            primary = hslColor(h, (s + 0.04f).coerceAtMost(0.90f), 0.76f),
            onPrimary = hslColor(h, s, 0.16f),
            primaryContainer = hslColor(h, s, 0.28f),
            onPrimaryContainer = hslColor(h, 0.88f, 0.92f),
            secondary = hslColor(secH, 0.36f, 0.76f),
            onSecondary = hslColor(secH, 0.32f, 0.16f),
            secondaryContainer = hslColor(secH, 0.28f, 0.26f),
            onSecondaryContainer = hslColor(secH, 0.46f, 0.90f),
            tertiary = hslColor(terH, 0.76f, 0.76f),
            onTertiary = hslColor(terH, 0.60f, 0.16f),
            tertiaryContainer = hslColor(terH, 0.52f, 0.28f),
            onTertiaryContainer = hslColor(terH, 0.80f, 0.92f),
            background = hslColor(h, 0.16f, 0.08f),
            onBackground = hslColor(h, 0.18f, 0.93f),
            surface = hslColor(h, 0.16f, 0.08f),
            onSurface = hslColor(h, 0.18f, 0.93f),
            surfaceVariant = hslColor(h, 0.14f, 0.18f),
            onSurfaceVariant = hslColor(h, 0.14f, 0.74f),
            surfaceContainerLowest = hslColor(h, 0.18f, 0.05f),
            surfaceContainerLow = hslColor(h, 0.16f, 0.11f),
            surfaceContainer = hslColor(h, 0.15f, 0.14f),
            surfaceContainerHigh = hslColor(h, 0.14f, 0.18f),
            surfaceContainerHighest = hslColor(h, 0.14f, 0.22f),
            outline = hslColor(h, 0.12f, 0.54f),
            outlineVariant = hslColor(h, 0.14f, 0.26f),
            error = Color(0xFFF2B8B5),
            onError = Color(0xFF601410),
            errorContainer = Color(0xFF8C1D18),
            onErrorContainer = Color(0xFFF9DEDC)
        )
        val ext = SoloExtendedColors(
            amberBg = Color(0xFF5E4800),
            amberFg = Color(0xFFFFE082),
            primaryTileBg = hslColor(h, s, 0.32f),
            primaryTileFg = Color.White,
            coralBg = Color(0xFF7D1D48),
            coralFg = Color(0xFFFFD8E6),
            lavenderBg = hslColor(h, 0.34f, 0.26f),
            lavenderFg = hslColor(h, 0.75f, 0.92f)
        )
        scheme to ext
    }
}

private val SoloTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.5).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp
    )
)

@Composable
fun SoloStudioTheme(
    brand: BrandConfig,
    content: @Composable () -> Unit
) {
    val dark = when (brand.themeMode.lowercase()) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val (customScheme, ext) = buildM3ColorScheme(brand.seedColorHex, dark)
    val context = LocalContext.current
    val finalScheme = if (brand.useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        customScheme
    }

    CompositionLocalProvider(LocalSoloExtendedColors provides ext) {
        MaterialTheme(
            colorScheme = finalScheme,
            typography = SoloTypography,
            content = content
        )
    }
}
