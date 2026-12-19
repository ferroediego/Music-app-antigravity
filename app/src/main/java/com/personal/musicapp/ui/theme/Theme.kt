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
    headlineSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 19.sp, lineHeight = 24.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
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
        animationSpec = tween(durationMillis = 380),
        label = "primaryColor"
    )
    val onPrimary = if (primary.luminance() > 0.5f) Color(0xFF0E1015) else Color.White

    val colorScheme = when {
        isAmoled -> darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = lerp(Color.Black, primary, 0.24f),
            onPrimaryContainer = Color(0xFFF3F4F6),
            secondary = lerp(primary, Color(0xFF94A3B8), 0.35f),
            onSecondary = Color.Black,
            background = Color.Black,
            onBackground = Color(0xFFF5F6FA),
            surface = Color.Black,
            onSurface = Color(0xFFF5F6FA),
            surfaceVariant = Color(0xFF101217),
            onSurfaceVariant = Color(0xFF9CA3AF),
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF0A0B0E),
            surfaceContainer = Color(0xFF111318),
            surfaceContainerHigh = Color(0xFF181B22),
            outline = Color(0xFF262A34),
            outlineVariant = Color(0xFF1A1D24)
        )
        isDark -> darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = lerp(Color(0xFF1A1D24), primary, 0.28f),
            onPrimaryContainer = Color(0xFFF3F4F6),
            secondary = lerp(primary, Color(0xFF94A3B8), 0.35f),
            onSecondary = Color(0xFF0F1117),
            background = Color(0xFF0F1117),
            onBackground = Color(0xFFF1F3F9),
            surface = Color(0xFF0F1117),
            onSurface = Color(0xFFF1F3F9),
            surfaceVariant = Color(0xFF1B1F2A),
            onSurfaceVariant = Color(0xFFA0A8B8),
            surfaceContainerLowest = Color(0xFF0B0D12),
            surfaceContainerLow = Color(0xFF151821),
            surfaceContainer = Color(0xFF1A1E28),
            surfaceContainerHigh = Color(0xFF222735),
            outline = Color(0xFF313747),
            outlineVariant = Color(0xFF232836)
        )
        else -> lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = lerp(Color.White, primary, 0.16f),
            onPrimaryContainer = Color(0xFF111318),
            secondary = lerp(primary, Color(0xFF475569), 0.35f),
            onSecondary = Color.White,
            background = Color(0xFFF8F9FC),
            onBackground = Color(0xFF12141C),
            surface = Color(0xFFF8F9FC),
            onSurface = Color(0xFF12141C),
            surfaceVariant = Color(0xFFECEFF6),
            onSurfaceVariant = Color(0xFF565F73),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color(0xFFF3F5FA),
            surfaceContainer = Color(0xFFEDF0F7),
            surfaceContainerHigh = Color(0xFFE4E8F2),
            outline = Color(0xFFCBD2E1),
            outlineVariant = Color(0xFFDFE4EF)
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
