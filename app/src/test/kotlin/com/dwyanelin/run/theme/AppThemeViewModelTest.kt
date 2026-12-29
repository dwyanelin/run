package com.dwyanelin.run.theme

import app.cash.turbine.test
import com.dwyanelin.run.core.domain.model.AppThemeMode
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
        val flow = MutableStateFlow(AppThemeMode.default())

        override fun observeThemeMode(): Flow<AppThemeMode> = flow

        override suspend fun getThemeMode(): AppThemeMode = flow.value

        override suspend fun setThemeMode(mode: AppThemeMode) {
            flow.value = mode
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
    fun `exposes reactive theme mode updates from repository`() = runTest {
        val repo = FakeThemePreferenceRepository()
        val viewModel = AppThemeViewModel(repo)

        viewModel.themeMode.test {
            assertEquals(AppThemeMode.SYSTEM, awaitItem())

            repo.setThemeMode(AppThemeMode.LIGHT)
            runCurrent()
            assertEquals(AppThemeMode.LIGHT, awaitItem())

            repo.setThemeMode(AppThemeMode.DARK)
            runCurrent()
            assertEquals(AppThemeMode.DARK, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
