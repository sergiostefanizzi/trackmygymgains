package com.trackmygymgains.ui.day

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.trackmygymgains.TrackMyGymGainsApp
import com.trackmygymgains.data.repo.LastPerformance
import com.trackmygymgains.data.repo.PlanRepository
import com.trackmygymgains.data.repo.PlannedExercise
import com.trackmygymgains.data.repo.SessionRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One exercise of the day, with its most recent finished performance (any plan), if any. */
data class DayExerciseUi(
    val exercise: PlannedExercise,
    val lastPerformance: LastPerformance? = null,
)

sealed interface DayDetailUiState {
    data object Loading : DayDetailUiState

    data object NotFound : DayDetailUiState

    /** [canStart] is false while a session is open. */
    data class Ready(
        val dayName: String,
        val exercises: List<DayExerciseUi>,
        val canStart: Boolean,
    ) : DayDetailUiState
}

/** Read-only view of a plan day. A session is created only by [startWorkout]. */
class DayDetailViewModel(
    private val dayId: Long,
    private val planRepository: PlanRepository,
    private val sessionRepository: SessionRepository,
) : ViewModel() {

    private val started = Channel<Long>(Channel.BUFFERED)

    /** Ids of sessions started from this screen; the route navigates to each one once. */
    val sessionStarted: Flow<Long> = started.receiveAsFlow()

    /** Guards against double taps while a start is in flight. Only touched on the main thread. */
    private var starting = false

    /** The day and its history, looked up again when the finished sessions change. */
    private val day = combine(
        planRepository.observeDay(dayId),
        sessionRepository.observeFinishedSessions().distinctUntilChanged(),
    ) { day, _ ->
        day?.let {
            it.name to it.exercises.map { ex ->
                DayExerciseUi(ex, sessionRepository.lastPerformanceWithDate(ex.name))
            }
        }
    }

    val state: StateFlow<DayDetailUiState> = combine(day, sessionRepository.observeOpenSession()) { day, open ->
        if (day == null) {
            DayDetailUiState.NotFound
        } else {
            DayDetailUiState.Ready(dayName = day.first, exercises = day.second, canStart = open == null)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DayDetailUiState.Loading)

    /** Starts a session for this day. Ignored while another start is running or a session is already open. */
    fun startWorkout() {
        if (starting) return
        starting = true
        viewModelScope.launch {
            try {
                started.send(sessionRepository.startSession(dayId))
            } catch (e: IllegalStateException) {
                // A session was opened meanwhile: the state disables the button.
            } finally {
                starting = false
            }
        }
    }

    companion object {
        /** Navigation argument holding the day id. */
        const val DAY_ID_ARG = "dayId"

        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as TrackMyGymGainsApp).container
                val dayId = checkNotNull(createSavedStateHandle().get<Long>(DAY_ID_ARG)) {
                    "$DAY_ID_ARG navigation argument missing"
                }
                DayDetailViewModel(dayId, container.planRepository, container.sessionRepository)
            }
        }
    }
}
