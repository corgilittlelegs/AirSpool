package dev.jaspreet.airspool.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

// Bento Calm Verdant Teal fallback palette (used when Material You is off or API < 31)
private val LightBentoBg = Color(0xFFECF3F0)
private val LightBentoSurface = Color(0xFFFFFFFF)
private val LightBentoSurfaceHigh = Color(0xFFDDE8E4)
private val LightBentoSurfaceHighest = Color(0xFFCFE0DA)
private val LightBentoFg = Color(0xFF0F231E)
private val LightBentoMuted = Color(0xFF4C655E)
private val LightBentoTeal = Color(0xFF0F766E)
private val LightBentoTealSoft = Color(0xFFCCFBF1)
private val LightBentoTealFg = Color(0xFF064E46)
private val LightBentoError = Color(0xFFBE123C)
private val LightBentoErrorSoft = Color(0xFFFFE4E6)

private val DarkBentoBg = Color(0xFF0B1210)
private val DarkBentoSurface = Color(0xFF14201C)
private val DarkBentoSurfaceHigh = Color(0xFF1E2E28)
private val DarkBentoSurfaceHighest = Color(0xFF283C35)
private val DarkBentoFg = Color(0xFFECF5F2)
private val DarkBentoMuted = Color(0xFF8FA8A0)
private val DarkBentoTeal = Color(0xFF2DD4BF)
private val DarkBentoTealSoft = Color(0xFF123833)
private val DarkBentoTealFg = Color(0xFF062520)
private val DarkBentoError = Color(0xFFFB7185)
private val DarkBentoErrorSoft = Color(0xFF3E1822)

private val LightColorScheme = lightColorScheme(
    primary = LightBentoTeal,
    onPrimary = Color.White,
    primaryContainer = LightBentoTealSoft,
    onPrimaryContainer = LightBentoTealFg,
    secondary = Color(0xFF4A635D),
    onSecondary = Color.White,
    secondaryContainer = LightBentoSurfaceHigh,
    onSecondaryContainer = LightBentoFg,
    tertiary = Color(0xFF0284C7),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE0F2FE),
    onTertiaryContainer = Color(0xFF0C4A6E),
    background = LightBentoBg,
    onBackground = LightBentoFg,
    surface = LightBentoSurface,
    onSurface = LightBentoFg,
    surfaceVariant = LightBentoSurfaceHigh,
    onSurfaceVariant = LightBentoMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF4F9F7),
    surfaceContainer = LightBentoBg,
    surfaceContainerHigh = LightBentoSurfaceHigh,
    surfaceContainerHighest = LightBentoSurfaceHighest,
    outline = Color(0xFFC5D6D0),
    outlineVariant = Color(0xFFDCE8E3),
    error = LightBentoError,
    onError = Color.White,
    errorContainer = LightBentoErrorSoft,
    onErrorContainer = Color(0xFF881337),
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkBentoTeal,
    onPrimary = DarkBentoTealFg,
    primaryContainer = DarkBentoTealSoft,
    onPrimaryContainer = Color(0xFF99F6E4),
    secondary = Color(0xFFB1CCC4),
    onSecondary = Color(0xFF1C352F),
    secondaryContainer = DarkBentoSurfaceHigh,
    onSecondaryContainer = DarkBentoFg,
    tertiary = Color(0xFF38BDF8),
    onTertiary = Color(0xFF082F49),
    tertiaryContainer = Color(0xFF0C3449),
    onTertiaryContainer = Color(0xFFBAE6FD),
    background = DarkBentoBg,
    onBackground = DarkBentoFg,
    surface = DarkBentoSurface,
    onSurface = DarkBentoFg,
    surfaceVariant = DarkBentoSurfaceHigh,
    onSurfaceVariant = DarkBentoMuted,
    surfaceContainerLowest = Color(0xFF070C0B),
    surfaceContainerLow = Color(0xFF101916),
    surfaceContainer = DarkBentoSurface,
    surfaceContainerHigh = DarkBentoSurfaceHigh,
    surfaceContainerHighest = DarkBentoSurfaceHighest,
    outline = Color(0xFF3A524A),
    outlineVariant = Color(0xFF23352F),
    error = DarkBentoError,
    onError = Color(0xFF4C0519),
    errorContainer = DarkBentoErrorSoft,
    onErrorContainer = Color(0xFFFECDD3),
)

/** Hardware & workflow status colors kept distinct and harmonious in both Light and Dark themes. */
@Immutable
data class AirSpoolSemanticColors(
    val ok: Color,
    val okContainer: Color,
    val scan: Color,
    val scanContainer: Color,
    val warn: Color,
    val warnContainer: Color,
    val err: Color,
    val errContainer: Color,
    val inkBlack: Color,
    val inkCyan: Color,
    val inkMagenta: Color,
    val inkYellow: Color,
    val canvas: Color,
    val card: Color,
    val navBar: Color,
)

private val LightSemanticColors = AirSpoolSemanticColors(
    ok = Color(0xFF047857),
    okContainer = Color(0xFFD1FAE5),
    scan = Color(0xFF0284C7),
    scanContainer = Color(0xFFE0F2FE),
    warn = Color(0xFFB45309),
    warnContainer = Color(0xFFFEF3C7),
    err = Color(0xFFBE123C),
    errContainer = Color(0xFFFFE4E6),
    inkBlack = Color(0xFF1E293B),
    inkCyan = Color(0xFF0284C7),
    inkMagenta = Color(0xFFC026D3),
    inkYellow = Color(0xFFCA8A04),
    canvas = LightBentoBg,
    card = Color.White,
    navBar = Color.White,
)

private val DarkSemanticColors = AirSpoolSemanticColors(
    ok = Color(0xFF34D399),
    okContainer = Color(0xFF0E352A),
    scan = Color(0xFF38BDF8),
    scanContainer = Color(0xFF0C3449),
    warn = Color(0xFFFBBF24),
    warnContainer = Color(0xFF3B2B08),
    err = Color(0xFFFB7185),
    errContainer = Color(0xFF3E1822),
    inkBlack = Color(0xFFCBD5E1),
    inkCyan = Color(0xFF38BDF8),
    inkMagenta = Color(0xFFE879F9),
    inkYellow = Color(0xFFFACC15),
    canvas = DarkBentoBg,
    card = DarkBentoSurface,
    navBar = DarkBentoSurfaceHigh,
)

private val LocalSemanticColors = staticCompositionLocalOf { LightSemanticColors }

object AirSpoolThemeTokens {
    val semantic: AirSpoolSemanticColors
        @Composable
        @ReadOnlyComposable
        get() = LocalSemanticColors.current
}

val AirSpoolShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

val AirSpoolTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.5).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.1).sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.3.sp,
    ),
)

@Composable
fun AirSpoolTheme(
    themeSettings: ThemeSettings = ThemeSettings(),
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (themeSettings.mode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val context = LocalContext.current
    val baseScheme = when {
        themeSettings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val animatedScheme = animateColorScheme(baseScheme)
    val baseSemantics = if (darkTheme) DarkSemanticColors else LightSemanticColors
    // Derive crisp Bento card/canvas contrast from whichever color scheme is active
    // (works equally well for Material You dynamic palettes and the Bento Teal fallback).
    val semantics = baseSemantics.copy(
        canvas = if (darkTheme) animatedScheme.background else animatedScheme.surfaceContainer,
        card = if (darkTheme) animatedScheme.surfaceContainer else animatedScheme.surfaceContainerLowest,
        navBar = if (darkTheme) animatedScheme.surfaceContainerHigh else animatedScheme.surfaceContainerLowest,
    )
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            window?.let {
                val insetsController = WindowCompat.getInsetsController(it, view)
                insetsController.isAppearanceLightStatusBars = !darkTheme
                insetsController.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalSemanticColors provides semantics) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = AirSpoolTypography,
            shapes = AirSpoolShapes,
            content = content,
        )
    }
}

@Composable
private fun animateColorScheme(target: ColorScheme): ColorScheme {
    val spec = tween<Color>(durationMillis = 280)
    return target.copy(
        primary = animateColorAsState(target.primary, spec, label = "primary").value,
        onPrimary = animateColorAsState(target.onPrimary, spec, label = "onPrimary").value,
        primaryContainer = animateColorAsState(target.primaryContainer, spec, label = "primaryContainer").value,
        onPrimaryContainer = animateColorAsState(target.onPrimaryContainer, spec, label = "onPrimaryContainer").value,
        secondary = animateColorAsState(target.secondary, spec, label = "secondary").value,
        secondaryContainer = animateColorAsState(target.secondaryContainer, spec, label = "secondaryContainer").value,
        onSecondaryContainer = animateColorAsState(target.onSecondaryContainer, spec, label = "onSecondaryContainer").value,
        background = animateColorAsState(target.background, spec, label = "background").value,
        onBackground = animateColorAsState(target.onBackground, spec, label = "onBackground").value,
        surface = animateColorAsState(target.surface, spec, label = "surface").value,
        onSurface = animateColorAsState(target.onSurface, spec, label = "onSurface").value,
        surfaceVariant = animateColorAsState(target.surfaceVariant, spec, label = "surfaceVariant").value,
        onSurfaceVariant = animateColorAsState(target.onSurfaceVariant, spec, label = "onSurfaceVariant").value,
        surfaceContainerLowest = animateColorAsState(target.surfaceContainerLowest, spec, label = "scLowest").value,
        surfaceContainerLow = animateColorAsState(target.surfaceContainerLow, spec, label = "scLow").value,
        surfaceContainer = animateColorAsState(target.surfaceContainer, spec, label = "sc").value,
        surfaceContainerHigh = animateColorAsState(target.surfaceContainerHigh, spec, label = "scHigh").value,
        surfaceContainerHighest = animateColorAsState(target.surfaceContainerHighest, spec, label = "scHighest").value,
        error = animateColorAsState(target.error, spec, label = "error").value,
        errorContainer = animateColorAsState(target.errorContainer, spec, label = "errorContainer").value,
        onErrorContainer = animateColorAsState(target.onErrorContainer, spec, label = "onErrorContainer").value,
    )
}
