package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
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
import com.example.data.model.ThemePalette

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

private fun buildLightScheme(palette: ThemePalette): ColorScheme = when (palette) {
    ThemePalette.INDIGO -> lightColorScheme(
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
    ThemePalette.FOREST -> lightColorScheme(
        primary = Color(0xFF1F6A52),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFD5EFE5),
        onPrimaryContainer = Color(0xFF0A3224),
        secondary = Color(0xFF47725C),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFDCEEE4),
        onSecondaryContainer = Color(0xFF143123),
        tertiary = Color(0xFFA86F23),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFAE9CE),
        onTertiaryContainer = Color(0xFF3E2402),
        background = Color(0xFFF3F6F3),
        onBackground = Color(0xFF18201B),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF18201B),
        surfaceVariant = Color(0xFFE4ECE6),
        onSurfaceVariant = Color(0xFF4E5B53),
        surfaceContainerLow = Color(0xFFF8FBF8),
        surfaceContainer = Color(0xFFECF2ED),
        surfaceContainerHigh = Color(0xFFE1EAE3),
        outline = Color(0xFFBCC8BF),
        outlineVariant = Color(0xFFD7E1D9),
        error = ErrorLight,
        errorContainer = ErrorContainerLight,
    )
    ThemePalette.OCEAN -> lightColorScheme(
        primary = Color(0xFF0E6480),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFD2EEF7),
        onPrimaryContainer = Color(0xFF052C3A),
        secondary = Color(0xFF2876A3),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFD7EAF7),
        onSecondaryContainer = Color(0xFF082D45),
        tertiary = Color(0xFFCE6A36),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFFE5D6),
        onTertiaryContainer = Color(0xFF471C04),
        background = Color(0xFFF2F6F9),
        onBackground = Color(0xFF141D24),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF141D24),
        surfaceVariant = Color(0xFFE2EBF1),
        onSurfaceVariant = Color(0xFF4B5B66),
        surfaceContainerLow = Color(0xFFF7FAFC),
        surfaceContainer = Color(0xFFEBF1F5),
        surfaceContainerHigh = Color(0xFFE0E9EF),
        outline = Color(0xFFBAC8D2),
        outlineVariant = Color(0xFFD5E0E8),
        error = ErrorLight,
        errorContainer = ErrorContainerLight,
    )
    ThemePalette.AMBER -> lightColorScheme(
        primary = Color(0xFFB85D19),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFCE2CF),
        onPrimaryContainer = Color(0xFF431C00),
        secondary = Color(0xFF7D5D3B),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFF2E4D5),
        onSecondaryContainer = Color(0xFF2E1E0D),
        tertiary = Color(0xFF1D7A74),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFD3EFEC),
        onTertiaryContainer = Color(0xFF06322F),
        background = Color(0xFFFAF5EF),
        onBackground = Color(0xFF231B14),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF231B14),
        surfaceVariant = Color(0xFFF0E6DA),
        onSurfaceVariant = Color(0xFF645446),
        surfaceContainerLow = Color(0xFFFDF9F4),
        surfaceContainer = Color(0xFFF4ECE2),
        surfaceContainerHigh = Color(0xFFECE2D5),
        outline = Color(0xFFD2C3B2),
        outlineVariant = Color(0xFFE6DACA),
        error = ErrorLight,
        errorContainer = ErrorContainerLight,
    )
    ThemePalette.PLUM -> lightColorScheme(
        primary = Color(0xFF5E3F8C),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFEBE1F8),
        onPrimaryContainer = Color(0xFF261243),
        secondary = Color(0xFF8C4C78),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFF7E0EF),
        onSecondaryContainer = Color(0xFF3E1331),
        tertiary = Color(0xFFB8791E),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFCEACF),
        onTertiaryContainer = Color(0xFF422600),
        background = Color(0xFFF7F4FA),
        onBackground = Color(0xFF1E1924),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF1E1924),
        surfaceVariant = Color(0xFFECE5F2),
        onSurfaceVariant = Color(0xFF5B5266),
        surfaceContainerLow = Color(0xFFFAF8FC),
        surfaceContainer = Color(0xFFF1ECF6),
        surfaceContainerHigh = Color(0xFFE8E1EF),
        outline = Color(0xFFCBC1D6),
        outlineVariant = Color(0xFFE0D8E8),
        error = ErrorLight,
        errorContainer = ErrorContainerLight,
    )
    ThemePalette.MONO -> lightColorScheme(
        primary = Color(0xFF23272E),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE4E7EC),
        onPrimaryContainer = Color(0xFF121418),
        secondary = Color(0xFF4E5664),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFEAEDF2),
        onSecondaryContainer = Color(0xFF1E222A),
        tertiary = Color(0xFF0E7C7B),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFCFF2F0),
        onTertiaryContainer = Color(0xFF053636),
        background = Color(0xFFF5F6F7),
        onBackground = Color(0xFF15171A),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF15171A),
        surfaceVariant = Color(0xFFE8EAEE),
        onSurfaceVariant = Color(0xFF535862),
        surfaceContainerLow = Color(0xFFFAFAFB),
        surfaceContainer = Color(0xFFEFF0F2),
        surfaceContainerHigh = Color(0xFFE5E7EB),
        outline = Color(0xFFC5C9D0),
        outlineVariant = Color(0xFFDDDFE4),
        error = ErrorLight,
        errorContainer = ErrorContainerLight,
    )
}

private fun buildDarkScheme(palette: ThemePalette): ColorScheme = when (palette) {
    ThemePalette.INDIGO -> darkColorScheme(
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
    ThemePalette.FOREST -> darkColorScheme(
        primary = Color(0xFF7AD6B3),
        onPrimary = Color(0xFF063827),
        primaryContainer = Color(0xFF144E3A),
        onPrimaryContainer = Color(0xFFCBF3E3),
        secondary = Color(0xFF9AC9B0),
        onSecondary = Color(0xFF0E3422),
        secondaryContainer = Color(0xFF214A36),
        onSecondaryContainer = Color(0xFFD1EBDD),
        tertiary = Color(0xFFEFC47B),
        onTertiary = Color(0xFF472B00),
        tertiaryContainer = Color(0xFF613E07),
        onTertiaryContainer = Color(0xFFFFE5B8),
        background = Color(0xFF0D1411),
        onBackground = Color(0xFFE6EFEA),
        surface = Color(0xFF131C18),
        onSurface = Color(0xFFE6EFEA),
        surfaceVariant = Color(0xFF1F2B25),
        onSurfaceVariant = Color(0xFF9AB0A3),
        surfaceContainerLow = Color(0xFF101815),
        surfaceContainer = Color(0xFF18221D),
        surfaceContainerHigh = Color(0xFF212D27),
        outline = Color(0xFF394A41),
        outlineVariant = Color(0xFF25322B),
        error = ErrorDark,
        errorContainer = ErrorContainerDark,
    )
    ThemePalette.OCEAN -> darkColorScheme(
        primary = Color(0xFF72CEE8),
        onPrimary = Color(0xFF003546),
        primaryContainer = Color(0xFF084B61),
        onPrimaryContainer = Color(0xFFC9EEFA),
        secondary = Color(0xFF8BC4E8),
        onSecondary = Color(0xFF03314D),
        secondaryContainer = Color(0xFF154769),
        onSecondaryContainer = Color(0xFFD1E9FA),
        tertiary = Color(0xFFFFB28B),
        onTertiary = Color(0xFF542006),
        tertiaryContainer = Color(0xFF703112),
        onTertiaryContainer = Color(0xFFFFDEC9),
        background = Color(0xFF0B1217),
        onBackground = Color(0xFFE6EFF5),
        surface = Color(0xFF121B22),
        onSurface = Color(0xFFE6EFF5),
        surfaceVariant = Color(0xFF1D2933),
        onSurfaceVariant = Color(0xFF9BB0BF),
        surfaceContainerLow = Color(0xFF0F171D),
        surfaceContainer = Color(0xFF17222B),
        surfaceContainerHigh = Color(0xFF202E39),
        outline = Color(0xFF384956),
        outlineVariant = Color(0xFF23303B),
        error = ErrorDark,
        errorContainer = ErrorContainerDark,
    )
    ThemePalette.AMBER -> darkColorScheme(
        primary = Color(0xFFFFB47B),
        onPrimary = Color(0xFF4F2200),
        primaryContainer = Color(0xFF6B3208),
        onPrimaryContainer = Color(0xFFFFDFC7),
        secondary = Color(0xFFD8BC9B),
        onSecondary = Color(0xFF3A2610),
        secondaryContainer = Color(0xFF52381C),
        onSecondaryContainer = Color(0xFFF6E4CE),
        tertiary = Color(0xFF75D4CE),
        onTertiary = Color(0xFF003734),
        tertiaryContainer = Color(0xFF0E4F4B),
        onTertiaryContainer = Color(0xFFC4F2EE),
        background = Color(0xFF14100C),
        onBackground = Color(0xFFF2EAE2),
        surface = Color(0xFF1D1712),
        onSurface = Color(0xFFF2EAE2),
        surfaceVariant = Color(0xFF2A211A),
        onSurfaceVariant = Color(0xFFB5A495),
        surfaceContainerLow = Color(0xFF19130E),
        surfaceContainer = Color(0xFF231C16),
        surfaceContainerHigh = Color(0xFF2E251D),
        outline = Color(0xFF4A3D32),
        outlineVariant = Color(0xFF332920),
        error = ErrorDark,
        errorContainer = ErrorContainerDark,
    )
    ThemePalette.PLUM -> darkColorScheme(
        primary = Color(0xFFCBB1F5),
        onPrimary = Color(0xFF2E1559),
        primaryContainer = Color(0xFF432A6E),
        onPrimaryContainer = Color(0xFFEBDFFF),
        secondary = Color(0xFFE8B0D5),
        onSecondary = Color(0xFF4B1A3C),
        secondaryContainer = Color(0xFF642D52),
        onSecondaryContainer = Color(0xFFFCDCF0),
        tertiary = Color(0xFFF5C67D),
        onTertiary = Color(0xFF4A2B00),
        tertiaryContainer = Color(0xFF663F08),
        onTertiaryContainer = Color(0xFFFFE7C2),
        background = Color(0xFF110D17),
        onBackground = Color(0xFFEEEAF5),
        surface = Color(0xFF191421),
        onSurface = Color(0xFFEEEAF5),
        surfaceVariant = Color(0xFF261F31),
        onSurfaceVariant = Color(0xFFADA3BC),
        surfaceContainerLow = Color(0xFF15101D),
        surfaceContainer = Color(0xFF1F1929),
        surfaceContainerHigh = Color(0xFF292236),
        outline = Color(0xFF443B54),
        outlineVariant = Color(0xFF2E263B),
        error = ErrorDark,
        errorContainer = ErrorContainerDark,
    )
    ThemePalette.MONO -> darkColorScheme(
        primary = Color(0xFFE2E5EB),
        onPrimary = Color(0xFF14161A),
        primaryContainer = Color(0xFF2E333D),
        onPrimaryContainer = Color(0xFFF2F4F7),
        secondary = Color(0xFFB5BCC7),
        onSecondary = Color(0xFF1E2229),
        secondaryContainer = Color(0xFF343943),
        onSecondaryContainer = Color(0xFFE8EBF0),
        tertiary = Color(0xFF68D3CE),
        onTertiary = Color(0xFF003736),
        tertiaryContainer = Color(0xFF0B4F4E),
        onTertiaryContainer = Color(0xFFC0F4F1),
        background = Color(0xFF0D0E10),
        onBackground = Color(0xFFECEEF1),
        surface = Color(0xFF15171A),
        onSurface = Color(0xFFECEEF1),
        surfaceVariant = Color(0xFF212429),
        onSurfaceVariant = Color(0xFFA0A5AE),
        surfaceContainerLow = Color(0xFF111316),
        surfaceContainer = Color(0xFF1B1E22),
        surfaceContainerHigh = Color(0xFF24282E),
        outline = Color(0xFF3C4048),
        outlineVariant = Color(0xFF282B31),
        error = ErrorDark,
        errorContainer = ErrorContainerDark,
    )
}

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
    themePalette: ThemePalette = ThemePalette.INDIGO,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colorScheme = if (darkTheme) buildDarkScheme(themePalette) else buildLightScheme(themePalette)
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
