package com.papersnap.studio.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.papersnap.studio.core.AccentTheme
import com.papersnap.studio.core.ThemeMode

data class PaperSnapPalette(
    val forestDark: Color,
    val forestSubtle: Color,
    val forestDot: Color,
    val brandGreen: Color,
    val mintSoft: Color,
    val mintBorder: Color,
    val mintInk: Color,
    val mintHandle: Color,
    val bgCanvas: Color,
    val cardWhite: Color,
    val cardAlt: Color,
    val stageBg: Color,
    val emptyBg: Color,
    val emptyDash: Color,
    val inkPrimary: Color,
    val inkLabel: Color,
    val inkMuted: Color,
    val lineHairline: Color,
    val noticeBg: Color,
    val noticeBorder: Color,
    val noticeText: Color,
    val dangerRed: Color,
    val dangerBg: Color,
    val scrim: Color
)

private val LightPalette = PaperSnapPalette(
    forestDark = Color(0xFF102B27),
    forestSubtle = Color(0xFFA8C8BC),
    forestDot = Color(0xFFBFE2D3),
    brandGreen = Color(0xFF146B57),
    mintSoft = Color(0xFFE3F3ED),
    mintBorder = Color(0xFFC6E5D9),
    mintInk = Color(0xFF155642),
    mintHandle = Color(0xFF27D99A),
    bgCanvas = Color(0xFFF3F6F5),
    cardWhite = Color(0xFFFFFFFF),
    cardAlt = Color(0xFFFCFCFC),
    stageBg = Color(0xFFE9EEEB),
    emptyBg = Color(0xFFF9FCFA),
    emptyDash = Color(0xFFC8D6CF),
    inkPrimary = Color(0xFF172923),
    inkLabel = Color(0xFF42564E),
    inkMuted = Color(0xFF62736C),
    lineHairline = Color(0xFFDCE5E0),
    noticeBg = Color(0xFFEDF7F2),
    noticeBorder = Color(0xFFD4E7DE),
    noticeText = Color(0xFF315B4E),
    dangerRed = Color(0xFFB42318),
    dangerBg = Color(0xFFFEF3F2),
    scrim = Color(0xB8071B16)
)

private val DarkPalette = PaperSnapPalette(
    forestDark = Color(0xFF0A1D1A),
    forestSubtle = Color(0xFF9AC0B2),
    forestDot = Color(0xFFC3EAD9),
    brandGreen = Color(0xFF1F9A7B),
    mintSoft = Color(0xFF163830),
    mintBorder = Color(0xFF2A5B4E),
    mintInk = Color(0xFF8BEBC6),
    mintHandle = Color(0xFF27D99A),
    bgCanvas = Color(0xFF0F1715),
    cardWhite = Color(0xFF17221F),
    cardAlt = Color(0xFF1C2926),
    stageBg = Color(0xFF111A18),
    emptyBg = Color(0xFF141E1C),
    emptyDash = Color(0xFF324741),
    inkPrimary = Color(0xFFECF3F0),
    inkLabel = Color(0xFFC2D1CB),
    inkMuted = Color(0xFF8FA39B),
    lineHairline = Color(0xFF263632),
    noticeBg = Color(0xFF142C26),
    noticeBorder = Color(0xFF254B41),
    noticeText = Color(0xFFAADCC9),
    dangerRed = Color(0xFFF97066),
    dangerBg = Color(0xFF3B1816),
    scrim = Color(0xCC030B09)
)

private fun applyAccent(base: PaperSnapPalette, accent: AccentTheme, isDark: Boolean): PaperSnapPalette {
    if (accent == AccentTheme.EMERALD) return base
    return if (isDark) {
        base.copy(
            forestDark = Color(accent.darkHeader),
            brandGreen = Color(accent.darkPrimary),
            mintSoft = Color(accent.darkSoftBg),
            mintBorder = Color(accent.darkBorder),
            mintInk = Color(accent.darkSoftInk),
            mintHandle = Color(accent.lightHandle),
            noticeBg = Color(accent.darkSoftBg),
            noticeBorder = Color(accent.darkBorder),
            noticeText = Color(accent.darkSoftInk)
        )
    } else {
        base.copy(
            forestDark = Color(accent.lightDarkHeader),
            brandGreen = Color(accent.lightPrimary),
            mintSoft = Color(accent.lightSoftBg),
            mintBorder = Color(accent.lightBorder),
            mintInk = Color(accent.lightSoftInk),
            mintHandle = Color(accent.lightHandle),
            noticeBg = Color(accent.lightSoftBg),
            noticeBorder = Color(accent.lightBorder),
            noticeText = Color(accent.lightSoftInk)
        )
    }
}

val LocalPaperSnapPalette = staticCompositionLocalOf { LightPalette }

object PaperSnapColors {
    val ForestDark: Color @Composable @ReadOnlyComposable get() = LocalPaperSnapPalette.current.forestDark
    val ForestSubtle: Color @Composable @ReadOnlyComposable get() = LocalPaperSnapPalette.current.forestSubtle
    val ForestDot: Color @Composable @ReadOnlyComposable get() = LocalPaperSnapPalette.current.forestDot
    val BrandGreen: Color @Composable @ReadOnlyComposable get() = LocalPaperSnapPalette.current.brandGreen
    val MintSoft: Color @Composable @ReadOnlyComposable get() = LocalPaperSnapPalette.current.mintSoft
    val MintBorder: Color @Composable @ReadOnlyComposable get() = LocalPaperSnapPalette.current.mintBorder
    val MintInk: Color @Composable @ReadOnlyComposable get() = LocalPaperSnapPalette.current.mintInk
    val MintHandle: Color @Composable @ReadOnlyComposable get() = LocalPaperSnapPalette.current.mintHandle
    val BgCanvas: Color @Composable @ReadOnlyComposable get() = LocalPaperSnapPalette.current.bgCanvas
    val CardWhite: Color @Composable @ReadOnlyComposable get() = LocalPaperSnapPalette.current.cardWhite
    val CardAlt: Color @Composable @ReadOnlyComposable get() = LocalPaperSnapPalette.current.cardAlt
    val StageBg: Color @Composable @ReadOnlyComposable get() = LocalPaperSnapPalette.current.stageBg
    val EmptyBg: Color @Composable @ReadOnlyComposable get() = LocalPaperSnapPalette.current.emptyBg
    val EmptyDash: Color @Composable @ReadOnlyComposable get() = LocalPaperSnapPalette.current.emptyDash
    val InkPrimary: Color @Composable @ReadOnlyComposable get() = LocalPaperSnapPalette.current.inkPrimary
    val InkLabel: Color @Composable @ReadOnlyComposable get() = LocalPaperSnapPalette.current.inkLabel
    val InkMuted: Color @Composable @ReadOnlyComposable get() = LocalPaperSnapPalette.current.inkMuted
    val LineHairline: Color @Composable @ReadOnlyComposable get() = LocalPaperSnapPalette.current.lineHairline
    val NoticeBg: Color @Composable @ReadOnlyComposable get() = LocalPaperSnapPalette.current.noticeBg
    val NoticeBorder: Color @Composable @ReadOnlyComposable get() = LocalPaperSnapPalette.current.noticeBorder
    val NoticeText: Color @Composable @ReadOnlyComposable get() = LocalPaperSnapPalette.current.noticeText
    val DangerRed: Color @Composable @ReadOnlyComposable get() = LocalPaperSnapPalette.current.dangerRed
    val DangerBg: Color @Composable @ReadOnlyComposable get() = LocalPaperSnapPalette.current.dangerBg
    val Scrim: Color @Composable @ReadOnlyComposable get() = LocalPaperSnapPalette.current.scrim
}

private val PaperSnapTypography = Typography(
    headlineLarge = TextStyle(fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1.0).sp),
    titleLarge = TextStyle(fontSize = 19.sp, lineHeight = 24.sp, fontWeight = FontWeight.ExtraBold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold),
    labelSmall = TextStyle(fontSize = 10.sp, lineHeight = 14.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
)

@Composable
fun PaperSnapTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accentTheme: AccentTheme = AccentTheme.EMERALD,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val palette = applyAccent(if (isDark) DarkPalette else LightPalette, accentTheme, isDark)
    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = palette.brandGreen,
            onPrimary = Color.White,
            primaryContainer = palette.mintSoft,
            onPrimaryContainer = palette.mintInk,
            secondary = palette.forestDark,
            onSecondary = Color.White,
            background = palette.bgCanvas,
            onBackground = palette.inkPrimary,
            surface = palette.cardWhite,
            onSurface = palette.inkPrimary,
            surfaceVariant = palette.stageBg,
            onSurfaceVariant = palette.inkMuted,
            outline = palette.lineHairline,
            error = palette.dangerRed,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = palette.brandGreen,
            onPrimary = Color.White,
            primaryContainer = palette.mintSoft,
            onPrimaryContainer = palette.mintInk,
            secondary = palette.forestDark,
            onSecondary = Color.White,
            background = palette.bgCanvas,
            onBackground = palette.inkPrimary,
            surface = palette.cardWhite,
            onSurface = palette.inkPrimary,
            surfaceVariant = palette.stageBg,
            onSurfaceVariant = palette.inkMuted,
            outline = palette.lineHairline,
            error = palette.dangerRed,
            onError = Color.White
        )
    }

    CompositionLocalProvider(LocalPaperSnapPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PaperSnapTypography,
            content = content
        )
    }
}
