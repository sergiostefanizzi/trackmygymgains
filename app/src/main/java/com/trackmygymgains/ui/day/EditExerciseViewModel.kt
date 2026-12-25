package com.trackmygymgains.ui.day

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.trackmygymgains.TrackMyGymGainsApp
import com.trackmygymgains.data.repo.PlanRepository
import com.trackmygymgains.data.repo.PlannedExercise
import com.trackmygymgains.data.repo.SessionRepository
import com.trackmygymgains.data.repo.UpdateExerciseResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.Serializable

/** The exercise being edited: what is typed, next to the values it had when the editor was opened. */
data class EditExerciseDraft(
    val exerciseId: Long,
    val name: String,
    val originalSets: Int,
    val originalReps: String,
    val originalRir: String,
    val originalNote: String,
    val sets: Int = originalSets,
    val reps: String = originalReps,
    val rir: String = originalRir,
    val note: String = originalNote,
) : Serializable {
    /** The sheet import does not enforce the limits, so a prefilled value can be outside them. */
    val setsInRange: Boolean get() = sets in PlanRepository.MIN_SETS..PlanRepository.MAX_SETS
    val repsTooLong: Boolean get() = reps.trim().length > PlanRepository.MAX_TARGET_LENGTH
    val rirTooLong: Boolean get() = rir.trim().length > PlanRepository.MAX_TARGET_LENGTH
    val canSave: Boolean get() = setsInRange && !repsTooLong && !rirTooLong

    val targetsChanged: Boolean
        get() = sets != originalSets || reps.trim() != originalReps.trim() || rir.trim() != originalRir.trim()
    val noteChanged: Boolean get() = note.trim() != originalNote.trim()
}

/** State of the exercise editor. The draft survives rotation and process death. */
class EditExerciseViewModel(
    private val savedState: SavedStateHandle,
    private val planRepository: PlanRepository,
    private val sessionRepository: SessionRepository,
) : ViewModel() {

    // Compose state rather than a flow: text fields need their value updated synchronously.
    private var draftState by mutableStateOf(savedState.get<EditExerciseDraft>(DRAFT_KEY))

    /** Null while the editor is closed. */
    var draft: EditExerciseDraft?
        get() = draftState
        private set(value) {
            draftState = value
            savedState[DRAFT_KEY] = value
        }

    /** Highest set number logged for the exercise in the open session, 0 if none. */
    var floor by mutableIntStateOf(0)
        private set

    private var floorJob: Job? = null

    /** Guards against double taps while a save is in flight. Only touched on the main thread. */
    private var saving = false

    init {
        draft?.let { observeFloor(it.exerciseId) }
    }

    /** Ignored while the editor is already open or a save is running. */
    fun open(exercise: PlannedExercise) {
        if (draft != null || saving) return
        draft = EditExerciseDraft(
            exerciseId = exercise.id,
            name = exercise.name,
            originalSets = exercise.sets,
            originalReps = exercise.targetReps.orEmpty(),
            originalRir = exercise.targetRir.orEmpty(),
            originalNote = exercise.notes.orEmpty(),
        )
        observeFloor(exercise.id)
    }

    val canDecreaseSets: Boolean
        get() = draft.let { it != null && it.sets > maxOf(PlanRepository.MIN_SETS, floor) }

    val canIncreaseSets: Boolean
        get() = draft.let { it != null && it.sets < PlanRepository.MAX_SETS }

    fun decreaseSets() {
        if (canDecreaseSets) edit { it.copy(sets = it.sets - 1) }
    }

    fun increaseSets() {
        if (canIncreaseSets) edit { it.copy(sets = it.sets + 1) }
    }

    fun setReps(value: String) = edit { it.copy(reps = value) }

    fun setRir(value: String) = edit { it.copy(rir = value) }

    fun setNote(value: String) = edit { it.copy(note = value) }

    /** Closes the editor, discarding the draft. */
    fun dismiss() {
        floorJob?.cancel()
        floor = 0
        draft = null
    }

    /**
     * Writes only what changed, then closes the editor. It stays open when the open session has meanwhile
     * logged more sets than chosen. Returns the running save, or null when there is nothing to write.
     */
    fun save(): Job? {
        val saved = draft ?: return null
        if (saving || !saved.canSave) return null
        if (!saved.targetsChanged && !saved.noteChanged) {
            dismiss()
            return null
        }
        saving = true
        return viewModelScope.launch {
            try {
                write(saved)
            } finally {
                saving = false
            }
        }
    }

    private suspend fun write(saved: EditExerciseDraft) {
        if (saved.targetsChanged) {
            val result = planRepository.updateExercise(saved.exerciseId, saved.sets, saved.reps, saved.rir)
            when (result) {
                UpdateExerciseResult.Updated -> Unit
                UpdateExerciseResult.NotFound -> return dismiss()
                is UpdateExerciseResult.BelowLoggedSets -> {
                    floor = result.minSets
                    edit { it.copy(sets = maxOf(it.sets, result.minSets)) }
                    return
                }
            }
        }
        if (saved.noteChanged) planRepository.setExerciseNote(saved.name, saved.note)
        dismiss()
    }

    private fun edit(change: (EditExerciseDraft) -> EditExerciseDraft) {
        draft = draft?.let(change)
    }

    private fun observeFloor(exerciseId: Long) {
        floorJob?.cancel()
        floorJob = viewModelScope.launch {
            sessionRepository.observeLoggedSetFloor(exerciseId).collect { floor = it }
        }
    }

    companion object {
        private const val DRAFT_KEY = "editExerciseDraft"

        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as TrackMyGymGainsApp).container
                EditExerciseViewModel(createSavedStateHandle(), container.planRepository, container.sessionRepository)
            }
        }
    }
}
