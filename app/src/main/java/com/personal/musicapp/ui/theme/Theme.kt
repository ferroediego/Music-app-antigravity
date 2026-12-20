package com.personal.musicapp.ui.theme

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.personal.musicapp.data.prefs.ThemeMode

val PresetAccents = listOf(
    0xFF7C5CFFL, // Violeta
    0xFF00C2A8L, // Turquesa
    0xFFFF6B6BL, // Coral
    0xFF3B82F6L, // Azul
    0xFFF59E0BL, // Âmbar
    0xFFEC4899L, // Rosa
    0xFF10B981L, // Esmeralda
    0xFF06B6D4L  // Ciano
)

private val AppTypography = Typography(
    headlineSmall = TextStyle(fontWeight = FontWeight.Bold, fontSize = 23.sp, lineHeight = 29.sp, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 19.sp, lineHeight = 24.sp, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 15.5.sp, lineHeight = 21.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 19.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.Normal, fontSize = 12.5.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 17.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp)
)

@Composable
fun PersonalMusicTheme(
    themeMode: ThemeMode,
    accentSeed: Color,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val isAmoled = themeMode == ThemeMode.AMOLED

    // Normalize accent luminance so text/icons remain crisp in both light and dark modes
    val adjustedAccent = if (isDark && accentSeed.luminance() < 0.22f) {
        lerp(accentSeed, Color.White, 0.35f)
    } else if (!isDark && accentSeed.luminance() > 0.65f) {
        lerp(accentSeed, Color.Black, 0.35f)
    } else {
        accentSeed
    }

    val primary by animateColorAsState(
        targetValue = adjustedAccent,
        animationSpec = tween(durationMillis = 360),
        label = "primaryColor"
    )
    val onPrimary = if (primary.luminance() > 0.5f) Color(0xFF0E1015) else Color.White

    // iOS Soft Bento palettes across Light (#F5F6FA + #FFFFFF cards), Dark (#0E1015 + #171A21), and AMOLED (#000000 + #12141A)
    val colorScheme = when {
        isAmoled -> darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = lerp(Color(0xFF12141A), primary, 0.26f),
            onPrimaryContainer = Color(0xFFF5F6FA),
            secondary = lerp(primary, Color(0xFF94A3B8), 0.35f),
            onSecondary = Color.Black,
            background = Color.Black,
            onBackground = Color(0xFFF5F6FA),
            surface = Color.Black,
            onSurface = Color(0xFFF5F6FA),
            surfaceVariant = Color(0xFF12141A),
            onSurfaceVariant = Color(0xFF9CA3AF),
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF12141A),
            surfaceContainer = Color(0xFF181B23),
            surfaceContainerHigh = Color(0xFF20242E),
            outline = Color(0xFF2C313E),
            outlineVariant = Color(0xFF20242E)
        )
        isDark -> darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = lerp(Color(0xFF171A21), primary, 0.28f),
            onPrimaryContainer = Color(0xFFF5F6FA),
            secondary = lerp(primary, Color(0xFF94A3B8), 0.35f),
            onSecondary = Color(0xFF0E1015),
            background = Color(0xFF0E1015),
            onBackground = Color(0xFFF3F5FA),
            surface = Color(0xFF0E1015),
            onSurface = Color(0xFFF3F5FA),
            surfaceVariant = Color(0xFF1B1F29),
            onSurfaceVariant = Color(0xFFA0A8B8),
            surfaceContainerLowest = Color(0xFF0A0C10),
            surfaceContainerLow = Color(0xFF171A21),
            surfaceContainer = Color(0xFF1E222B),
            surfaceContainerHigh = Color(0xFF252A36),
            outline = Color(0xFF343A4A),
            outlineVariant = Color(0xFF252A36)
        )
        else -> lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = lerp(Color.White, primary, 0.16f),
            onPrimaryContainer = Color(0xFF10131C),
            secondary = lerp(primary, Color(0xFF475569), 0.35f),
            onSecondary = Color.White,
            background = Color(0xFFF5F6FA),
            onBackground = Color(0xFF12141C),
            surface = Color(0xFFF5F6FA),
            onSurface = Color(0xFF12141C),
            surfaceVariant = Color(0xFFECEFF6),
            onSurfaceVariant = Color(0xFF5A6275),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color.White,
            surfaceContainer = Color(0xFFF0F2F8),
            surfaceContainerHigh = Color(0xFFE7EBF4),
            outline = Color(0xFFD0D6E4),
            outlineVariant = Color(0xFFE4E8F2)
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !isDark
            insetsController.isAppearanceLightNavigationBars = !isDark
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        content = content
    )
}
