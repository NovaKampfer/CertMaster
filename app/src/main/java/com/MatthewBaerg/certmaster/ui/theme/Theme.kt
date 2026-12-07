package com.MatthewBaerg.certmaster.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Brand: burgundy (the original app's #800020) with a gold accent for Pro.

private val LightColors = lightColorScheme(
    primary = Color(0xFF8E1B2E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDADC),
    onPrimaryContainer = Color(0xFF3E0010),
    secondary = Color(0xFF7A5A00),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFDF95),
    onSecondaryContainer = Color(0xFF261A00),
    tertiary = Color(0xFF3B6659),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFCDEADF),
    onTertiaryContainer = Color(0xFF002019),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFFFF8F7),
    onBackground = Color(0xFF22191A),
    surface = Color(0xFFFFF8F7),
    onSurface = Color(0xFF22191A),
    surfaceVariant = Color(0xFFF4DDDE),
    onSurfaceVariant = Color(0xFF534344),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFEF1F1),
    surfaceContainer = Color(0xFFF9EBEB),
    surfaceContainerHigh = Color(0xFFF3E5E5),
    surfaceContainerHighest = Color(0xFFEDE0E0),
    outline = Color(0xFF857374),
    outlineVariant = Color(0xFFD8C2C3),
    inverseSurface = Color(0xFF382E2F),
    inverseOnSurface = Color(0xFFFFEDED),
    inversePrimary = Color(0xFFFFB2B9),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFFB2B9),
    onPrimary = Color(0xFF5F1121),
    primaryContainer = Color(0xFF7D2435),
    onPrimaryContainer = Color(0xFFFFDADC),
    secondary = Color(0xFFF0C24B),
    onSecondary = Color(0xFF3F2E00),
    secondaryContainer = Color(0xFF5B4300),
    onSecondaryContainer = Color(0xFFFFDF95),
    tertiary = Color(0xFFA2D0C1),
    onTertiary = Color(0xFF07372C),
    tertiaryContainer = Color(0xFF234E42),
    onTertiaryContainer = Color(0xFFBEECDD),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF141112),
    onBackground = Color(0xFFEDE0E0),
    surface = Color(0xFF141112),
    onSurface = Color(0xFFEDE0E0),
    surfaceVariant = Color(0xFF534344),
    onSurfaceVariant = Color(0xFFD8C2C3),
    surfaceContainerLowest = Color(0xFF0F0C0D),
    surfaceContainerLow = Color(0xFF1D191A),
    surfaceContainer = Color(0xFF221D1E),
    surfaceContainerHigh = Color(0xFF2C2728),
    surfaceContainerHighest = Color(0xFF373233),
    outline = Color(0xFFA08C8D),
    outlineVariant = Color(0xFF534344),
    inverseSurface = Color(0xFFEDE0E0),
    inverseOnSurface = Color(0xFF382E2F),
    inversePrimary = Color(0xFF8E1B2E),
)

/** Colours Material 3 doesn't have a slot for. */
@Immutable
data class ExtraColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val gold: Color,
    val goldGradient: List<Color>,
    val heroGradient: List<Color>,
    val onHero: Color,
)

private val LightExtra = ExtraColors(
    success = Color(0xFF1E6B3A),
    onSuccess = Color(0xFFFFFFFF),
    successContainer = Color(0xFFB9F0C6),
    onSuccessContainer = Color(0xFF00210D),
    gold = Color(0xFFB8860B),
    goldGradient = listOf(Color(0xFFF7D774), Color(0xFFE0A526)),
    heroGradient = listOf(Color(0xFF8E1B2E), Color(0xFF5A0E1C)),
    onHero = Color(0xFFFFFFFF),
)

private val DarkExtra = ExtraColors(
    success = Color(0xFF8DD9A0),
    onSuccess = Color(0xFF00391A),
    successContainer = Color(0xFF0E5229),
    onSuccessContainer = Color(0xFFA9F5BB),
    gold = Color(0xFFF0C24B),
    goldGradient = listOf(Color(0xFFF7D774), Color(0xFFE0A526)),
    heroGradient = listOf(Color(0xFF7D2435), Color(0xFF3C0A15)),
    onHero = Color(0xFFFFFFFF),
)

private val LocalExtraColors = staticCompositionLocalOf { LightExtra }

object CertTheme {
    val extra: ExtraColors
        @Composable @ReadOnlyComposable get() = LocalExtraColors.current
}

private val AppTypography = Typography().let { t ->
    t.copy(
        displaySmall = t.displaySmall.copy(fontWeight = FontWeight.Bold),
        headlineLarge = t.headlineLarge.copy(fontWeight = FontWeight.Bold),
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.Bold),
        headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold, lineHeight = 28.sp),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        titleSmall = t.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = t.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        labelMedium = t.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        bodyLarge = t.bodyLarge.copy(lineHeight = 24.sp),
    )
}

/** Question text: a little larger and looser than body text, for long scenario questions. */
val QuestionTextStyle = TextStyle(fontSize = 20.sp, lineHeight = 29.sp, fontWeight = FontWeight.SemiBold)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun CertMasterTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    val colors: ColorScheme = if (darkTheme) DarkColors else LightColors
    CompositionLocalProvider(LocalExtraColors provides if (darkTheme) DarkExtra else LightExtra) {
        MaterialTheme(colorScheme = colors, typography = AppTypography, shapes = AppShapes, content = content)
    }
}
