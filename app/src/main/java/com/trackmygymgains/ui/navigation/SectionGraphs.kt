package com.trackmygymgains.ui.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.navArgument
import com.trackmygymgains.ui.day.DayDetailRoute
import com.trackmygymgains.ui.day.DayDetailViewModel
import com.trackmygymgains.ui.history.HistoryRoute
import com.trackmygymgains.ui.home.HomeRoute
import com.trackmygymgains.ui.importplan.ImportRoute
import com.trackmygymgains.ui.settings.SettingsRoute
import com.trackmygymgains.ui.summary.SummaryRoute
import com.trackmygymgains.ui.summary.SummaryViewModel
import com.trackmygymgains.ui.workout.WorkoutTabRoute

private val summaryArguments =
    listOf(navArgument(SummaryViewModel.SESSION_ID_ARG) { type = NavType.LongType })

/** Opens the import screen in the settings section, with the settings root beneath it. */
private fun NavHostController.openImport() {
    openSectionRoot(Section.SETTINGS)
    navigate(Routes.IMPORT) { launchSingleTop = true }
}

internal fun NavGraphBuilder.planGraph(navController: NavHostController) {
    navigation(startDestination = Routes.HOME, route = Section.PLAN.graph) {
        composable(Routes.HOME) {
            HomeRoute(
                onImport = navController::openImport,
                onOpenWorkout = { navController.openSectionRoot(Section.WORKOUT) },
                onOpenDay = { dayId -> navController.navigate(Routes.day(dayId)) { launchSingleTop = true } },
            )
        }
        composable(
            route = Routes.DAY,
            arguments = listOf(navArgument(DayDetailViewModel.DAY_ID_ARG) { type = NavType.LongType }),
        ) {
            DayDetailRoute(
                onBack = { navController.popBackStack() },
                onOpenWorkout = {
                    // The plan section is left at its root.
                    navController.popBackStack(Routes.HOME, inclusive = false)
                    navController.openSectionRoot(Section.WORKOUT)
                },
            )
        }
    }
}

internal fun NavGraphBuilder.workoutGraph(navController: NavHostController) {
    navigation(startDestination = Routes.WORKOUT, route = Section.WORKOUT.graph) {
        composable(Routes.WORKOUT) {
            WorkoutTabRoute(
                onImport = navController::openImport,
                onFinished = { sessionId ->
                    val onRoot = navController.currentDestination?.route == Routes.WORKOUT
                    if (onRoot) navController.navigate(Routes.workoutSummary(sessionId))
                    onRoot
                },
            )
        }
        composable(route = Routes.WORKOUT_SUMMARY, arguments = summaryArguments) {
            SummaryRoute(onHome = { navController.popBackStack(Routes.WORKOUT, inclusive = false) })
        }
    }
}

internal fun NavGraphBuilder.historyGraph(navController: NavHostController) {
    navigation(startDestination = Routes.HISTORY, route = Section.HISTORY.graph) {
        composable(Routes.HISTORY) {
            HistoryRoute(
                onOpenSummary = { sessionId -> navController.navigate(Routes.historySummary(sessionId)) },
            )
        }
        composable(route = Routes.HISTORY_SUMMARY, arguments = summaryArguments) {
            SummaryRoute(
                fromHistory = true,
                onHome = { navController.popBackStack(Routes.HISTORY, inclusive = false) },
            )
        }
    }
}

internal fun NavGraphBuilder.settingsGraph(navController: NavHostController, showMessage: (String) -> Unit) {
    navigation(startDestination = Routes.SETTINGS, route = Section.SETTINGS.graph) {
        composable(Routes.SETTINGS) {
            SettingsRoute(onImport = { navController.navigate(Routes.IMPORT) { launchSingleTop = true } })
        }
        composable(Routes.IMPORT) {
            ImportRoute(
                canNavigateBack = true,
                onBack = { navController.popBackStack() },
                onImported = { message ->
                    showMessage(message)
                    navController.popBackStack(Routes.SETTINGS, inclusive = false)
                    navController.openSectionRoot(Section.PLAN)
                },
            )
        }
    }
}
