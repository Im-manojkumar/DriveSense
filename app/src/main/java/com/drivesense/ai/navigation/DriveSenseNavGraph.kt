package com.drivesense.ai.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.drivesense.ai.ui.dashboard.DashboardScreen
import com.drivesense.ai.ui.history.HistoryScreen
import com.drivesense.ai.ui.history.TripSummaryScreen
import com.drivesense.ai.ui.monitoring.MonitoringScreen
import com.drivesense.ai.ui.onboarding.OnboardingScreen
import com.drivesense.ai.ui.settings.SettingsScreen
import com.drivesense.ai.ui.splash.SplashScreen

@Composable
fun DriveSenseNavGraph() {
    val nav = rememberNavController()

    NavHost(navController = nav, startDestination = Routes.SPLASH) {
        composable(Routes.SPLASH) {
            SplashScreen(onFinished = { onboardingDone ->
                nav.navigate(if (onboardingDone) Routes.DASHBOARD else Routes.ONBOARDING) {
                    popUpTo(Routes.SPLASH) { inclusive = true }
                }
            })
        }
        composable(Routes.ONBOARDING) {
            OnboardingScreen(onFinished = {
                nav.navigate(Routes.DASHBOARD) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
            })
        }
        composable(Routes.DASHBOARD) {
            DashboardScreen(
                onStartMonitoring = { nav.navigate(Routes.MONITORING) },
                onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                onOpenHistory = { nav.navigate(Routes.HISTORY) },
                onOpenTrip = { id -> nav.navigate(Routes.tripSummary(id)) },
            )
        }
        composable(Routes.HISTORY) {
            HistoryScreen(onBack = { nav.popBackStack() }, onOpenTrip = { id -> nav.navigate(Routes.tripSummary(id)) })
        }
        composable(
            Routes.TRIP_SUMMARY,
            arguments = listOf(navArgument(Routes.TRIP_ARG) { type = NavType.LongType }),
        ) {
            TripSummaryScreen(onBack = { nav.popBackStack() })
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(onBack = { nav.popBackStack() })
        }
        composable(Routes.MONITORING) {
            MonitoringScreen(onFinished = { tripId ->
                if (tripId != null) {
                    nav.navigate(Routes.tripSummary(tripId)) { popUpTo(Routes.MONITORING) { inclusive = true } }
                } else {
                    nav.popBackStack()
                }
            })
        }
    }
}
