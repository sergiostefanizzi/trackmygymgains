package com.trackmygymgains.ui.workout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trackmygymgains.R
import com.trackmygymgains.ui.common.NoPlanContent
import com.trackmygymgains.ui.home.DayCard
import com.trackmygymgains.ui.home.HomeUiState
import com.trackmygymgains.ui.home.HomeViewModel

object WorkoutTabTags {
    const val DAY_LIST = "workout_tab_days"
}

/**
 * Root of the workout section: the open workout, or the day list to start one.
 * [onFinished] opens the summary and returns false if it cannot do it now (the section is being left).
 */
@Composable
fun WorkoutTabRoute(
    onImport: () -> Unit,
    onFinished: (sessionId: Long) -> Boolean,
    viewModel: WorkoutTabViewModel = viewModel(factory = WorkoutTabViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Keeps the screen blank while the summary slides in, instead of flashing the day list.
    var leaving by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { leaving = false }
    LaunchedEffect(state) {
        val finished = state as? WorkoutTabState.Finished ?: return@LaunchedEffect
        if (onFinished(finished.sessionId)) {
            leaving = true
            viewModel.onSummaryOpened()
        }
    }
    if (leaving) return
    when (val current = state) {
        is WorkoutTabState.Open -> key(current.sessionId) { WorkoutRoute(current.sessionId) }
        WorkoutTabState.Idle -> StartWorkoutRoute(onImport)
        WorkoutTabState.Loading, is WorkoutTabState.Finished -> Unit
    }
}

/** Day list of the active plan; shares the start logic of the plan section. */
@Composable
private fun StartWorkoutRoute(
    onImport: () -> Unit,
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // The new session shows up through WorkoutTabViewModel: the events only need to be drained.
    LaunchedEffect(viewModel) {
        viewModel.sessionStarted.collect { }
    }
    StartWorkoutScreen(state = state, onImport = onImport, onStartDay = viewModel::startWorkout)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StartWorkoutScreen(state: HomeUiState, onImport: () -> Unit, onStartDay: (dayId: Long) -> Unit) {
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.nav_workout)) }) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (state) {
                is HomeUiState.Content -> LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag(WorkoutTabTags.DAY_LIST),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.plan.days, key = { it.id }) { day ->
                        DayCard(
                            day = day,
                            startEnabled = state.openSession == null,
                            onOpen = null,
                            onStart = { onStartDay(day.id) },
                        )
                    }
                }
                HomeUiState.NoPlan -> NoPlanContent(onImport)
                HomeUiState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            }
        }
    }
}
