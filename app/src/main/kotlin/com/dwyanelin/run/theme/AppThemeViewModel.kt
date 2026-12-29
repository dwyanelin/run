package com.dwyanelin.run.theme

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dwyanelin.run.core.domain.model.ThemeConfig
import com.dwyanelin.run.core.domain.port.ThemePreferenceRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
public class AppThemeViewModel @Inject constructor(
    themePreferenceRepository: ThemePreferenceRepository
) : ViewModel() {
    public val themeConfig: StateFlow<ThemeConfig> = themePreferenceRepository
        .observeThemeConfig()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = ThemeConfig.default()
        )

    private companion object {
        private const val STOP_TIMEOUT_MILLIS: Long = 5_000L
    }
}
