package com.dwyanelin.run.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

public val PureRunBackground: Color = Color(0xFF0E1116)
public val PureRunSurface: Color = Color(0xFF161B22)
public val PureRunSurfaceContainer: Color = Color(0xFF1F2630)
public val PureRunSurfaceHigh: Color = Color(0xFF28313D)
public val PureRunRunningAccent: Color = Color(0xFFA8FF60)
public val PureRunWalkingAccent: Color = Color(0xFFFFB74D)
public val PureRunDangerAccent: Color = Color(0xFFFF5252)
public val PureRunOnSurfacePrimary: Color = Color(0xFFF0F6FC)
public val PureRunOnSurfaceSecondary: Color = Color(0xFFB1BAC4)

private val PureRunDarkColorScheme = darkColorScheme(
    primary = PureRunRunningAccent,
    onPrimary = Color(0xFF0A1400),
    primaryContainer = Color(0xFF1F350B),
    onPrimaryContainer = PureRunRunningAccent,
    secondary = PureRunWalkingAccent,
    onSecondary = Color(0xFF261600),
    secondaryContainer = Color(0xFF38270B),
    onSecondaryContainer = PureRunWalkingAccent,
    error = PureRunDangerAccent,
    onError = Color(0xFF280003),
    background = PureRunBackground,
    onBackground = PureRunOnSurfacePrimary,
    surface = PureRunSurface,
    onSurface = PureRunOnSurfacePrimary,
    surfaceVariant = PureRunSurfaceContainer,
    onSurfaceVariant = PureRunOnSurfaceSecondary,
    surfaceContainer = PureRunSurfaceContainer,
    surfaceContainerHigh = PureRunSurfaceHigh,
    outline = Color(0xFF303844)
)

@Composable
public fun PureRunTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PureRunDarkColorScheme,
        typography = PureRunTypography,
        content = content
    )
}
