package com.trackmygymgains.data.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ThemeStoreTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun defaultsToSystem() {
        assertEquals(ThemeMode.SYSTEM, SharedPreferencesThemeStore(context).mode.value)
    }

    @Test
    fun choiceIsEmittedAndPersistsAcrossInstances() {
        for (mode in listOf(ThemeMode.DARK, ThemeMode.LIGHT, ThemeMode.SYSTEM)) {
            val store = SharedPreferencesThemeStore(context)
            store.setMode(mode)
            assertEquals(mode, store.mode.value)
            assertEquals(mode, SharedPreferencesThemeStore(context).mode.value)
        }
    }

    @Test
    fun unknownStoredValueFallsBackToSystem() {
        context.getSharedPreferences("theme", Context.MODE_PRIVATE).edit().putString("mode", "SEPIA").commit()

        assertEquals(ThemeMode.SYSTEM, SharedPreferencesThemeStore(context).mode.value)
    }

    @Test
    fun onlySystemModeFollowsTheSystem() {
        for (systemDark in listOf(false, true)) {
            assertEquals(systemDark, ThemeMode.SYSTEM.isDark(systemDark))
            assertEquals(false, ThemeMode.LIGHT.isDark(systemDark))
            assertEquals(true, ThemeMode.DARK.isDark(systemDark))
        }
    }
}
