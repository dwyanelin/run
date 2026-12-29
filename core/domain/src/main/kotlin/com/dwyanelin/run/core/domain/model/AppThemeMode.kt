package com.dwyanelin.run.core.domain.model

public enum class AppThemeMode {
    SYSTEM,
    LIGHT,
    DARK;

    public fun resolveDarkTheme(isSystemInDarkTheme: Boolean): Boolean = when (this) {
        SYSTEM -> isSystemInDarkTheme
        LIGHT -> false
        DARK -> true
    }

    public companion object {
        public fun default(): AppThemeMode = SYSTEM
    }
}
