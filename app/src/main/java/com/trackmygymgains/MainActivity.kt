package com.trackmygymgains

import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.drawable.toDrawable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trackmygymgains.ui.navigation.AppNavHost
import com.trackmygymgains.ui.theme.DarkColorScheme
import com.trackmygymgains.ui.theme.LightColorScheme
import com.trackmygymgains.ui.theme.TrackMyGymGainsTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val themeStore = (application as TrackMyGymGainsApp).container.themeStore
        // Before the first frame, so that a forced theme does not flash the other colour.
        val nightMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        applyWindowTheme(themeStore.mode.value.isDark(nightMode == Configuration.UI_MODE_NIGHT_YES))
        setContent {
            val mode by themeStore.mode.collectAsStateWithLifecycle()
            val dark = mode.isDark(isSystemInDarkTheme())
            DisposableEffect(dark) {
                applyWindowTheme(dark)
                onDispose {}
            }
            TrackMyGymGainsTheme(darkTheme = dark) {
                AppNavHost()
            }
        }
    }

    /** System bar icons and window background follow the theme of the app, not that of the system. */
    private fun applyWindowTheme(dark: Boolean) {
        val bars = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        // No contrast scrim behind the bottom bar.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = false
        val scheme = if (dark) DarkColorScheme else LightColorScheme
        window.setBackgroundDrawable(scheme.background.toArgb().toDrawable())
    }
}
