package com.dwyanelin.run.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

public val PureRunBackground: Color = Color(0xFF0E1116)
public val PureRunSurface: Color = Color(0xFF161B22)
public val PureRunSurfaceContainer: Color = Color(0xFF1F2630)
public val PureRunRunningAccent: Color = Color(0xFFA8FF60)
public val PureRunWalkingAccent: Color = Color(0xFFFFB74D)

private val PureRunDarkColorScheme = darkColorScheme(
    primary = PureRunRunningAccent,
    onPrimary = Color(0xFF0A1400),
    secondary = PureRunWalkingAccent,
    onSecondary = Color(0xFF261600),
    background = PureRunBackground,
    onBackground = Color(0xFFF0F6FC),
    surface = PureRunSurface,
    onSurface = Color(0xFFF0F6FC),
    surfaceVariant = PureRunSurfaceContainer,
    onSurfaceVariant = Color(0xFFB1BAC4)
)

@Composable
public fun PureRunTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PureRunDarkColorScheme,
        content = content
    )
}
