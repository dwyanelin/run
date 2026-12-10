package com.dwyanelin.run.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.dwyanelin.run.BuildConfig
import com.dwyanelin.run.feature.history.HistoryRoute
import com.dwyanelin.run.feature.history.SummaryRoute
import com.dwyanelin.run.feature.history.SummaryViewModel
import com.dwyanelin.run.feature.run.RunRoute
import com.dwyanelin.run.feature.settings.SettingsRoute

private const val ROUTE_RUN = "run"
private const val ROUTE_HISTORY = "history"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_SUMMARY = "summary/{${SummaryViewModel.ARG_SESSION_ID}}"

@Composable
public fun PureRunNavHost(
    modifier: Modifier = Modifier,
    updateStatusText: String? = null,
    isCheckingUpdate: Boolean = false,
    onCheckUpdateClicked: () -> Unit = {}
) {
    val navController = rememberNavController()
    val versionDisplay = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"

    NavHost(
        navController = navController,
        startDestination = ROUTE_RUN,
        modifier = modifier
    ) {
        composable(ROUTE_RUN) {
            RunRoute(
                onNavigateToHistory = { navController.navigate(ROUTE_HISTORY) },
                onNavigateToSettings = { navController.navigate(ROUTE_SETTINGS) },
                onNavigateToSummary = { sessionId ->
                    navController.navigate("summary/$sessionId")
                }
            )
        }
        composable(ROUTE_HISTORY) {
            HistoryRoute(
                onBack = { navController.popBackStack() },
                onOpenSummary = { sessionId ->
                    navController.navigate("summary/$sessionId")
                }
            )
        }
        composable(
            route = ROUTE_SUMMARY,
            arguments = listOf(
                navArgument(SummaryViewModel.ARG_SESSION_ID) {
                    type = NavType.StringType
                }
            )
        ) {
            SummaryRoute(
                onBack = { navController.popBackStack() }
            )
        }
        composable(ROUTE_SETTINGS) {
            SettingsRoute(
                versionDisplayText = versionDisplay,
                updateStatusText = updateStatusText,
                isCheckingUpdate = isCheckingUpdate,
                onCheckUpdateClicked = onCheckUpdateClicked,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
