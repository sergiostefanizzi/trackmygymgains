package com.trackmygymgains.ui.workout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trackmygymgains.R
import com.trackmygymgains.ui.common.NoPlanContent
import com.trackmygymgains.ui.common.formatShortDate
import com.trackmygymgains.ui.home.HomeTags
import java.time.Year
import java.time.ZoneId
import java.util.Locale

object WorkoutTabTags {
    const val DAY_LIST = "workout_tab_days"
    const val LOADING = "workout_tab_loading"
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

/** Day list of the active plan, to choose which workout to start. */
@Composable
private fun StartWorkoutRoute(
    onImport: () -> Unit,
    viewModel: StartWorkoutViewModel = viewModel(factory = StartWorkoutViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    StartWorkoutScreen(state = state, onImport = onImport, onStartDay = viewModel::startWorkout)
}

/** Stateless day chooser: all days look the same, none is suggested. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StartWorkoutScreen(
    state: StartWorkoutUiState,
    onImport: () -> Unit,
    onStartDay: (dayId: Long) -> Unit,
    zone: ZoneId = ZoneId.systemDefault(),
    locale: Locale = Locale.ITALIAN,
    currentYear: Int = Year.now(zone).value,
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.nav_workout)) }) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (state) {
                is StartWorkoutUiState.Content -> LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag(WorkoutTabTags.DAY_LIST),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "prompt") {
                        Text(
                            stringResource(R.string.workout_choose_prompt),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    items(state.days, key = { it.id }) { day ->
                        StartDayCard(
                            day = day,
                            lastDone = day.lastDoneAt?.let { formatShortDate(it, zone, locale, currentYear) },
                            onStart = { onStartDay(day.id) },
                        )
                    }
                }
                StartWorkoutUiState.NoPlan -> NoPlanContent(onImport)
                StartWorkoutUiState.Loading -> CircularProgressIndicator(
                    Modifier.align(Alignment.Center).testTag(WorkoutTabTags.LOADING),
                )
            }
        }
    }
}

@Composable
private fun StartDayCard(day: StartDayUi, lastDone: String?, onStart: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag(HomeTags.dayTag(day.id)),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(day.name, style = MaterialTheme.typography.titleLarge)
                Text(
                    stringResource(
                        R.string.workout_day_counts,
                        pluralStringResource(R.plurals.exercises_count, day.exerciseCount, day.exerciseCount),
                        stringResource(R.string.exercise_sets_only, day.setCount),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    lastDone?.let { stringResource(R.string.workout_last_done, it) }
                        ?: stringResource(R.string.workout_never_done),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Button(
                onClick = onStart,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(HomeTags.startTag(day.id)),
            ) {
                Icon(
                    painterResource(R.drawable.ic_play_arrow_filled),
                    contentDescription = null,
                    modifier = Modifier.padding(end = ButtonDefaults.IconSpacing).size(ButtonDefaults.IconSize),
                )
                Text(stringResource(R.string.home_start_workout))
            }
        }
    }
}
