package com.dwyanelin.run.core.domain.port

import com.dwyanelin.run.core.domain.model.ThemeConfig
import kotlinx.coroutines.flow.Flow

public interface ThemePreferenceRepository {
    public fun observeThemeConfig(): Flow<ThemeConfig>

    public suspend fun getThemeConfig(): ThemeConfig

    public suspend fun updateThemeConfig(config: ThemeConfig)
}
