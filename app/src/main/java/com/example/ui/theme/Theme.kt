package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.ThemeMode

@Immutable
data class StatusColorPair(
    val content: Color,
    val container: Color,
)

@Immutable
data class MfthStatusColors(
    val valid: StatusColorPair,
    val invalid: StatusColorPair,
    val toVerify: StatusColorPair,
    val sent: StatusColorPair,
    val inProgress: StatusColorPair,
    val neutral: StatusColorPair,
    val isDark: Boolean,
)

private val LightStatusColors = MfthStatusColors(
    valid = StatusColorPair(ValidGreenLight, ValidGreenContainerLight),
    invalid = StatusColorPair(InvalidRedLight, InvalidRedContainerLight),
    toVerify = StatusColorPair(VerifyOrangeLight, VerifyOrangeContainerLight),
    sent = StatusColorPair(SentBlueLight, SentBlueContainerLight),
    inProgress = StatusColorPair(InProgressPurpleLight, InProgressPurpleContainerLight),
    neutral = StatusColorPair(NeutralSlateLight, NeutralSlateContainerLight),
    isDark = false,
)

private val DarkStatusColors = MfthStatusColors(
    valid = StatusColorPair(ValidGreenDark, ValidGreenContainerDark),
    invalid = StatusColorPair(InvalidRedDark, InvalidRedContainerDark),
    toVerify = StatusColorPair(VerifyOrangeDark, VerifyOrangeContainerDark),
    sent = StatusColorPair(SentBlueDark, SentBlueContainerDark),
    inProgress = StatusColorPair(InProgressPurpleDark, InProgressPurpleContainerDark),
    neutral = StatusColorPair(NeutralSlateDark, NeutralSlateContainerDark),
    isDark = true,
)

val LocalStatusColors = staticCompositionLocalOf { LightStatusColors }

private val LightColorScheme = lightColorScheme(
    primary = IndigoPrimaryLight,
    onPrimary = OnIndigoPrimaryLight,
    primaryContainer = IndigoContainerLight,
    onPrimaryContainer = OnIndigoContainerLight,
    secondary = TealSecondaryLight,
    onSecondary = OnTealSecondaryLight,
    secondaryContainer = TealContainerLight,
    onSecondaryContainer = OnTealContainerLight,
    tertiary = AmberTertiaryLight,
    onTertiary = OnAmberTertiaryLight,
    tertiaryContainer = AmberContainerLight,
    onTertiaryContainer = OnAmberContainerLight,
    background = CanvasLight,
    onBackground = OnSurfaceLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    error = ErrorLight,
    errorContainer = ErrorContainerLight,
)

private val DarkColorScheme = darkColorScheme(
    primary = IndigoPrimaryDark,
    onPrimary = OnIndigoPrimaryDark,
    primaryContainer = IndigoContainerDark,
    onPrimaryContainer = OnIndigoContainerDark,
    secondary = TealSecondaryDark,
    onSecondary = OnTealSecondaryDark,
    secondaryContainer = TealContainerDark,
    onSecondaryContainer = OnTealContainerDark,
    tertiary = AmberTertiaryDark,
    onTertiary = OnAmberTertiaryDark,
    tertiaryContainer = AmberContainerDark,
    onTertiaryContainer = OnAmberContainerDark,
    background = CanvasDark,
    onBackground = OnSurfaceDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    error = ErrorDark,
    errorContainer = ErrorContainerDark,
)

val MfthShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun MfthTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val statusColors = if (darkTheme) DarkStatusColors else LightStatusColors

    CompositionLocalProvider(LocalStatusColors provides statusColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MfthTypography,
            shapes = MfthShapes,
            content = content,
        )
    }
}

object MfthThemeTokens {
    val status: MfthStatusColors
        @Composable get() = LocalStatusColors.current
}
