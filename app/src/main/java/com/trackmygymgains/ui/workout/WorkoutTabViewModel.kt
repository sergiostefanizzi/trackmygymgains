package com.trackmygymgains.ui.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.trackmygymgains.TrackMyGymGainsApp
import com.trackmygymgains.data.repo.SessionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the root of the workout section shows. */
sealed interface WorkoutTabState {
    data object Loading : WorkoutTabState

    /** No open session: the days that can be started. */
    data object Idle : WorkoutTabState

    data class Open(val sessionId: Long) : WorkoutTabState

    /** The open session has just been finished: its summary has to be shown, then [WorkoutTabViewModel.onSummaryOpened]. */
    data class Finished(val sessionId: Long) : WorkoutTabState
}

/**
 * Follows the open session. It outlives the workout screen, which leaves the composition as soon as its
 * session ends, so the move to the summary is driven from here.
 */
class WorkoutTabViewModel(private val sessionRepository: SessionRepository) : ViewModel() {

    private val mutableState = MutableStateFlow<WorkoutTabState>(WorkoutTabState.Loading)
    val state: StateFlow<WorkoutTabState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            var previous: Long? = null
            sessionRepository.observeOpenSession().map { it?.id }.distinctUntilChanged().collect { id ->
                val closed = previous
                previous = id
                mutableState.value = when {
                    id != null -> WorkoutTabState.Open(id)
                    // A discarded session no longer exists; a finished one has an end time.
                    closed != null && sessionRepository.observeSession(closed).first()?.endedAt != null ->
                        WorkoutTabState.Finished(closed)
                    else -> WorkoutTabState.Idle
                }
            }
        }
    }

    fun onSummaryOpened() {
        mutableState.update { if (it is WorkoutTabState.Finished) WorkoutTabState.Idle else it }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as TrackMyGymGainsApp).container
                WorkoutTabViewModel(container.sessionRepository)
            }
        }
    }
}
