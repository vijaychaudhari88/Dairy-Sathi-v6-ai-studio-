package com.example.ui.theme

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.util.Calendar

enum class ThemeMode {
    AUTO_TIME,
    SUNLIGHT,
    NIGHT_VISION_RED,
    INDOOR
}

object DairyDimens {
    val Grid = 4.dp
    val ScreenPadding = 16.dp
    val CardPadding = 16.dp
    val InterButtonBuffer = 16.dp
    val PrimaryTouchHeight = 60.dp
    val ListRowHeight = 72.dp
    val MinTouchTarget = 48.dp
    val TopBarHeight = 64.dp
    val BreadcrumbHeight = 44.dp
    val FabSize = 64.dp
}

val DairyShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

private val SunlightColorScheme = lightColorScheme(
    primary = BrandBlue,
    onPrimary = Color.White,
    primaryContainer = BrandBlueContainer,
    onPrimaryContainer = BrandBlueOnContainer,
    secondary = HighVisOrange,
    onSecondary = Color.White,
    secondaryContainer = HighVisOrangeContainer,
    onSecondaryContainer = HighVisOrangeOnContainer,
    tertiary = HealthyGreen,
    onTertiary = Color.White,
    background = SunlightCanvas,
    onBackground = SunlightInk,
    surface = SunlightCard,
    onSurface = SunlightInk,
    surfaceVariant = SunlightCardElevated,
    onSurfaceVariant = SunlightMutedInk,
    outline = SunlightStroke,
    outlineVariant = SunlightSubtleStroke,
    error = CriticalRed,
    onError = Color.White,
    errorContainer = CriticalRedSurface,
    onErrorContainer = CriticalRedOnSurface
)

private val NightVisionRedColorScheme = darkColorScheme(
    primary = NightVisionRedInk,
    onPrimary = NightVisionBlack,
    primaryContainer = NightVisionCardAlt,
    onPrimaryContainer = NightVisionRedInk,
    secondary = NightVisionRedInk,
    onSecondary = NightVisionBlack,
    secondaryContainer = NightVisionCardAlt,
    onSecondaryContainer = NightVisionRedInk,
    tertiary = NightVisionRedInk,
    onTertiary = NightVisionBlack,
    background = NightVisionBlack,
    onBackground = NightVisionRedInk,
    surface = NightVisionCard,
    onSurface = NightVisionRedInk,
    surfaceVariant = NightVisionCardAlt,
    onSurfaceVariant = NightVisionMutedRed,
    outline = NightVisionBorder,
    outlineVariant = NightVisionBorder,
    error = NightVisionRedInk,
    onError = NightVisionBlack,
    errorContainer = Color(0xFF2B0606),
    onErrorContainer = NightVisionRedInk
)

private val IndoorLightColorScheme = lightColorScheme(
    primary = BrandBlue,
    onPrimary = Color.White,
    primaryContainer = BrandBlueContainer,
    onPrimaryContainer = BrandBlueOnContainer,
    secondary = HighVisOrange,
    onSecondary = Color.White,
    background = IndoorLightBg,
    onBackground = SunlightInk,
    surface = IndoorLightCard,
    onSurface = SunlightInk,
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = SunlightMutedInk,
    outline = Color(0xFFCBD5E1),
    error = CriticalRed,
    onError = Color.White
)

private val IndoorDarkColorScheme = darkColorScheme(
    primary = Color(0xFF60A5FA),
    onPrimary = Color(0xFF0F172A),
    primaryContainer = Color(0xFF1E3A8A),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFFFB923C),
    onSecondary = Color(0xFF0F172A),
    background = IndoorDarkBg,
    onBackground = IndoorDarkInk,
    surface = IndoorDarkCard,
    onSurface = IndoorDarkInk,
    surfaceVariant = Color(0xFF334155),
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = Color(0xFF475569),
    error = Color(0xFFF87171),
    onError = Color(0xFF0F172A)
)

fun resolveScheduledTheme(mode: ThemeMode, hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): ThemeMode {
    if (mode != ThemeMode.AUTO_TIME) return mode
    return when (hourOfDay) {
        in 4..5 -> ThemeMode.NIGHT_VISION_RED
        in 6..19 -> ThemeMode.SUNLIGHT
        else -> ThemeMode.INDOOR
    }
}

@Composable
fun DairySathiTheme(
    themeMode: ThemeMode = ThemeMode.SUNLIGHT,
    languageCode: String = "en",
    allowIndoorDynamicColor: Boolean = false,
    darkIndoorSystem: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val resolvedMode = remember(themeMode) { resolveScheduledTheme(themeMode) }

    val colorScheme = when (resolvedMode) {
        ThemeMode.SUNLIGHT -> SunlightColorScheme
        ThemeMode.NIGHT_VISION_RED -> NightVisionRedColorScheme
        ThemeMode.INDOOR -> {
            if (allowIndoorDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (darkIndoorSystem) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (darkIndoorSystem) IndoorDarkColorScheme else IndoorLightColorScheme
            }
        }
        ThemeMode.AUTO_TIME -> SunlightColorScheme
    }

    val extended = when (resolvedMode) {
        ThemeMode.NIGHT_VISION_RED -> NightVisionExtendedColors
        ThemeMode.SUNLIGHT -> SunlightExtendedColors
        ThemeMode.INDOOR -> SunlightExtendedColors.copy(
            isSunlight = false,
            structuralBorderWidth = if (darkIndoorSystem) 1.dp else 1.dp,
            structuralBorderColor = if (darkIndoorSystem) Color(0xFF475569) else Color(0xFFCBD5E1),
            mutedBorderColor = if (darkIndoorSystem) Color(0xFF334155) else Color(0xFFE2E8F0),
            mutedInk = if (darkIndoorSystem) Color(0xFF94A3B8) else SunlightMutedInk,
            cardElevated = if (darkIndoorSystem) Color(0xFF334155) else Color(0xFFF1F5F9)
        )
        ThemeMode.AUTO_TIME -> SunlightExtendedColors
    }

    val typography = remember(languageCode) { buildDairyTypography(languageCode) }

    CompositionLocalProvider(LocalDairyColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = DairyShapes,
            content = content
        )
    }
}

@Composable
fun cardBorderStroke(highlightColor: Color? = null): BorderStroke {
    val dairy = LocalDairyColors.current
    return BorderStroke(dairy.structuralBorderWidth, highlightColor ?: dairy.structuralBorderColor)
}

fun Context.isReduceMotionEnabled(): Boolean {
    return try {
        Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    } catch (_: Exception) {
        false
    }
}

object DairyHaptics {
    fun tick(context: Context) = vibrate(context, longArrayOf(0, 10))
    fun doublePulse(context: Context) = vibrate(context, longArrayOf(0, 45, 55, 50))
    fun hardBlock(context: Context) = vibrate(context, longArrayOf(0, 90, 40, 90))

    @Suppress("DEPRECATION")
    private fun vibrate(context: Context, pattern: LongArray) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            if (!vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                vibrator.vibrate(pattern, -1)
            }
        } catch (_: Exception) {
        }
    }
}
