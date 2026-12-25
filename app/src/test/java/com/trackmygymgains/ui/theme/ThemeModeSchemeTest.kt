package com.trackmygymgains.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.trackmygymgains.data.settings.InMemoryThemeStore
import com.trackmygymgains.data.settings.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The chosen mode decides the colour scheme, whatever the system theme. */
@RunWith(AndroidJUnit4::class)
class ThemeModeSchemeTest {

    @get:Rule
    val rule = createComposeRule()

    private val store = InMemoryThemeStore()
    private var background = Color.Unspecified

    private fun show() {
        rule.setContent {
            val mode by store.mode.collectAsStateWithLifecycle()
            TrackMyGymGainsTheme(darkTheme = mode.isDark(isSystemInDarkTheme())) {
                background = MaterialTheme.colorScheme.background
            }
        }
    }

    private fun assertBackground(mode: ThemeMode, expected: Color) {
        rule.runOnIdle { store.setMode(mode) }
        rule.runOnIdle { assertEquals(expected, background) }
    }

    @Test
    @Config(qualifiers = "notnight")
    fun withALightSystem() {
        show()

        assertBackground(ThemeMode.DARK, DarkColorScheme.background)
        assertBackground(ThemeMode.LIGHT, LightColorScheme.background)
        assertBackground(ThemeMode.SYSTEM, LightColorScheme.background)
    }

    @Test
    @Config(qualifiers = "night")
    fun withADarkSystem() {
        show()

        assertBackground(ThemeMode.LIGHT, LightColorScheme.background)
        assertBackground(ThemeMode.DARK, DarkColorScheme.background)
        assertBackground(ThemeMode.SYSTEM, DarkColorScheme.background)
    }
}
