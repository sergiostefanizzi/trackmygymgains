package com.trackmygymgains.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.trackmygymgains.TrackMyGymGainsApp
import com.trackmygymgains.ui.day.DayDetailViewModel
import com.trackmygymgains.ui.summary.SummaryViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

object Routes {
    const val HOME = "home"
    const val DAY = "day/{${DayDetailViewModel.DAY_ID_ARG}}"
    const val WORKOUT = "workout"
    const val WORKOUT_SUMMARY = "workout_summary/{${SummaryViewModel.SESSION_ID_ARG}}"
    const val HISTORY = "history"
    const val HISTORY_SUMMARY = "history_summary/{${SummaryViewModel.SESSION_ID_ARG}}"
    const val SETTINGS = "settings"
    const val IMPORT = "import"

    fun day(dayId: Long) = "day/$dayId"

    fun workoutSummary(sessionId: Long) = "workout_summary/$sessionId"

    fun historySummary(sessionId: Long) = "history_summary/$sessionId"
}

const val START_LOADING_TAG = "start_loading"

@Composable
fun AppNavHost() {
    val app = LocalContext.current.applicationContext as TrackMyGymGainsApp
    val workoutOpenFlow = remember {
        app.container.sessionRepository.observeOpenSession().map { it != null }.distinctUntilChanged()
    }
    val workoutOpen by workoutOpenFlow.collectAsStateWithLifecycle(initialValue = false)
    // Decided once, so later changes of the open session do not reset the graph.
    var startGraph by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        if (startGraph == null) {
            val open = app.container.sessionRepository.getOpenSession() != null
            startGraph = (if (open) Section.WORKOUT else Section.PLAN).graph
        }
    }
    val start = startGraph
    if (start == null) {
        Box(Modifier.fillMaxSize().testTag(START_LOADING_TAG), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val navController = rememberNavController()
    // Held here so that a message survives the navigation that follows it.
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val showMessage: (String) -> Unit = { message ->
        scope.launch { snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Long) }
    }
    // A message from the import must not cover the "Inizia allenamento" button of a day opened right after it.
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    LaunchedEffect(currentRoute) {
        if (currentRoute == Routes.DAY) snackbarHostState.currentSnackbarData?.dismiss()
    }
    // This scaffold owns the bottom bar and the navigation-bar inset; the screens handle the top ones.
    Scaffold(
        bottomBar = { AppBottomBar(navController, workoutOpen) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0.dp),
    ) { padding ->
        val bottom = PaddingValues(bottom = padding.calculateBottomPadding())
        NavHost(
            navController = navController,
            startDestination = start,
            // With the keyboard open only its part above the bottom bar is added.
            modifier = Modifier.fillMaxSize().padding(bottom).consumeWindowInsets(bottom).imePadding(),
        ) {
            planGraph(navController)
            workoutGraph(navController)
            historyGraph(navController)
            settingsGraph(navController, showMessage)
        }
    }
}
