package com.trackmygymgains.ui.day

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.trackmygymgains.R
import com.trackmygymgains.data.repo.PlanRepository
import com.trackmygymgains.ui.common.ValueStepper

object EditExerciseTags {
    const val SHEET = "edit_exercise_sheet"
    const val SETS_MINUS = "edit_sets_minus"
    const val SETS_PLUS = "edit_sets_plus"
    const val SETS_VALUE = "edit_sets_value"
    const val FLOOR_MESSAGE = "edit_floor_message"
    const val REPS = "edit_reps"
    const val RIR = "edit_rir"
    const val NOTE = "edit_note"
    const val SAVE = "edit_save"
    const val CANCEL = "edit_cancel"
}

/** Bottom sheet editing the targets and the note of one exercise, shown while the editor has a draft. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditExerciseSheet(viewModel: EditExerciseViewModel) {
    val draft = viewModel.draft ?: return
    ModalBottomSheet(
        onDismissRequest = viewModel::dismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                .testTag(EditExerciseTags.SHEET),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(draft.name, style = MaterialTheme.typography.titleLarge)
            ValueStepper(
                label = stringResource(R.string.day_target_sets),
                value = draft.sets,
                onDecrease = viewModel::decreaseSets,
                onIncrease = viewModel::increaseSets,
                canDecrease = viewModel.canDecreaseSets,
                canIncrease = viewModel.canIncreaseSets,
                decreaseDescription = stringResource(R.string.edit_sets_decrease),
                increaseDescription = stringResource(R.string.edit_sets_increase),
                decreaseTag = EditExerciseTags.SETS_MINUS,
                increaseTag = EditExerciseTags.SETS_PLUS,
                valueTag = EditExerciseTags.SETS_VALUE,
            )
            if (!draft.setsInRange) {
                Text(
                    stringResource(R.string.edit_error_sets, PlanRepository.MIN_SETS, PlanRepository.MAX_SETS),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            val floor = viewModel.floor
            if (floor > 0 && draft.sets <= floor) {
                Text(
                    stringResource(R.string.edit_sets_floor, floor),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag(EditExerciseTags.FLOOR_MESSAGE),
                )
            }
            TargetField(
                R.string.workout_reps_label, draft.reps, viewModel::setReps, draft.repsTooLong, EditExerciseTags.REPS,
            )
            TargetField(
                R.string.workout_rir_label, draft.rir, viewModel::setRir, draft.rirTooLong, EditExerciseTags.RIR,
            )
            OutlinedTextField(
                value = draft.note,
                onValueChange = viewModel::setNote,
                label = { Text(stringResource(R.string.edit_note_label)) },
                supportingText = { Text(stringResource(R.string.edit_note_helper)) },
                minLines = 3,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth().testTag(EditExerciseTags.NOTE),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = { viewModel.save() },
                    enabled = draft.canSave,
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp).testTag(EditExerciseTags.SAVE),
                ) {
                    Text(stringResource(R.string.edit_save), style = MaterialTheme.typography.titleMedium)
                }
                TextButton(
                    onClick = viewModel::dismiss,
                    modifier = Modifier.heightIn(min = 56.dp).testTag(EditExerciseTags.CANCEL),
                ) {
                    Text(stringResource(R.string.edit_cancel))
                }
            }
        }
    }
}

/** A free text target such as "6-8" or "MAX"; blank means no target. */
@Composable
private fun TargetField(label: Int, value: String, onValueChange: (String) -> Unit, tooLong: Boolean, tag: String) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(stringResource(label)) },
        isError = tooLong,
        supportingText = if (tooLong) {
            { Text(stringResource(R.string.edit_error_too_long, PlanRepository.MAX_TARGET_LENGTH)) }
        } else {
            null
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth().testTag(tag),
    )
}
