package com.motofuel.tracker.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.motofuel.tracker.model.AppTheme

data class MotoFuelPalette(
    val isDark: Boolean,
    val bg: Color,
    val card: Color,
    val cardElevated: Color,
    val cardBorder: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val primary: Color,
    val onPrimary: Color,
    val primarySoft: Color,
    val secondary: Color,
    val secondarySoft: Color,
    val good: Color,
    val goodSoft: Color,
    val alert: Color,
    val alertSoft: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color
)

val TitaniumFrostPalette = MotoFuelPalette(
    isDark = false,
    bg = Color(0xFFF4F7FB),
    card = Color(0xFFFFFFFF),
    cardElevated = Color(0xFFE6ECF4),
    cardBorder = Color(0xFFCBD5E1),
    heroStart = Color(0xFFFFFFFF),
    heroEnd = Color(0xFFEAF0F7),
    primary = Color(0xFF2563EB),
    onPrimary = Color(0xFFFFFFFF),
    primarySoft = Color(0xFFDBEAFE),
    secondary = Color(0xFF0F766E),
    secondarySoft = Color(0xFFCCFBF1),
    good = Color(0xFF15803D),
    goodSoft = Color(0xFFDCFCE7),
    alert = Color(0xFFDC2626),
    alertSoft = Color(0xFFFEE2E2),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    textMuted = Color(0xFF64748B)
)

val RallyDakarPalette = MotoFuelPalette(
    isDark = true,
    bg = Color(0xFF14110E),
    card = Color(0xFF1D1814),
    cardElevated = Color(0xFF261F19),
    cardBorder = Color(0xFF342A21),
    heroStart = Color(0xFF281F17),
    heroEnd = Color(0xFF17130F),
    primary = Color(0xFFFF6B1A),
    onPrimary = Color(0xFF0E0A07),
    primarySoft = Color(0xFF3A2010),
    secondary = Color(0xFFF5C451),
    secondarySoft = Color(0xFF332912),
    good = Color(0xFF4ADE80),
    goodSoft = Color(0xFF163322),
    alert = Color(0xFFFB7185),
    alertSoft = Color(0xFF3B1A20),
    textPrimary = Color(0xFFFAF5EE),
    textSecondary = Color(0xFFB8A896),
    textMuted = Color(0xFF8C7B69)
)

val CyberNeonPalette = MotoFuelPalette(
    isDark = true,
    bg = Color(0xFF0B071D),
    card = Color(0xFF130D2E),
    cardElevated = Color(0xFF1B1440),
    cardBorder = Color(0xFF2A2056),
    heroStart = Color(0xFF1D1446),
    heroEnd = Color(0xFF0E0926),
    primary = Color(0xFF00F0FF),
    onPrimary = Color(0xFF060314),
    primarySoft = Color(0xFF0B2F40),
    secondary = Color(0xFFFF2E93),
    secondarySoft = Color(0xFF3B1030),
    good = Color(0xFF34D399),
    goodSoft = Color(0xFF0E2F29),
    alert = Color(0xFFFF4D6D),
    alertSoft = Color(0xFF3D1325),
    textPrimary = Color(0xFFF4F3FF),
    textSecondary = Color(0xFF9C96C9),
    textMuted = Color(0xFF6F68A3)
)

val StealthMattePalette = MotoFuelPalette(
    isDark = true,
    bg = Color(0xFF000000),
    card = Color(0xFF0E100D),
    cardElevated = Color(0xFF171A15),
    cardBorder = Color(0xFF242921),
    heroStart = Color(0xFF141812),
    heroEnd = Color(0xFF060705),
    primary = Color(0xFFA3E635),
    onPrimary = Color(0xFF050800),
    primarySoft = Color(0xFF1E2A0B),
    secondary = Color(0xFFE5E7EB),
    secondarySoft = Color(0xFF1F2220),
    good = Color(0xFFA3E635),
    goodSoft = Color(0xFF1E2A0B),
    alert = Color(0xFFF87171),
    alertSoft = Color(0xFF361717),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFF9CA3AF),
    textMuted = Color(0xFF6B7280)
)

fun paletteFor(theme: AppTheme): MotoFuelPalette = when (theme) {
    AppTheme.TITANIUM -> TitaniumFrostPalette
    AppTheme.RALLY -> RallyDakarPalette
    AppTheme.CYBER -> CyberNeonPalette
    AppTheme.STEALTH -> StealthMattePalette
}

val LocalMotoFuelColors = staticCompositionLocalOf { TitaniumFrostPalette }

object MotoFuelColors {
    val current: MotoFuelPalette
        @Composable get() = LocalMotoFuelColors.current
}

@Composable
fun MotoFuelTheme(
    appTheme: AppTheme = AppTheme.TITANIUM,
    isTranslucentWindow: Boolean = false,
    content: @Composable () -> Unit
) {
    val palette = paletteFor(appTheme)

    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            primaryContainer = palette.primarySoft,
            onPrimaryContainer = palette.primary,
            secondary = palette.secondary,
            onSecondary = palette.onPrimary,
            secondaryContainer = palette.secondarySoft,
            onSecondaryContainer = palette.secondary,
            background = palette.bg,
            onBackground = palette.textPrimary,
            surface = palette.card,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.cardElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.cardBorder,
            error = palette.alert,
            onError = palette.onPrimary
        )
    } else {
        lightColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            primaryContainer = palette.primarySoft,
            onPrimaryContainer = palette.primary,
            secondary = palette.secondary,
            onSecondary = Color.White,
            secondaryContainer = palette.secondarySoft,
            onSecondaryContainer = palette.secondary,
            background = palette.bg,
            onBackground = palette.textPrimary,
            surface = palette.card,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.cardElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.cardBorder,
            error = palette.alert,
            onError = Color.White
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode && !isTranslucentWindow) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            @Suppress("DEPRECATION")
            window.statusBarColor = palette.bg.toArgb()
            @Suppress("DEPRECATION")
            window.navigationBarColor = palette.card.toArgb()
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !palette.isDark
            controller.isAppearanceLightNavigationBars = !palette.isDark
        }
    }

    CompositionLocalProvider(LocalMotoFuelColors provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
