package com.trackmygymgains.ui.day

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trackmygymgains.R
import com.trackmygymgains.ui.workout.LastPerformanceLine
import com.trackmygymgains.ui.workout.targetsLine

object DayDetailTags {
    const val EXERCISE_CARD = "day_exercise_card"
    const val LAST_PERFORMANCE = "day_last_performance"
    const val NOTE = "day_note"
    const val START = "day_start"
    const val START_DISABLED_HINT = "day_start_disabled_hint"
}

/** Stateful wrapper around [DayDetailScreen]. The day id comes from the navigation argument. */
@Composable
fun DayDetailRoute(
    onBack: () -> Unit,
    onOpenWorkout: (sessionId: Long) -> Unit,
    viewModel: DayDetailViewModel = viewModel(factory = DayDetailViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.sessionStarted.collect { onOpenWorkout(it) }
    }
    DayDetailScreen(state = state, onBack = onBack, onStart = viewModel::startWorkout)
}

/** Stateless, read-only detail of a plan day, with the button that starts its workout. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayDetailScreen(
    state: DayDetailUiState,
    onBack: () -> Unit,
    onStart: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text((state as? DayDetailUiState.Ready)?.dayName.orEmpty()) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.workout_back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        when (state) {
            is DayDetailUiState.Ready -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.exercises, key = { it.exercise.id }) { ex ->
                    DayExerciseCard(ex)
                }
                item(key = "start") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!state.canStart) {
                            Text(
                                stringResource(R.string.home_start_disabled_hint),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.testTag(DayDetailTags.START_DISABLED_HINT),
                            )
                        }
                        Button(
                            onClick = onStart,
                            enabled = state.canStart,
                            modifier = Modifier.fillMaxWidth().testTag(DayDetailTags.START),
                        ) {
                            Text(stringResource(R.string.home_start_workout))
                        }
                    }
                }
            }
            DayDetailUiState.NotFound -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                Text(stringResource(R.string.day_not_found))
            }
            DayDetailUiState.Loading -> Unit
        }
    }
}

@Composable
private fun DayExerciseCard(ui: DayExerciseUi) {
    val ex = ui.exercise
    Card(Modifier.fillMaxWidth().testTag(DayDetailTags.EXERCISE_CARD)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(ex.name, style = MaterialTheme.typography.titleMedium)
            Text(targetsLine(ex), style = MaterialTheme.typography.bodyMedium)
            ui.lastPerformance?.let {
                LastPerformanceLine(it, Modifier.testTag(DayDetailTags.LAST_PERFORMANCE))
            }
            ex.notes?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag(DayDetailTags.NOTE),
                )
            }
        }
    }
}
