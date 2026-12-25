package com.trackmygymgains.ui.workout

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.trackmygymgains.ui.home.HomeTags
import com.trackmygymgains.ui.theme.TrackMyGymGainsTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class StartWorkoutScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val state = StartWorkoutUiState.Content(
        listOf(
            StartDayUi(1, "FULL BODY 1", 7, 20, Instant.parse("2026-12-14T10:00:00Z").toEpochMilli()),
            StartDayUi(2, "FULL BODY 2", 1, 3, null),
        ),
    )

    @Test
    fun showsPromptCountsAndLastDoneAndStartsTheChosenDay() {
        val started = mutableListOf<Long>()
        rule.setContent {
            TrackMyGymGainsTheme {
                StartWorkoutScreen(
                    state = state,
                    onImport = {},
                    onStartDay = { started += it },
                    zone = ZoneOffset.UTC,
                    locale = Locale.ITALIAN,
                    currentYear = 2026,
                )
            }
        }

        rule.onNodeWithText("Quale allenamento vuoi fare?").assertIsDisplayed()
        rule.onNodeWithText("7 esercizi · 20 serie").assertIsDisplayed()
        rule.onNodeWithText("Ultima volta 14 dic").assertIsDisplayed()
        rule.onNodeWithText("1 esercizio · 3 serie").assertIsDisplayed()
        rule.onNodeWithText("Mai fatto").assertIsDisplayed()
        rule.onNodeWithTag(HomeTags.startTag(2)).performClick()

        assertEquals(listOf(2L), started)
    }
}
