package com.trackmygymgains.ui.workout

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trackmygymgains.R
import com.trackmygymgains.data.model.SetOutcome
import com.trackmygymgains.data.repo.LastPerformance
import com.trackmygymgains.data.repo.PlannedExercise
import com.trackmygymgains.timer.RestTimerState
import com.trackmygymgains.ui.common.formatRest
import java.time.Year
import java.time.ZoneId

/** Ask for POST_NOTIFICATIONS at most once per app launch (process); denial is never nagged. */
private var notificationPermissionAsked = false

object WorkoutTags {
    const val LOAD_FIELD = "workout_load"
    const val REPS_FIELD = "workout_reps"
    const val OUTCOME_BUFFER = "workout_outcome_buffer"
    const val OUTCOME_FAILURE = "workout_outcome_failure"
    const val RIR_VALUE = "workout_rir_value"
    const val RIR_MINUS = "workout_rir_minus"
    const val RIR_PLUS = "workout_rir_plus"
    const val SUBMIT = "workout_submit"
    const val CANCEL_EDIT = "workout_cancel_edit"
    const val SET_SUMMARY = "workout_set_summary"
    const val EXERCISE_CARD = "workout_exercise_card"
    const val MENU = "workout_menu"
    const val CANCEL_SESSION = "workout_cancel_session"
    const val CANCEL_CONFIRM = "workout_cancel_confirm"
    const val CANCEL_DISMISS = "workout_cancel_dismiss"
    const val FINISH = "workout_finish"
    const val FINISH_DIALOG_TEXT = "workout_finish_dialog_text"
    const val FINISH_CONFIRM = "workout_finish_confirm"
    const val FINISH_DISMISS = "workout_finish_dismiss"
    const val HEADER_PROGRESS = "workout_header_progress"
    const val HEADER_PROGRESS_BAR = "workout_header_progress_bar"
    const val EXERCISE_PROGRESS = "workout_exercise_progress"
    const val EXERCISE_DONE = "workout_exercise_done"
    const val LAST_PERFORMANCE = "workout_last_performance"
    const val INCREASE_HINT = "workout_increase_hint"
    const val INCREMENT_1 = "workout_increment_1"
    const val INCREMENT_2_5 = "workout_increment_2_5"
    const val INCREMENT_5 = "workout_increment_5"
    const val REST_BANNER = "workout_rest_banner"
    const val REST_LABEL = "workout_rest_label"
    const val REST_TIME = "workout_rest_time"
    const val REST_MINUS = "workout_rest_minus"
    const val REST_PLUS = "workout_rest_plus"
    const val REST_SKIP = "workout_rest_skip"
    const val REST_FINISHED = "workout_rest_finished"
    const val REST_STOP = "workout_rest_stop"
    const val REST_START_MANUAL = "workout_rest_start_manual"
    const val NOTE = "workout_note"
    const val NOTE_ADD = "workout_note_add"
    const val NOTE_FIELD = "workout_note_field"
    const val NOTE_SAVE = "workout_note_save"
    const val NOTE_CANCEL = "workout_note_cancel"
}

/** Stateful wrapper around [WorkoutScreen]. The ViewModel is keyed by [sessionId]: one per workout. */
@Composable
fun WorkoutRoute(
    sessionId: Long,
    viewModel: WorkoutViewModel = viewModel(
        key = "workout_$sessionId",
        factory = WorkoutViewModel.factory(sessionId),
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val restState by viewModel.restState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationPermissionAsked &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionAsked = true
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    WorkoutScreen(
        state = state,
        onSubmitSet = viewModel::completeSet,
        onEditSet = viewModel::startEdit,
        onCancelEdit = viewModel::cancelEdit,
        onFinish = viewModel::finishWorkout,
        restState = restState,
        onStartRest = viewModel::startManualRest,
        onRestAdjust = viewModel::adjustRest,
        onRestSkip = viewModel::skipRest,
        onRestFinishedShown = viewModel::acknowledgeRestFinished,
        onSaveNote = { name, note -> viewModel.saveNote(name, note) },
        onDiscard = viewModel::discardWorkout,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WorkoutScreen(
    state: WorkoutUiState,
    onSubmitSet: (exerciseId: Long, setNumber: Int, loadKg: Double, reps: Int, outcome: SetOutcome, rir: Int?) -> Unit =
        { _, _, _, _, _, _ -> },
    onEditSet: (exerciseId: Long, setNumber: Int) -> Unit = { _, _ -> },
    onCancelEdit: (exerciseId: Long) -> Unit = {},
    onFinish: () -> Unit = {},
    restState: RestTimerState = RestTimerState.Idle,
    onStartRest: (label: String) -> Unit = {},
    onRestAdjust: (deltaSeconds: Int) -> Unit = {},
    onRestSkip: () -> Unit = {},
    onRestFinishedShown: () -> Unit = {},
    onSaveNote: (exerciseName: String, note: String) -> Unit = { _, _ -> },
    onDiscard: () -> Unit = {},
    keyboardOpen: Boolean = WindowInsets.isImeVisible,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var confirmCancel by remember { mutableStateOf(false) }
    var confirmFinish by remember { mutableStateOf(false) }
    // Held here, not in the card: the card can leave the lazy list (e.g. after a rotation).
    var noteExerciseId by rememberSaveable { mutableStateOf<Long?>(null) }
    var noteText by rememberSaveable { mutableStateOf("") }
    Scaffold(
        bottomBar = {
            RestBanner(restState, keyboardOpen, onRestAdjust, onRestSkip, onRestFinishedShown)
        },
        topBar = {
            // The progress is part of the top bar, so it stays visible while scrolling.
            Column(Modifier.background(MaterialTheme.colorScheme.surface)) {
                TopAppBar(
                    expandedHeight = 56.dp,
                    title = { Text((state as? WorkoutUiState.Ready)?.dayName.orEmpty()) },
                    actions = {
                        if (state is WorkoutUiState.Ready) {
                            Box {
                                IconButton(onClick = { menuOpen = true }, modifier = Modifier.testTag(WorkoutTags.MENU)) {
                                    Icon(
                                        painterResource(R.drawable.ic_more_vert),
                                        contentDescription = stringResource(R.string.workout_menu),
                                    )
                                }
                                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.workout_cancel_session)) },
                                        onClick = {
                                            menuOpen = false
                                            confirmCancel = true
                                        },
                                        modifier = Modifier.testTag(WorkoutTags.CANCEL_SESSION),
                                    )
                                }
                            }
                        }
                    },
                )
                if (state is WorkoutUiState.Ready) HeaderProgress(state.doneSets, state.plannedSets)
            }
        },
    ) { padding ->
        when (state) {
            is WorkoutUiState.Ready -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val nextId = state.exercises.firstOrNull { it.currentSet != null }?.exercise?.id
                items(state.exercises, key = { it.exercise.id }) { ex ->
                    ExerciseCard(
                        ui = ex,
                        highlighted = ex.exercise.id == nextId,
                        restIdle = restState !is RestTimerState.Running,
                        onSubmitSet = onSubmitSet,
                        onEditSet = onEditSet,
                        onCancelEdit = onCancelEdit,
                        onStartRest = onStartRest,
                        onEditNote = {
                            noteText = ex.exercise.notes.orEmpty()
                            noteExerciseId = ex.exercise.id
                        },
                    )
                }
                item(key = "finish") {
                    FinishButton(
                        allDone = state.doneSets >= state.plannedSets,
                        onClick = { confirmFinish = true },
                    )
                }
            }
            WorkoutUiState.NotFound -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                Text(stringResource(R.string.workout_not_found))
            }
            WorkoutUiState.Loading -> Unit
        }
    }

    val noteExercise = (state as? WorkoutUiState.Ready)
        ?.exercises?.firstOrNull { it.exercise.id == noteExerciseId }?.exercise
    if (noteExercise != null) {
        NoteDialog(
            exerciseName = noteExercise.name,
            text = noteText,
            onTextChange = { noteText = it },
            onSave = {
                // Unchanged text is not saved, so the sheet note keeps following later imports.
                if (noteText.trim() != noteExercise.notes.orEmpty().trim()) {
                    onSaveNote(noteExercise.name, noteText)
                }
                noteExerciseId = null
            },
            onDismiss = { noteExerciseId = null },
        )
    }

    if (confirmCancel) {
        AlertDialog(
            onDismissRequest = { confirmCancel = false },
            title = { Text(stringResource(R.string.workout_cancel_dialog_title)) },
            text = { Text(stringResource(R.string.workout_cancel_dialog_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmCancel = false
                        onDiscard()
                    },
                    modifier = Modifier.testTag(WorkoutTags.CANCEL_CONFIRM),
                ) {
                    Text(stringResource(R.string.workout_cancel_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmCancel = false },
                    modifier = Modifier.testTag(WorkoutTags.CANCEL_DISMISS),
                ) {
                    Text(stringResource(R.string.workout_cancel_dismiss))
                }
            },
        )
    }

    if (confirmFinish && state is WorkoutUiState.Ready) {
        val text = if (state.doneSets < state.plannedSets) {
            stringResource(R.string.workout_finish_dialog_missing, state.doneSets, state.plannedSets)
        } else {
            stringResource(R.string.workout_finish_dialog_complete)
        }
        AlertDialog(
            onDismissRequest = { confirmFinish = false },
            title = { Text(stringResource(R.string.workout_finish_dialog_title)) },
            text = { Text(text, modifier = Modifier.testTag(WorkoutTags.FINISH_DIALOG_TEXT)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmFinish = false
                        onFinish()
                    },
                    modifier = Modifier.testTag(WorkoutTags.FINISH_CONFIRM),
                ) {
                    Text(stringResource(R.string.workout_finish_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmFinish = false },
                    modifier = Modifier.testTag(WorkoutTags.FINISH_DISMISS),
                ) {
                    Text(stringResource(R.string.workout_finish_dismiss))
                }
            },
        )
    }
}

/** Overall progress of the workout, under the top bar. */
@Composable
private fun HeaderProgress(done: Int, planned: Int) {
    val progress by animateFloatAsState(
        targetValue = if (planned > 0) (done.toFloat() / planned).coerceIn(0f, 1f) else 0f,
        label = "workoutProgress",
    )
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LinearProgressIndicator(
            progress = { progress },
            drawStopIndicator = {},
            modifier = Modifier.weight(1f).height(8.dp).testTag(WorkoutTags.HEADER_PROGRESS_BAR),
        )
        Text(
            stringResource(R.string.workout_progress, done, planned),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.testTag(WorkoutTags.HEADER_PROGRESS),
        )
    }
}

/** "Termina allenamento": outlined while sets are missing, filled once all are done. */
@Composable
private fun FinishButton(allDone: Boolean, onClick: () -> Unit) {
    val description =
        stringResource(if (allDone) R.string.workout_sets_complete else R.string.workout_sets_missing)
    val modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 56.dp)
        .testTag(WorkoutTags.FINISH)
        .semantics { stateDescription = description }
    val label: @Composable RowScope.() -> Unit = {
        Text(stringResource(R.string.workout_finish), style = MaterialTheme.typography.titleMedium)
    }
    if (allDone) {
        Button(onClick = onClick, modifier = modifier, content = label)
    } else {
        OutlinedButton(onClick = onClick, modifier = modifier, content = label)
    }
}

@Composable
internal fun targetsLine(ex: PlannedExercise): String {
    val parts = mutableListOf<String>()
    parts += if (ex.targetReps != null) {
        stringResource(R.string.workout_target_sets_reps, ex.sets, ex.targetReps)
    } else {
        stringResource(R.string.workout_target_sets_only, ex.sets)
    }
    ex.targetRir?.let { parts += stringResource(R.string.workout_target_rir, it) }
    parts += if (ex.restSeconds != null) {
        stringResource(R.string.workout_target_rest, formatRest(ex.restSeconds))
    } else {
        stringResource(R.string.workout_jump_set)
    }
    return parts.joinToString(" · ")
}

/** "Ultima volta" line of an exercise. */
@Composable
internal fun LastPerformanceLine(last: LastPerformance, modifier: Modifier = Modifier) {
    val labels = SetInput.LastLabels(
        line = stringResource(R.string.workout_last_line),
        loadsReps = stringResource(R.string.workout_last_loads_reps),
        rir = stringResource(R.string.workout_last_rir),
        failure = stringResource(R.string.workout_last_failure),
        failureShort = stringResource(R.string.workout_last_failure_short),
        notAvailable = stringResource(R.string.workout_last_not_available),
    )
    Text(
        SetInput.lastPerformanceLine(last, labels, ZoneId.systemDefault(), Year.now().value),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

@Composable
private fun NoteDialog(
    exerciseName: String,
    text: String,
    onTextChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(exerciseName) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                supportingText = { Text(stringResource(R.string.workout_note_hint)) },
                minLines = 3,
                maxLines = 8,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth().testTag(WorkoutTags.NOTE_FIELD),
            )
        },
        confirmButton = {
            TextButton(onClick = onSave, modifier = Modifier.testTag(WorkoutTags.NOTE_SAVE)) {
                Text(stringResource(R.string.workout_note_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag(WorkoutTags.NOTE_CANCEL)) {
                Text(stringResource(R.string.workout_note_cancel))
            }
        },
    )
}
