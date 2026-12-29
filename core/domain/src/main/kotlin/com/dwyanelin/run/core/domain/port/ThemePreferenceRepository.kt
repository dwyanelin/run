package com.dwyanelin.run.core.domain.port

import com.dwyanelin.run.core.domain.model.AppThemeMode
import kotlinx.coroutines.flow.Flow

public interface ThemePreferenceRepository {
    public fun observeThemeMode(): Flow<AppThemeMode>

    public suspend fun getThemeMode(): AppThemeMode

    public suspend fun setThemeMode(mode: AppThemeMode)
}
