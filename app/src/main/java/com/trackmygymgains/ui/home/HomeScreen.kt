package com.trackmygymgains.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trackmygymgains.R
import com.trackmygymgains.data.repo.PlannedExercise
import com.trackmygymgains.data.repo.WorkoutDay
import com.trackmygymgains.ui.common.NoPlanContent
import com.trackmygymgains.ui.common.StartWorkoutLabel
import com.trackmygymgains.ui.common.dayCountsLabel
import com.trackmygymgains.ui.common.setsRepsLabel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object HomeTags {
    const val LOADING = "home_loading"
    const val OPEN_SESSION = "home_open_session"
    const val RESUME = "home_resume"
    const val START_DISABLED_HINT = "home_start_disabled_hint"

    fun startTag(dayId: Long) = "home_start_$dayId"

    fun dayTag(dayId: Long) = "home_day_$dayId"
}

/** Stateful wrapper around [HomeScreen]. */
@Composable
fun HomeRoute(
    onImport: () -> Unit,
    onOpenWorkout: () -> Unit,
    onOpenDay: (dayId: Long) -> Unit,
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.sessionStarted.collect { onOpenWorkout() }
    }
    HomeScreen(
        state = state,
        onImport = onImport,
        onStartDay = viewModel::startWorkout,
        onOpenDay = onOpenDay,
        onResumeSession = onOpenWorkout,
    )
}

/** Clock time (HH:mm) in the device zone, used for "iniziato alle HH:mm". */
internal fun formatStartTime(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))

/** Stateless root of the plan section: plan name, "in corso" card and one card per day. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    onImport: () -> Unit,
    onStartDay: (dayId: Long) -> Unit,
    onOpenDay: (dayId: Long) -> Unit,
    onResumeSession: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 56.dp,
                title = {
                    Text((state as? HomeUiState.Content)?.plan?.name ?: stringResource(R.string.nav_plan))
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (state) {
                is HomeUiState.Content -> {
                    val open = state.openSession
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (open != null) {
                            item(key = "open_session") {
                                OpenSessionCard(open = open, onResume = onResumeSession)
                            }
                            item(key = "start_disabled_hint") {
                                Text(
                                    stringResource(R.string.home_start_disabled_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.testTag(HomeTags.START_DISABLED_HINT),
                                )
                            }
                        }
                        items(state.plan.days, key = { it.id }) { day ->
                            DayCard(
                                day = day,
                                startEnabled = open == null,
                                onOpen = { onOpenDay(day.id) },
                                onStart = { onStartDay(day.id) },
                            )
                        }
                    }
                }
                HomeUiState.NoPlan -> NoPlanContent(onImport)
                HomeUiState.Loading -> Box(
                    Modifier.fillMaxSize().testTag(HomeTags.LOADING),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }
        }
    }
}

/** A plan day: its exercises and the button that starts it. Tapping it opens the day. */
@Composable
private fun DayCard(day: WorkoutDay, startEnabled: Boolean, onOpen: () -> Unit, onStart: () -> Unit) {
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().testTag(HomeTags.dayTag(day.id)),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(day.name, style = MaterialTheme.typography.titleLarge)
                    Text(
                        dayCountsLabel(day.exercises.size, day.exercises.sumOf { it.sets }),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                day.exercises.forEach { ExerciseLine(it) }
            }
            FilledTonalButton(
                onClick = onStart,
                enabled = startEnabled,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(HomeTags.startTag(day.id)),
            ) {
                StartWorkoutLabel()
            }
        }
    }
}

/** Name and "4 × 6-8" of an exercise; the targets go to the next line when there is no room. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExerciseLine(exercise: PlannedExercise) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            exercise.name,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(end = 12.dp),
        )
        Text(
            setsRepsLabel(exercise.sets, exercise.targetReps),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Compact "workout in progress" card. */
@Composable
private fun OpenSessionCard(open: OpenSessionInfo, onResume: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag(HomeTags.OPEN_SESSION),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.home_open_session_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    stringResource(
                        R.string.home_open_session_summary,
                        open.dayName,
                        formatStartTime(open.startedAt),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Button(onClick = onResume, modifier = Modifier.heightIn(min = 48.dp).testTag(HomeTags.RESUME)) {
                Text(stringResource(R.string.home_resume))
            }
        }
    }
}
