package com.trackmygymgains.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.trackmygymgains.ui.workout.SUGGESTION_ALPHA
import org.junit.Assert.assertTrue
import org.junit.Test

/** WCAG AA contrast of the text/background pairs of both colour schemes. */
class ColorContrastTest {

    @Test
    fun lightSchemeIsReadable() = assertReadable(LightColorScheme)

    @Test
    fun darkSchemeIsReadable() = assertReadable(DarkColorScheme)

    private fun assertReadable(scheme: ColorScheme) = with(scheme) {
        listOf(
            "onPrimary on primary" to (onPrimary to primary),
            "onPrimaryContainer on primaryContainer" to (onPrimaryContainer to primaryContainer),
            "onSecondary on secondary" to (onSecondary to secondary),
            "onSecondaryContainer on secondaryContainer" to (onSecondaryContainer to secondaryContainer),
            "onTertiary on tertiary" to (onTertiary to tertiary),
            "onTertiaryContainer on tertiaryContainer" to (onTertiaryContainer to tertiaryContainer),
            "onBackground on background" to (onBackground to background),
            "onSurface on surface" to (onSurface to surface),
            "onSurfaceVariant on surfaceVariant" to (onSurfaceVariant to surfaceVariant),
            "onError on error" to (onError to error),
            "onErrorContainer on errorContainer" to (onErrorContainer to errorContainer),
            "inverseOnSurface on inverseSurface" to (inverseOnSurface to inverseSurface),
            "inversePrimary on inverseSurface" to (inversePrimary to inverseSurface),
            "onSurface on surfaceContainerLowest" to (onSurface to surfaceContainerLowest),
            "onSurface on surfaceContainerHighest" to (onSurface to surfaceContainerHighest),
            "onSurfaceVariant on surface" to (onSurfaceVariant to surface),
            "onSurfaceVariant on surfaceContainerHighest" to (onSurfaceVariant to surfaceContainerHighest),
            "primary on surface" to (primary to surface),
            "tertiary on surface" to (tertiary to surface),
            "error on surface" to (error to surface),
            // Workout screen.
            "onSurfaceVariant on surfaceContainer" to (onSurfaceVariant to surfaceContainer),
            "onSurfaceVariant on surfaceContainerLow" to (onSurfaceVariant to surfaceContainerLow),
            "onSurface on surfaceContainerHigh" to (onSurface to surfaceContainerHigh),
            "suggestion on surface" to
                (onSurfaceVariant.copy(alpha = SUGGESTION_ALPHA).compositeOver(surface) to surface),
        ).forEach { (name, pair) ->
            val ratio = contrast(pair.first, pair.second)
            assertTrue("$name: $ratio", ratio >= 4.5f)
        }
    }

    private fun contrast(a: Color, b: Color): Float {
        val (high, low) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (high + 0.05f) / (low + 0.05f)
    }
}
