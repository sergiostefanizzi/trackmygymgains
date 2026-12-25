package com.trackmygymgains.ui.common

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.trackmygymgains.R

/** "N esercizi · M serie" of a plan day. */
@Composable
fun dayCountsLabel(exerciseCount: Int, setCount: Int): String = stringResource(
    R.string.workout_day_counts,
    pluralStringResource(R.plurals.exercises_count, exerciseCount, exerciseCount),
    stringResource(R.string.exercise_sets_only, setCount),
)

/** "4 × 6-8", or "4 serie" without target reps. */
@Composable
fun setsRepsLabel(sets: Int, reps: String?): String =
    reps?.let { stringResource(R.string.exercise_sets_reps, sets, it) }
        ?: stringResource(R.string.exercise_sets_only, sets)

/** Content of every "Inizia allenamento" button: play icon and label. */
@Composable
fun StartWorkoutLabel() {
    Icon(
        painterResource(R.drawable.ic_play_arrow_filled),
        contentDescription = null,
        modifier = Modifier.padding(end = ButtonDefaults.IconSpacing).size(ButtonDefaults.IconSize),
    )
    Text(stringResource(R.string.home_start_workout))
}

/** An exercise note with the sticky-note icon; [iconDescription] is what the icon says to screen readers. */
@Composable
fun NoteRow(note: String, iconDescription: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            painterResource(R.drawable.ic_sticky_note_2),
            contentDescription = iconDescription,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Text(
            note,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
    }
}

/** A small label above its value, read together by screen readers. */
@Composable
fun TargetValue(@StringRes label: Int, value: String, modifier: Modifier = Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Text(
            stringResource(label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}
