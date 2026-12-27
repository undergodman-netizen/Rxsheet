package com.example.ui.theme

import android.provider.Settings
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.model.AppThemePreference

enum class RxThemeMode(val label: String, val subtitle: String) {
    SYSTEM("System", "Automatic"),
    LIGHT("Light", "Daylight"),
    DARK("Dark", "Low-light")
}

fun AppThemePreference.toRxThemeMode(): RxThemeMode = when (this) {
    AppThemePreference.SYSTEM -> RxThemeMode.SYSTEM
    AppThemePreference.LIGHT -> RxThemeMode.LIGHT
    AppThemePreference.DARK -> RxThemeMode.DARK
}

fun RxThemeMode.toAppThemePreference(): AppThemePreference = when (this) {
    RxThemeMode.SYSTEM -> AppThemePreference.SYSTEM
    RxThemeMode.LIGHT -> AppThemePreference.LIGHT
    RxThemeMode.DARK -> AppThemePreference.DARK
}

@Immutable
data class RxGlassTokens(
    val canvasTop: Color,
    val canvasBottom: Color,
    val cardSurface: Color,
    val elevatedSurface: Color,
    val cardBorder: Color,
    val highlightBorder: Color,
    val cardShadowElevation: Dp
) {
    val canvasBrush: Brush
        get() = Brush.verticalGradient(listOf(canvasTop, canvasBottom))
}

@Immutable
data class RxSheetExtendedColors(
    val subtleOutline: Color,
    val selectedSurface: Color,
    val neutralInkSecondary: Color,
    val neutralInkMuted: Color,
    val successContainer: Color,
    val successContent: Color,
    val successBorder: Color,
    val warningContainer: Color,
    val warningContent: Color,
    val warningBorder: Color,
    val emergencyContainer: Color,
    val emergencyContent: Color,
    val emergencyBorder: Color,
    val infoContainer: Color,
    val infoContent: Color,
    val infoBorder: Color,
    val disabledContainer: Color,
    val disabledContent: Color,
    val discontinuedContainer: Color,
    val discontinuedContent: Color,
    val savingsContainer: Color,
    val savingsContent: Color,
    val selectedRowTint: Color
) {
    val inkSecondary: Color get() = neutralInkSecondary
    val inkMuted: Color get() = neutralInkMuted
    val verifiedMint: Color get() = successContainer
    val verifiedGreen: Color get() = successContent
    val amberContainer: Color get() = warningContainer
    val amberAccent: Color get() = warningContent
    val dangerTint: Color get() = emergencyContainer
}

private val LightColorScheme: ColorScheme = lightColorScheme(
    primary = SurgicalForestPrimary,
    onPrimary = SurgicalForestOnPrimary,
    primaryContainer = SurgicalForestPrimaryContainer,
    onPrimaryContainer = SurgicalForestOnPrimaryContainer,
    secondary = ArchitecturalStoneSecondary,
    onSecondary = ArchitecturalStoneOnSecondary,
    secondaryContainer = ArchitecturalStoneSecondaryContainer,
    onSecondaryContainer = ArchitecturalStoneOnSecondaryContainer,
    tertiary = ArchitecturalStoneTertiary,
    onTertiary = ArchitecturalStoneOnTertiary,
    tertiaryContainer = ArchitecturalStoneTertiaryContainer,
    onTertiaryContainer = ArchitecturalStoneOnTertiaryContainer,
    background = ArchitecturalStoneCanvas,
    onBackground = ArchitecturalCarbonMainText,
    surface = ArchitecturalStoneSurface,
    onSurface = ArchitecturalCarbonMainText,
    surfaceVariant = ArchitecturalStoneSurfaceVariant,
    onSurfaceVariant = ArchitecturalCarbonSecondaryText,
    surfaceContainerLowest = ArchitecturalStoneSurface,
    surfaceContainerLow = ArchitecturalStoneSurfaceRecessed,
    surfaceContainer = ArchitecturalStoneSurface,
    surfaceContainerHigh = ArchitecturalStoneSurface,
    surfaceContainerHighest = ArchitecturalStoneSurfaceVariant,
    outline = ArchitecturalStoneOutline,
    outlineVariant = ArchitecturalStoneSubtleOutline,
    error = ClinicalErrorLight,
    onError = ClinicalOnErrorLight,
    errorContainer = ClinicalErrorContainerLight,
    onErrorContainer = ClinicalOnErrorContainerLight
)

private val DarkColorScheme: ColorScheme = darkColorScheme(
    primary = SageForestPrimary,
    onPrimary = SageForestOnPrimary,
    primaryContainer = SageForestPrimaryContainer,
    onPrimaryContainer = SageForestOnPrimaryContainer,
    secondary = MatteCarbonSecondary,
    onSecondary = MatteCarbonOnSecondary,
    secondaryContainer = MatteCarbonSecondaryContainer,
    onSecondaryContainer = MatteCarbonOnSecondaryContainer,
    tertiary = MatteCarbonTertiary,
    onTertiary = MatteCarbonOnTertiary,
    tertiaryContainer = MatteCarbonTertiaryContainer,
    onTertiaryContainer = MatteCarbonOnTertiaryContainer,
    background = MatteCarbonCanvas,
    onBackground = MatteCarbonMainText,
    surface = MatteCarbonSurface,
    onSurface = MatteCarbonMainText,
    surfaceVariant = MatteCarbonSurfaceVariant,
    onSurfaceVariant = MatteCarbonSecondaryText,
    surfaceContainerLowest = MatteCarbonSurface,
    surfaceContainerLow = MatteCarbonSurfaceElevated,
    surfaceContainer = MatteCarbonSurface,
    surfaceContainerHigh = MatteCarbonSurfaceElevated,
    surfaceContainerHighest = MatteCarbonSurfaceVariant,
    outline = MatteCarbonOutline,
    outlineVariant = MatteCarbonSubtleOutline,
    error = ClinicalErrorDark,
    onError = ClinicalOnErrorDark,
    errorContainer = ClinicalErrorContainerDark,
    onErrorContainer = ClinicalOnErrorContainerDark
)

private val LightClinicalExtendedColors = RxSheetExtendedColors(
    subtleOutline = ArchitecturalStoneSubtleOutline,
    selectedSurface = ArchitecturalStoneSelectedSurface,
    neutralInkSecondary = ArchitecturalCarbonSecondaryText,
    neutralInkMuted = ArchitecturalCarbonMutedText,
    successContainer = ClinicalSuccessContainerLight,
    successContent = ClinicalSuccessContentLight,
    successBorder = ClinicalSuccessBorderLight,
    warningContainer = ClinicalWarningContainerLight,
    warningContent = ClinicalWarningContentLight,
    warningBorder = ClinicalWarningBorderLight,
    emergencyContainer = ClinicalErrorContainerLight,
    emergencyContent = ClinicalErrorLight,
    emergencyBorder = ClinicalErrorBorderLight,
    infoContainer = ClinicalInfoContainerLight,
    infoContent = ClinicalInfoContentLight,
    infoBorder = ClinicalInfoBorderLight,
    disabledContainer = ClinicalDisabledContainerLight,
    disabledContent = ClinicalDisabledContentLight,
    discontinuedContainer = ClinicalDisabledContainerLight,
    discontinuedContent = ClinicalDisabledContentLight,
    savingsContainer = ClinicalSuccessContainerLight,
    savingsContent = ClinicalSuccessContentLight,
    selectedRowTint = ArchitecturalStoneSelectedSurface
)

private val DarkClinicalExtendedColors = RxSheetExtendedColors(
    subtleOutline = MatteCarbonSubtleOutline,
    selectedSurface = MatteCarbonSelectedSurface,
    neutralInkSecondary = MatteCarbonSecondaryText,
    neutralInkMuted = MatteCarbonMutedText,
    successContainer = ClinicalSuccessContainerDark,
    successContent = ClinicalSuccessContentDark,
    successBorder = ClinicalSuccessBorderDark,
    warningContainer = ClinicalWarningContainerDark,
    warningContent = ClinicalWarningContentDark,
    warningBorder = ClinicalWarningBorderDark,
    emergencyContainer = ClinicalErrorContainerDark,
    emergencyContent = ClinicalErrorDark,
    emergencyBorder = ClinicalErrorBorderDark,
    infoContainer = ClinicalInfoContainerDark,
    infoContent = ClinicalInfoContentDark,
    infoBorder = ClinicalInfoBorderDark,
    disabledContainer = ClinicalDisabledContainerDark,
    disabledContent = ClinicalDisabledContentDark,
    discontinuedContainer = ClinicalDisabledContainerDark,
    discontinuedContent = ClinicalDisabledContentDark,
    savingsContainer = ClinicalSuccessContainerDark,
    savingsContent = ClinicalSuccessContentDark,
    selectedRowTint = MatteCarbonSelectedSurface
)

private val LightRxGlassTokens = RxGlassTokens(
    canvasTop = ArchitecturalStoneCanvas,
    canvasBottom = ArchitecturalStoneCanvas,
    cardSurface = ArchitecturalStoneSurface,
    elevatedSurface = ArchitecturalStoneSurface,
    cardBorder = ArchitecturalStoneOutline,
    highlightBorder = SurgicalForestPrimary,
    cardShadowElevation = 0.dp
)

private val DarkRxGlassTokens = RxGlassTokens(
    canvasTop = MatteCarbonCanvas,
    canvasBottom = MatteCarbonCanvas,
    cardSurface = MatteCarbonSurface,
    elevatedSurface = MatteCarbonSurfaceElevated,
    cardBorder = MatteCarbonOutline,
    highlightBorder = SageForestPrimary,
    cardShadowElevation = 0.dp
)

val LocalRxSheetColors = staticCompositionLocalOf { LightClinicalExtendedColors }
val LocalRxGlassTokens = staticCompositionLocalOf { LightRxGlassTokens }
val LocalReduceMotion = staticCompositionLocalOf { false }

object RxSpacing {
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 20.dp
    val xxl: Dp = 24.dp
    val xxxl: Dp = 32.dp
}

object RxCorners {
    val SmallControl = RoundedCornerShape(6.dp)
    val Input = RoundedCornerShape(8.dp)
    val Panel = RoundedCornerShape(10.dp)
    val Card = Panel
    val Sheet = RoundedCornerShape(16.dp)
    val Pill = RoundedCornerShape(999.dp)
}

private val RxSheetShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(10.dp),
    extraLarge = RoundedCornerShape(16.dp)
)

@Composable
fun RxSheetTheme(
    themeMode: RxThemeMode = RxThemeMode.SYSTEM,
    darkTheme: Boolean = when (themeMode) {
        RxThemeMode.SYSTEM -> isSystemInDarkTheme()
        RxThemeMode.LIGHT -> false
        RxThemeMode.DARK -> true
    },
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val reduceMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extended = if (darkTheme) DarkClinicalExtendedColors else LightClinicalExtendedColors
    val glassTokens = if (darkTheme) DarkRxGlassTokens else LightRxGlassTokens

    CompositionLocalProvider(
        LocalRxSheetColors provides extended,
        LocalRxGlassTokens provides glassTokens,
        LocalReduceMotion provides reduceMotion
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = RxSheetTypography,
            shapes = RxSheetShapes,
            content = content
        )
    }
}

object RxTheme {
    val extended: RxSheetExtendedColors
        @Composable
        get() = LocalRxSheetColors.current

    val glass: RxGlassTokens
        @Composable
        get() = LocalRxGlassTokens.current

    val reduceMotion: Boolean
        @Composable
        get() = LocalReduceMotion.current
}
