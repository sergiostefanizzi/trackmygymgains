package com.trackmygymgains.data.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The theme chosen by the user. */
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
    ;

    /** Whether the app is dark, given whether the system is. */
    fun isDark(systemDark: Boolean): Boolean = when (this) {
        SYSTEM -> systemDark
        LIGHT -> false
        DARK -> true
    }
}

/** Persistence of the theme choice. [mode] is readable synchronously, for the first frame. */
interface ThemeStore {
    val mode: StateFlow<ThemeMode>
    fun setMode(mode: ThemeMode)
}

/** In-memory store, used in tests. */
class InMemoryThemeStore(initial: ThemeMode = ThemeMode.SYSTEM) : ThemeStore {
    private val state = MutableStateFlow(initial)
    override val mode: StateFlow<ThemeMode> = state.asStateFlow()
    override fun setMode(mode: ThemeMode) { state.value = mode }
}

class SharedPreferencesThemeStore(context: Context) : ThemeStore {
    private val prefs = (context.applicationContext ?: context)
        .getSharedPreferences("theme", Context.MODE_PRIVATE)

    private val state = MutableStateFlow(load())
    override val mode: StateFlow<ThemeMode> = state.asStateFlow()

    override fun setMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_MODE, mode.name).apply()
        state.value = mode
    }

    /** Missing or unknown values mean [ThemeMode.SYSTEM]. */
    private fun load(): ThemeMode {
        val saved = prefs.getString(KEY_MODE, null)
        return ThemeMode.entries.firstOrNull { it.name == saved } ?: ThemeMode.SYSTEM
    }

    private companion object {
        const val KEY_MODE = "mode"
    }
}
