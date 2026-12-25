package com.trackmygymgains.ui.workout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.trackmygymgains.R
import com.trackmygymgains.data.model.SetOutcome

/** Opacity of the suggested values: lighter than typed text but still readable (see the contrast test). */
internal const val SUGGESTION_ALPHA = 0.8f

@Composable
private fun errorText(error: InputError?, loadField: Boolean): String? = when (error) {
    null, InputError.EMPTY -> null
    InputError.NOT_A_NUMBER -> stringResource(R.string.workout_error_not_a_number)
    InputError.TOO_MANY_DECIMALS -> stringResource(R.string.workout_error_decimals)
    InputError.OUT_OF_RANGE ->
        stringResource(if (loadField) R.string.workout_error_load_range else R.string.workout_error_reps_range)
}

/** Load or reps: a big centred number with its label above. */
@Composable
private fun NumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    suggestion: String?,
    error: String?,
    keyboardOptions: KeyboardOptions,
    tag: String,
    modifier: Modifier = Modifier,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val style = MaterialTheme.typography.headlineMedium.copy(textAlign = TextAlign.Center)
    // The label sits above the field (not inside it): a Material label hides the placeholder
    // until the field is focused, and the suggestion must be visible at once.
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = style,
            placeholder = suggestion?.let {
                {
                    Text(
                        it,
                        style = style,
                        fontWeight = FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = SUGGESTION_ALPHA),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            isError = error != null,
            supportingText = error?.let { { Text(it) } },
            singleLine = true,
            shape = MaterialTheme.shapes.small,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            modifier = Modifier.fillMaxWidth().testTag(tag),
        )
    }
}

@Composable
internal fun SetForm(
    setNumber: Int,
    initial: SetFormValues,
    submitLabel: String,
    onSubmit: (Double, Int, SetOutcome, Int?) -> Unit,
    onCancel: (() -> Unit)?,
    incrementKg: Double? = null,
) {
    // Changing the increment resets (clears) the typed load so the new suggestion is visible.
    var load by rememberSaveable(initial, incrementKg) { mutableStateOf(initial.loadText) }
    var reps by rememberSaveable(initial) { mutableStateOf(initial.repsText) }
    var isBuffer by rememberSaveable(initial) { mutableStateOf(initial.outcome == SetOutcome.BUFFER) }
    var rir by rememberSaveable(initial) { mutableIntStateOf(initial.rir) }
    val suggestedLoad = SetInput.suggestedLoadWith(initial.suggestedLoad, incrementKg)
    val focusManager = LocalFocusManager.current

    val loadResult = SetInput.resolveLoad(load, suggestedLoad)
    val repsResult = SetInput.resolveReps(reps, initial.suggestedReps)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SetNumberBadge(
                    setNumber,
                    container = MaterialTheme.colorScheme.primary,
                    content = MaterialTheme.colorScheme.onPrimary,
                )
                Text(stringResource(R.string.workout_set_pending, setNumber), style = MaterialTheme.typography.titleMedium)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField(
                    label = stringResource(R.string.workout_load_label),
                    value = load,
                    onValueChange = { load = it },
                    suggestion = suggestedLoad,
                    error = errorText((loadResult as? InputResult.Invalid)?.error, loadField = true),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    tag = WorkoutTags.LOAD_FIELD,
                    modifier = Modifier.weight(1f),
                )
                NumberField(
                    label = stringResource(R.string.workout_reps_label),
                    value = reps,
                    onValueChange = { reps = it },
                    suggestion = initial.suggestedReps,
                    error = errorText((repsResult as? InputResult.Invalid)?.error, loadField = false),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    // Only closes the keyboard: the set is submitted with the button.
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    tag = WorkoutTags.REPS_FIELD,
                    modifier = Modifier.weight(1f),
                )
            }
            OutcomeSelector(isBuffer, onChange = { isBuffer = it })
            if (isBuffer) RirStepper(rir, onChange = { rir = it })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = {
                        val l = (loadResult as? InputResult.Valid)?.value
                        val r = (repsResult as? InputResult.Valid)?.value
                        if (l != null && r != null) {
                            val outcome = if (isBuffer) SetOutcome.BUFFER else SetOutcome.FAILURE
                            onSubmit(l, r, outcome, if (isBuffer) rir else null)
                        }
                    },
                    enabled = loadResult is InputResult.Valid && repsResult is InputResult.Valid,
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp).testTag(WorkoutTags.SUBMIT),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_check),
                        contentDescription = null,
                        modifier = Modifier.padding(end = ButtonDefaults.IconSpacing).size(24.dp),
                    )
                    Text(submitLabel, style = MaterialTheme.typography.titleMedium)
                }
                if (onCancel != null) {
                    TextButton(
                        onClick = onCancel,
                        modifier = Modifier.heightIn(min = 56.dp).testTag(WorkoutTags.CANCEL_EDIT),
                    ) {
                        Text(stringResource(R.string.workout_cancel_edit))
                    }
                }
            }
        }
    }
}

/** Buffer or Cedimento, each with its own strong colour when selected. */
@Composable
private fun OutcomeSelector(isBuffer: Boolean, onChange: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        SegmentedButton(
            selected = isBuffer,
            onClick = { onChange(true) },
            shape = SegmentedButtonDefaults.itemShape(0, 2),
            colors = SegmentedButtonDefaults.colors(
                activeContainerColor = colors.primaryContainer,
                activeContentColor = colors.onPrimaryContainer,
            ),
            modifier = Modifier.heightIn(min = 48.dp).testTag(WorkoutTags.OUTCOME_BUFFER),
        ) { Text(stringResource(R.string.workout_outcome_buffer), style = MaterialTheme.typography.titleSmall) }
        SegmentedButton(
            selected = !isBuffer,
            onClick = { onChange(false) },
            shape = SegmentedButtonDefaults.itemShape(1, 2),
            colors = SegmentedButtonDefaults.colors(
                activeContainerColor = colors.errorContainer,
                activeContentColor = colors.onErrorContainer,
            ),
            modifier = Modifier.heightIn(min = 48.dp).testTag(WorkoutTags.OUTCOME_FAILURE),
        ) { Text(stringResource(R.string.workout_outcome_failure), style = MaterialTheme.typography.titleSmall) }
    }
}

@Composable
private fun RirStepper(rir: Int, onChange: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        Text(stringResource(R.string.workout_rir_label), style = MaterialTheme.typography.titleMedium)
        FilledTonalIconButton(
            onClick = { onChange((rir - 1).coerceAtLeast(0)) },
            enabled = rir > 0,
            modifier = Modifier.size(48.dp).testTag(WorkoutTags.RIR_MINUS),
        ) {
            Icon(
                painterResource(R.drawable.ic_remove),
                contentDescription = stringResource(R.string.workout_rir_decrease),
            )
        }
        Text(
            rir.toString(),
            style = MaterialTheme.typography.headlineMedium.copy(textAlign = TextAlign.Center),
            modifier = Modifier.widthIn(min = 56.dp).testTag(WorkoutTags.RIR_VALUE),
        )
        FilledTonalIconButton(
            onClick = { onChange((rir + 1).coerceAtMost(SetInput.MAX_RIR)) },
            enabled = rir < SetInput.MAX_RIR,
            modifier = Modifier.size(48.dp).testTag(WorkoutTags.RIR_PLUS),
        ) {
            Icon(
                painterResource(R.drawable.ic_add),
                contentDescription = stringResource(R.string.workout_rir_increase),
            )
        }
    }
}
