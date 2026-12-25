package com.trackmygymgains.ui.workout

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.trackmygymgains.R
import com.trackmygymgains.data.model.SetOutcome
import com.trackmygymgains.data.repo.LoggedSet
import com.trackmygymgains.ui.common.NoteRow
import com.trackmygymgains.ui.common.formatRest

/**
 * One exercise: targets, history, note and its sets. [highlighted] marks the first exercise with sets
 * still to do; every exercise can be used in any order.
 */
@Composable
internal fun ExerciseCard(
    ui: ExerciseUi,
    highlighted: Boolean,
    restIdle: Boolean,
    onSubmitSet: (Long, Int, Double, Int, SetOutcome, Int?) -> Unit,
    onEditSet: (Long, Int) -> Unit,
    onCancelEdit: (Long) -> Unit,
    onStartRest: (String) -> Unit,
    onEditNote: () -> Unit,
) {
    val ex = ui.exercise
    val done = ui.currentSet == null
    val container by animateColorAsState(
        with(MaterialTheme.colorScheme) { if (done) surfaceContainerLow else surfaceContainer },
        label = "cardColor",
    )
    Card(
        modifier = Modifier.fillMaxWidth().testTag(WorkoutTags.EXERCISE_CARD),
        colors = CardDefaults.cardColors(containerColor = container),
        border = if (highlighted) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        Column(Modifier.animateContentSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(ex.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Text(
                    stringResource(R.string.workout_progress, ui.loggedSets.size, ex.sets),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag(WorkoutTags.EXERCISE_PROGRESS),
                )
                if (done) {
                    Icon(
                        painterResource(R.drawable.ic_check_circle_filled),
                        contentDescription = stringResource(R.string.workout_exercise_done),
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.testTag(WorkoutTags.EXERCISE_DONE),
                    )
                }
            }
            Text(targetsLine(ex), style = MaterialTheme.typography.titleSmall)
            ui.lastPerformance?.let {
                LastPerformanceLine(it, Modifier.testTag(WorkoutTags.LAST_PERFORMANCE))
            }
            // Chips only while the suggestion still comes from the last performance.
            val showIncrements = ui.suggestIncrease && ui.loggedSets.isEmpty()
            var increment by rememberSaveable(ex.id) { mutableStateOf<Double?>(null) }
            if (ui.suggestIncrease) {
                IncreaseHint(showIncrements, increment, onIncrement = { increment = it })
            }
            ExerciseNote(ex.notes, onEditNote)
            if (ex.restSeconds == null && restIdle) {
                FilledTonalButton(
                    onClick = { onStartRest(ex.name) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(WorkoutTags.REST_START_MANUAL),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_timer),
                        contentDescription = null,
                        modifier = Modifier.padding(end = ButtonDefaults.IconSpacing).size(ButtonDefaults.IconSize),
                    )
                    Text(stringResource(R.string.workout_rest_start_manual, formatRest(WorkoutViewModel.MANUAL_REST_SECONDS)))
                }
            }
            for (n in 1..ex.sets) {
                val logged = ui.loggedSets.firstOrNull { it.setNumber == n }
                when {
                    logged != null && ui.editingSet == n -> key(ex.id, n, logged.id, logged.completedAt) {
                        SetForm(
                            setNumber = n,
                            initial = SetInput.formFrom(logged, SetInput.defaultRir(ex.targetRir)),
                            submitLabel = stringResource(R.string.workout_save_set),
                            onSubmit = { l, r, o, rir -> onSubmitSet(ex.id, n, l, r, o, rir) },
                            onCancel = { onCancelEdit(ex.id) },
                        )
                    }
                    logged != null -> DoneSetRow(logged, onClick = { onEditSet(ex.id, n) })
                    n == ui.currentSet && ui.currentForm != null && ui.editingSet == null ->
                        key(ex.id, n) {
                            SetForm(
                                setNumber = n,
                                initial = ui.currentForm,
                                incrementKg = if (showIncrements) increment else null,
                                submitLabel = stringResource(R.string.workout_complete_set),
                                onSubmit = { l, r, o, rir -> onSubmitSet(ex.id, n, l, r, o, rir) },
                                onCancel = null,
                            )
                        }
                    else -> PendingSetRow(n)
                }
            }
        }
    }
}

/** Load increase suggestion, with the increment chips while [showChips]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IncreaseHint(showChips: Boolean, selected: Double?, onIncrement: (Double?) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.tertiaryContainer,
        contentColor = colors.onTertiaryContainer,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.testTag(WorkoutTags.INCREASE_HINT),
            ) {
                Icon(painterResource(R.drawable.ic_trending_up), contentDescription = null)
                Text(stringResource(R.string.workout_increase_hint), style = MaterialTheme.typography.bodyMedium)
            }
            if (showChips) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        Triple(1.0, WorkoutTags.INCREMENT_1, R.string.workout_increment_1),
                        Triple(2.5, WorkoutTags.INCREMENT_2_5, R.string.workout_increment_2_5),
                        Triple(5.0, WorkoutTags.INCREMENT_5, R.string.workout_increment_5),
                    ).forEach { (kg, tag, label) ->
                        FilterChip(
                            selected = selected == kg,
                            onClick = { onIncrement(if (selected == kg) null else kg) },
                            label = {
                                Text(stringResource(label), style = MaterialTheme.typography.titleSmall)
                            },
                            // The check mark shows the selection without relying on colour alone.
                            leadingIcon = if (selected == kg) {
                                {
                                    Icon(
                                        painterResource(R.drawable.ic_check),
                                        contentDescription = null,
                                        modifier = Modifier.size(FilterChipDefaults.IconSize),
                                    )
                                }
                            } else {
                                null
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = colors.surface,
                                labelColor = colors.onSurface,
                                selectedContainerColor = colors.tertiary,
                                selectedLabelColor = colors.onTertiary,
                            ),
                            modifier = Modifier.heightIn(min = 48.dp).testTag(tag),
                        )
                    }
                }
            }
        }
    }
}

/** The exercise note, tappable to edit it, or a button to add one. */
@Composable
private fun ExerciseNote(note: String?, onEdit: () -> Unit) {
    if (note == null) {
        TextButton(onClick = onEdit, modifier = Modifier.heightIn(min = 48.dp).testTag(WorkoutTags.NOTE_ADD)) {
            Icon(
                painterResource(R.drawable.ic_sticky_note_2),
                contentDescription = null,
                modifier = Modifier.padding(end = ButtonDefaults.IconSpacing).size(ButtonDefaults.IconSize),
            )
            Text(stringResource(R.string.workout_note_add))
        }
    } else {
        NoteRow(
            note = note,
            iconDescription = stringResource(R.string.workout_note_edit),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onEdit)
                .heightIn(min = 48.dp)
                .testTag(WorkoutTags.NOTE),
        )
    }
}

/** A logged set; tapping it opens it for editing. */
@Composable
private fun DoneSetRow(set: LoggedSet, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp)
            .testTag(WorkoutTags.SET_SUMMARY),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(SET_BADGE_SIZE).background(MaterialTheme.colorScheme.tertiary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_check),
                contentDescription = stringResource(R.string.workout_set_done, set.setNumber),
                tint = MaterialTheme.colorScheme.onTertiary,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            stringResource(R.string.workout_set_value, SetInput.formatLoad(set.loadKg), set.reps),
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            when {
                set.outcome == SetOutcome.FAILURE -> stringResource(R.string.workout_outcome_failure)
                set.rir == null -> stringResource(R.string.workout_set_buffer_no_rir)
                else -> stringResource(R.string.workout_set_buffer, set.rir)
            },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Icon(
            painterResource(R.drawable.ic_edit),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

/** A set still to do, after the current one. */
@Composable
private fun PendingSetRow(number: Int) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SetNumberBadge(number, container = Color.Transparent, content = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            stringResource(R.string.workout_set_pending, number),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

internal val SET_BADGE_SIZE = 28.dp

/** Round set number. Decorative for accessibility: the "Serie N" text next to it says the same. */
@Composable
internal fun SetNumberBadge(number: Int, container: Color, content: Color) {
    Box(
        Modifier
            // At least the badge size, so that a number grows with large fonts instead of overflowing.
            .defaultMinSize(SET_BADGE_SIZE, SET_BADGE_SIZE)
            .background(container, CircleShape)
            .border(1.dp, if (container == Color.Transparent) MaterialTheme.colorScheme.outlineVariant else container, CircleShape)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text(number.toString(), style = MaterialTheme.typography.labelLarge, color = content)
    }
}
