package com.dwyanelin.run.theme

import app.cash.turbine.test
import com.dwyanelin.run.core.domain.model.AppThemeMode
import com.dwyanelin.run.core.domain.model.ThemeConfig
import com.dwyanelin.run.core.domain.port.ThemePreferenceRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppThemeViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    private class FakeThemePreferenceRepository : ThemePreferenceRepository {
        val flow = MutableStateFlow(ThemeConfig.default())

        override fun observeThemeConfig(): Flow<ThemeConfig> = flow

        override suspend fun getThemeConfig(): ThemeConfig = flow.value

        override suspend fun updateThemeConfig(config: ThemeConfig) {
            flow.value = config
        }
    }

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `exposes reactive theme config updates from repository`() = runTest {
        val repo = FakeThemePreferenceRepository()
        val viewModel = AppThemeViewModel(repo)

        viewModel.themeConfig.test {
            assertEquals(ThemeConfig.default(), awaitItem())

            val lightDynamic = ThemeConfig(AppThemeMode.LIGHT, dynamicColorEnabled = true)
            repo.updateThemeConfig(lightDynamic)
            runCurrent()
            assertEquals(lightDynamic, awaitItem())

            val darkBrand = ThemeConfig(AppThemeMode.DARK, dynamicColorEnabled = false)
            repo.updateThemeConfig(darkBrand)
            runCurrent()
            assertEquals(darkBrand, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
