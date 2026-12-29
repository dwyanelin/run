package com.dwyanelin.run.core.domain.model

public class ThemeConfig(
    public val themeMode: AppThemeMode,
    public val dynamicColorEnabled: Boolean
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ThemeConfig) return false
        return themeMode == other.themeMode &&
            dynamicColorEnabled == other.dynamicColorEnabled
    }

    override fun hashCode(): Int =
        HASH_MULTIPLIER * themeMode.hashCode() + dynamicColorEnabled.hashCode()

    public companion object {
        private const val HASH_MULTIPLIER: Int = 31

        public fun default(): ThemeConfig = ThemeConfig(
            themeMode = AppThemeMode.default(),
            dynamicColorEnabled = false
        )
    }
}
