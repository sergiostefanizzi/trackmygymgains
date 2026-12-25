package com.trackmygymgains.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.trackmygymgains.TrackMyGymGainsApp
import com.trackmygymgains.data.repo.PlanRepository
import com.trackmygymgains.data.settings.ThemeMode
import com.trackmygymgains.data.settings.ThemeStore
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** What the settings show of the active plan. */
data class ActivePlanInfo(val name: String, val importedAt: Long)

class SettingsViewModel(
    private val themeStore: ThemeStore,
    planRepository: PlanRepository,
) : ViewModel() {
    val themeMode: StateFlow<ThemeMode> = themeStore.mode

    /** Null without a plan, and until the database has answered. */
    val activePlan: StateFlow<ActivePlanInfo?> = planRepository.observeActivePlan()
        .map { plan -> plan?.let { ActivePlanInfo(it.name, it.importedAt) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setThemeMode(mode: ThemeMode) = themeStore.setMode(mode)

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as TrackMyGymGainsApp
                SettingsViewModel(app.container.themeStore, app.container.planRepository)
            }
        }
    }
}
