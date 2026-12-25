package com.trackmygymgains.ui.day

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trackmygymgains.R
import com.trackmygymgains.ui.common.NoteRow
import com.trackmygymgains.ui.common.StartWorkoutLabel
import com.trackmygymgains.ui.common.dayCountsLabel
import com.trackmygymgains.ui.common.formatRest
import com.trackmygymgains.ui.workout.LastPerformanceLine

object DayDetailTags {
    const val EXERCISE_CARD = "day_exercise_card"
    const val LAST_PERFORMANCE = "day_last_performance"
    const val NOTE = "day_note"
    const val EDIT_ICON = "day_edit_icon"
    const val START = "day_start"
    const val START_DISABLED_HINT = "day_start_disabled_hint"
}

/**
 * Stateful wrapper around [DayDetailScreen]. The day id comes from the navigation argument.
 * Tapping an exercise opens its editor in a bottom sheet.
 */
@Composable
fun DayDetailRoute(
    onBack: () -> Unit,
    onOpenWorkout: (sessionId: Long) -> Unit,
    viewModel: DayDetailViewModel = viewModel(factory = DayDetailViewModel.Factory),
    editor: EditExerciseViewModel = viewModel(factory = EditExerciseViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.sessionStarted.collect { onOpenWorkout(it) }
    }
    DayDetailScreen(
        state = state,
        onBack = onBack,
        onStart = viewModel::startWorkout,
        onEditExercise = { exerciseId ->
            (state as? DayDetailUiState.Ready)?.exercises
                ?.firstOrNull { it.exercise.id == exerciseId }
                ?.let { editor.open(it.exercise) }
        },
    )
    EditExerciseSheet(editor)
}

/**
 * Stateless detail of a plan day, with the button that starts its workout fixed at the bottom.
 * Exercises are read-only while [onEditExercise] is null.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayDetailScreen(
    state: DayDetailUiState,
    onBack: () -> Unit,
    onStart: () -> Unit,
    onEditExercise: ((exerciseId: Long) -> Unit)? = null,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 56.dp,
                title = { Text((state as? DayDetailUiState.Ready)?.dayName.orEmpty()) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.workout_back),
                        )
                    }
                },
            )
        },
        bottomBar = {
            if (state is DayDetailUiState.Ready) StartBar(state.canStart, onStart)
        },
    ) { padding ->
        when (state) {
            is DayDetailUiState.Ready -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "summary") {
                    Text(
                        dayCountsLabel(state.exercises.size, state.exercises.sumOf { it.exercise.sets }),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(state.exercises, key = { it.exercise.id }) { ex ->
                    DayExerciseCard(ex, onEdit = onEditExercise?.let { edit -> { edit(ex.exercise.id) } })
                }
            }
            DayDetailUiState.NotFound -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                Text(stringResource(R.string.day_not_found))
            }
            DayDetailUiState.Loading -> Unit
        }
    }
}

/** The main action of the day, with the hint saying why it is disabled. */
@Composable
private fun StartBar(canStart: Boolean, onStart: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (!canStart) {
            Text(
                stringResource(R.string.home_start_disabled_hint),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.testTag(DayDetailTags.START_DISABLED_HINT),
            )
        }
        Button(
            onClick = onStart,
            enabled = canStart,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag(DayDetailTags.START),
        ) {
            StartWorkoutLabel()
        }
    }
}

/** An exercise with its targets; the whole card edits it when [onEdit] is not null. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayExerciseCard(ui: DayExerciseUi, onEdit: (() -> Unit)?) {
    val ex = ui.exercise
    val editLabel = stringResource(R.string.day_edit_exercise)
    val shape = MaterialTheme.shapes.large
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(DayDetailTags.EXERCISE_CARD)
            .then(
                if (onEdit == null) {
                    Modifier
                } else {
                    Modifier.clip(shape).clickable(onClickLabel = editLabel, role = Role.Button, onClick = onEdit)
                },
            ),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(ex.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                if (onEdit != null) {
                    // Decorative: the card carries the action and its label.
                    Icon(
                        painterResource(R.drawable.ic_edit),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag(DayDetailTags.EDIT_ICON),
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TargetValue(R.string.day_target_sets, ex.sets.toString())
                ex.targetReps?.let { TargetValue(R.string.workout_reps_label, it) }
                ex.targetRir?.let { TargetValue(R.string.workout_rir_label, it) }
                TargetValue(
                    R.string.day_target_rest,
                    ex.restSeconds?.let(::formatRest) ?: stringResource(R.string.workout_jump_set),
                )
            }
            ui.lastPerformance?.let {
                LastPerformanceLine(it, Modifier.testTag(DayDetailTags.LAST_PERFORMANCE))
            }
            ex.notes?.let {
                NoteRow(it, stringResource(R.string.day_note), Modifier.testTag(DayDetailTags.NOTE))
            }
        }
    }
}

/** A small label above its value, read together by screen readers. */
@Composable
private fun TargetValue(@StringRes label: Int, value: String) {
    Column(Modifier.semantics(mergeDescendants = true) {}) {
        Text(
            stringResource(label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}
