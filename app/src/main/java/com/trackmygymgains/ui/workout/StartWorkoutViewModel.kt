package com.trackmygymgains.ui.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.trackmygymgains.TrackMyGymGainsApp
import com.trackmygymgains.data.repo.PlanRepository
import com.trackmygymgains.data.repo.SessionRepository
import com.trackmygymgains.data.repo.dayNameKey
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A day that can be started. */
data class StartDayUi(
    val id: Long,
    val name: String,
    val exerciseCount: Int,
    val setCount: Int,
    /** Start time of the latest finished workout of a day with this name, null if never done. */
    val lastDoneAt: Long?,
)

sealed interface StartWorkoutUiState {
    data object Loading : StartWorkoutUiState

    data object NoPlan : StartWorkoutUiState

    data class Content(val days: List<StartDayUi>) : StartWorkoutUiState
}

/** Day chooser of the workout section. */
class StartWorkoutViewModel(
    planRepository: PlanRepository,
    private val sessionRepository: SessionRepository,
) : ViewModel() {

    val state: StateFlow<StartWorkoutUiState> = combine(
        planRepository.observeActivePlan(),
        sessionRepository.observeLastDoneByDayName(),
    ) { plan, lastDone ->
        if (plan == null) {
            StartWorkoutUiState.NoPlan
        } else {
            StartWorkoutUiState.Content(
                plan.days.map { day ->
                    StartDayUi(
                        id = day.id,
                        name = day.name,
                        exerciseCount = day.exercises.size,
                        setCount = day.exercises.sumOf { it.sets },
                        lastDoneAt = lastDone[dayNameKey(day.name)],
                    )
                },
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StartWorkoutUiState.Loading)

    /** Guards against double taps while a start is in flight. Only touched on the main thread. */
    private var starting = false

    /** Starts a session for [dayId]; [WorkoutTabViewModel] notices it and shows the workout. */
    fun startWorkout(dayId: Long) {
        if (starting) return
        starting = true
        viewModelScope.launch {
            try {
                sessionRepository.startSession(dayId)
            } catch (e: IllegalStateException) {
                // A session was opened meanwhile: the section shows it.
            } finally {
                starting = false
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as TrackMyGymGainsApp).container
                StartWorkoutViewModel(container.planRepository, container.sessionRepository)
            }
        }
    }
}
