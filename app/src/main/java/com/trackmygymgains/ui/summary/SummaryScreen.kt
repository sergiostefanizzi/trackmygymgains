package com.trackmygymgains.ui.summary

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trackmygymgains.R
import com.trackmygymgains.data.model.SetOutcome
import com.trackmygymgains.data.repo.LoggedSet
import com.trackmygymgains.ui.common.NoteRow
import com.trackmygymgains.ui.common.TargetValue
import com.trackmygymgains.ui.common.formatDuration
import com.trackmygymgains.ui.common.formatSessionDate
import com.trackmygymgains.ui.workout.SetInput
import java.time.ZoneId
import java.util.Locale

object SummaryTags {
    const val HOME = "summary_home"
    const val DURATION = "summary_duration"
    const val DATE = "summary_date"
    const val IMPORTED = "summary_imported"
    const val NOTE = "summary_note"
    const val SETS_TOTAL = "summary_sets_total"
    const val EXERCISE_CARD = "summary_exercise_card"
    const val SET_ROW = "summary_set_row"
}

/** Stateful wrapper around [SummaryScreen]. The session id comes from the navigation argument. */
@Composable
fun SummaryRoute(
    onHome: () -> Unit,
    fromHistory: Boolean = false,
    viewModel: SummaryViewModel = viewModel(factory = SummaryViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SummaryScreen(state = state, onHome = onHome, fromHistory = fromHistory)
}

/**
 * [onHome] is the button action: "Fine" after a workout, or "Indietro" (back to the history)
 * when [fromHistory] is true.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SummaryScreen(
    state: SummaryUiState,
    onHome: () -> Unit,
    fromHistory: Boolean = false,
    zone: ZoneId = ZoneId.systemDefault(),
    locale: Locale = Locale.ITALIAN,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text((state as? SummaryUiState.Ready)?.dayName.orEmpty()) },
                expandedHeight = 56.dp,
            )
        },
    ) { padding ->
        when (state) {
            is SummaryUiState.Ready -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "header") {
                    Card(
                        Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                stringResource(R.string.summary_title),
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.semantics { heading() },
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(24.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                TargetValue(
                                    R.string.summary_label_date,
                                    formatSessionDate(state.startedAt, zone, locale),
                                    Modifier.testTag(SummaryTags.DATE),
                                )
                                // Imported workouts have no duration.
                                if (!state.imported) {
                                    TargetValue(
                                        R.string.summary_label_duration,
                                        formatDuration(state.durationMillis),
                                        Modifier.testTag(SummaryTags.DURATION),
                                    )
                                }
                                TargetValue(
                                    R.string.summary_label_sets,
                                    stringResource(R.string.summary_sets_fraction, state.doneSets, state.plannedSets),
                                    Modifier.testTag(SummaryTags.SETS_TOTAL),
                                )
                            }
                            if (state.imported) {
                                Text(
                                    stringResource(R.string.summary_imported),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.testTag(SummaryTags.IMPORTED),
                                )
                            }
                        }
                    }
                }
                items(state.exercises, key = { it.exercise.id }) { ex ->
                    ExerciseSummaryCard(ex)
                }
                item(key = "home") {
                    Button(
                        onClick = onHome,
                        modifier = Modifier.fillMaxWidth().testTag(SummaryTags.HOME),
                    ) {
                        Text(
                            stringResource(if (fromHistory) R.string.summary_back else R.string.summary_home),
                        )
                    }
                }
            }
            SummaryUiState.NotFound -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                Text(stringResource(R.string.summary_not_found))
            }
            SummaryUiState.Loading -> Unit
        }
    }
}

@Composable
private fun ExerciseSummaryCard(ex: SummaryExercise) {
    Card(
        Modifier.fillMaxWidth().testTag(SummaryTags.EXERCISE_CARD),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    ex.exercise.name,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    // Only what was done: the plan may have been edited since.
                    stringResource(R.string.exercise_sets_only, ex.loggedSets.size),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (ex.loggedSets.isEmpty()) {
                Text(
                    stringResource(R.string.summary_no_sets),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (set in ex.loggedSets) {
                    SetRow(set)
                }
            }
            ex.note?.let {
                NoteRow(it, stringResource(R.string.day_note), Modifier.testTag(SummaryTags.NOTE))
            }
        }
    }
}

/** One logged set: number, load and reps, then the outcome. Read as one item by screen readers. */
@Composable
private fun SetRow(set: LoggedSet) {
    Row(
        Modifier.fillMaxWidth().testTag(SummaryTags.SET_ROW).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            set.setNumber.toString(),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(32.dp),
        )
        Text(
            stringResource(
                R.string.summary_load_reps,
                SetInput.formatLoad(set.loadKg),
                set.reps,
            ),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Text(
            outcomeText(set),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun outcomeText(set: LoggedSet): String = if (set.outcome == SetOutcome.BUFFER) {
    val rir = set.rir
    if (rir == null) {
        stringResource(R.string.workout_set_buffer_no_rir)
    } else {
        stringResource(R.string.workout_set_buffer, rir)
    }
} else {
    stringResource(R.string.workout_outcome_failure)
}
