package com.dwyanelin.run.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.dwyanelin.run.feature.history.HistoryRoute
import com.dwyanelin.run.feature.run.RunRoute
import com.dwyanelin.run.feature.settings.SettingsRoute

private const val ROUTE_RUN = "run"
private const val ROUTE_HISTORY = "history"
private const val ROUTE_SETTINGS = "settings"
private const val ARG_SESSION_ID = "sessionId"
private const val ROUTE_SUMMARY = "summary/{$ARG_SESSION_ID}"

@Composable
public fun PureRunNavHost(modifier: Modifier = Modifier) {
    val navController = rememberNavController()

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
            HistoryRoute()
        }
        composable(
            route = ROUTE_SUMMARY,
            arguments = listOf(navArgument(ARG_SESSION_ID) { type = NavType.StringType })
        ) {
            HistoryRoute()
        }
        composable(ROUTE_SETTINGS) {
            SettingsRoute()
        }
    }
}
