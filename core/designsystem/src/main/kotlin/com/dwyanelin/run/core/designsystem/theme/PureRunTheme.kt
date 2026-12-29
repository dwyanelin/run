package com.dwyanelin.run.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// Dark OLED Cool-Slate Palette
private val DarkBackground: Color = Color(0xFF0E1116)
private val DarkSurface: Color = Color(0xFF161B22)
private val DarkSurfaceContainer: Color = Color(0xFF1F2630)
private val DarkSurfaceHigh: Color = Color(0xFF28313D)
private val DarkRunningAccent: Color = Color(0xFFA8FF60)
private val DarkWalkingAccent: Color = Color(0xFFFFB74D)
private val DarkDangerAccent: Color = Color(0xFFFF5252)
private val DarkOnSurfacePrimary: Color = Color(0xFFF0F6FC)
private val DarkOnSurfaceSecondary: Color = Color(0xFFB1BAC4)
private val DarkOutline: Color = Color(0xFF303844)
private val DarkOutlineVariant: Color = Color(0xFF242B35)

// Light Outdoor High-Contrast Cool-Neutral Palette (WCAG AA+ >= 4.5:1)
private val LightBackground: Color = Color(0xFFF6F8FA)
private val LightSurface: Color = Color(0xFFFFFFFF)
private val LightSurfaceContainer: Color = Color(0xFFEAEEF3)
private val LightSurfaceHigh: Color = Color(0xFFDFE5EC)
private val LightRunningAccent: Color = Color(0xFF157A2E)
private val LightWalkingAccent: Color = Color(0xFFB45309)
private val LightDangerAccent: Color = Color(0xFFC62828)
private val LightOnSurfacePrimary: Color = Color(0xFF0F172A)
private val LightOnSurfaceSecondary: Color = Color(0xFF475569)
private val LightOutline: Color = Color(0xFFCBD5E1)
private val LightOutlineVariant: Color = Color(0xFFE2E8F0)

@Immutable
public data class PureRunSemanticColors(
    val runningAccent: Color,
    val walkingAccent: Color,
    val dangerAccent: Color
)

private val DarkSemanticColors = PureRunSemanticColors(
    runningAccent = DarkRunningAccent,
    walkingAccent = DarkWalkingAccent,
    dangerAccent = DarkDangerAccent
)

private val LightSemanticColors = PureRunSemanticColors(
    runningAccent = LightRunningAccent,
    walkingAccent = LightWalkingAccent,
    dangerAccent = LightDangerAccent
)

private val PureRunDarkColorScheme = darkColorScheme(
    primary = DarkRunningAccent,
    onPrimary = Color(0xFF0A1400),
    primaryContainer = Color(0xFF1F350B),
    onPrimaryContainer = DarkRunningAccent,
    secondary = DarkWalkingAccent,
    onSecondary = Color(0xFF261600),
    secondaryContainer = Color(0xFF38270B),
    onSecondaryContainer = DarkWalkingAccent,
    error = DarkDangerAccent,
    onError = Color(0xFF280003),
    background = DarkBackground,
    onBackground = DarkOnSurfacePrimary,
    surface = DarkSurface,
    onSurface = DarkOnSurfacePrimary,
    surfaceVariant = DarkSurfaceContainer,
    onSurfaceVariant = DarkOnSurfaceSecondary,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceHigh,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant
)

private val PureRunLightColorScheme = lightColorScheme(
    primary = LightRunningAccent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCFCE7),
    onPrimaryContainer = Color(0xFF0B4619),
    secondary = LightWalkingAccent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFEF3C7),
    onSecondaryContainer = Color(0xFF78350F),
    error = LightDangerAccent,
    onError = Color.White,
    background = LightBackground,
    onBackground = LightOnSurfacePrimary,
    surface = LightSurface,
    onSurface = LightOnSurfacePrimary,
    surfaceVariant = LightSurfaceContainer,
    onSurfaceVariant = LightOnSurfaceSecondary,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceHigh,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant
)

public val LocalPureRunIsDarkTheme: ProvidableCompositionLocal<Boolean> =
    staticCompositionLocalOf { true }

public val LocalPureRunSemanticColors: ProvidableCompositionLocal<PureRunSemanticColors> =
    staticCompositionLocalOf { DarkSemanticColors }

@Composable
public fun PureRunTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> PureRunDarkColorScheme
        else -> PureRunLightColorScheme
    }
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors
    CompositionLocalProvider(
        LocalPureRunIsDarkTheme provides darkTheme,
        LocalPureRunSemanticColors provides semanticColors
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PureRunTypography,
            content = content
        )
    }
}
