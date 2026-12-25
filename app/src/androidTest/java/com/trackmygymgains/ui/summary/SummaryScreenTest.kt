package com.trackmygymgains.ui.summary

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.trackmygymgains.data.model.SetOutcome
import com.trackmygymgains.data.repo.LoggedSet
import com.trackmygymgains.data.repo.PlannedExercise
import com.trackmygymgains.ui.theme.TrackMyGymGainsTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class SummaryScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val pullUp = PlannedExercise(1, 0, "PULL UP", 3, "4-6", "1-2", 180, null)
    private val dips = PlannedExercise(2, 1, "DISTENSIONI", 2, "6-8", "1-2", 180, null)

    private fun state() = SummaryUiState.Ready(
        dayName = "FULL BODY 1",
        durationMillis = 65 * 60_000L,
        plannedSets = 5,
        doneSets = 2,
        exercises = listOf(
            SummaryExercise(
                pullUp,
                listOf(
                    LoggedSet(1, 1, 1, 82.5, 6, SetOutcome.BUFFER, 2, 0),
                    LoggedSet(2, 1, 2, 80.0, 5, SetOutcome.FAILURE, null, 0),
                ),
            ),
            SummaryExercise(dips, emptyList()),
        ),
    )

    private fun awaitRows(count: Int) {
        rule.waitUntil(5_000) {
            rule.onAllNodes(hasTestTag(SummaryTags.SET_ROW)).fetchSemanticsNodes().size == count
        }
    }

    @Test
    fun showsDayDurationSetsTotalAndExerciseLines() {
        rule.setContent { TrackMyGymGainsTheme { SummaryScreen(state = state(), onHome = {}) } }
        rule.waitUntil(5_000) {
            rule.onAllNodes(hasTestTag(SummaryTags.DURATION)).fetchSemanticsNodes().isNotEmpty()
        }

        rule.onNodeWithText("FULL BODY 1").assertIsDisplayed()
        rule.onNodeWithTag(SummaryTags.DATE).assertIsDisplayed()
        rule.onNodeWithTag(SummaryTags.DURATION).assertIsDisplayed()
        rule.onNodeWithTag(SummaryTags.DURATION).assert(hasText("1 h 05 min"))
        rule.onNodeWithTag(SummaryTags.SETS_TOTAL).assert(hasText("2/5"))
        rule.onNodeWithText("PULL UP").assertIsDisplayed()
        rule.onNodeWithText("2 serie").assertIsDisplayed()
        rule.onNodeWithText("0 serie").assertIsDisplayed()
        rule.onNodeWithText("82,5 kg × 6").assertIsDisplayed()
        rule.onNodeWithText("Buffer RIR 2").assertIsDisplayed()
        rule.onNodeWithText("80 kg × 5").assertIsDisplayed()
        rule.onNodeWithText("Cedimento").assertIsDisplayed()
        rule.onNodeWithText("Nessuna serie registrata").assertIsDisplayed()
    }

    @Test
    fun setRowsKeepNumberLoadRepsAndOutcomeTogether() {
        rule.setContent { TrackMyGymGainsTheme { SummaryScreen(state = state(), onHome = {}) } }
        awaitRows(2)

        rule.onAllNodes(hasTestTag(SummaryTags.SET_ROW))[0]
            .assert(hasText("82,5 kg × 6") and hasText("Buffer RIR 2"))
        rule.onAllNodes(hasTestTag(SummaryTags.SET_ROW))[1]
            .assert(hasText("80 kg × 5") and hasText("Cedimento"))
    }

    @Test
    fun importedSummaryHidesDurationAndShowsDateNotesAndMissingRir() {
        val imported = state().copy(
            imported = true,
            startedAt = Instant.parse("2026-10-13T12:00:00Z").toEpochMilli(),
            exercises = listOf(
                SummaryExercise(
                    pullUp,
                    listOf(
                        LoggedSet(1, 1, 1, 40.0, 6, SetOutcome.BUFFER, null, 0),
                        LoggedSet(2, 1, 2, 40.0, 5, SetOutcome.BUFFER, 0, 0),
                    ),
                    note = "ottima giornata",
                ),
                SummaryExercise(dips, emptyList(), note = "saltato per il ginocchio"),
            ),
        )
        rule.setContent {
            TrackMyGymGainsTheme {
                SummaryScreen(state = imported, onHome = {}, zone = ZoneOffset.UTC, locale = Locale.ITALIAN)
            }
        }
        rule.waitUntil(5_000) {
            rule.onAllNodes(hasTestTag(SummaryTags.DATE)).fetchSemanticsNodes().isNotEmpty()
        }

        rule.onNodeWithTag(SummaryTags.DURATION).assertDoesNotExist()
        rule.onNodeWithTag(SummaryTags.DATE).assert(hasText("mar 13 ott 2026"))
        rule.onNodeWithText("Importato dalla scheda").assertIsDisplayed()
        rule.onNodeWithText("40 kg × 6").assertIsDisplayed()
        rule.onNodeWithText("Buffer RIR n/d").assertIsDisplayed()
        rule.onNodeWithText("Buffer RIR 0").assertIsDisplayed()
        rule.onNodeWithText("ottima giornata").assertIsDisplayed()
        rule.onNodeWithText("DISTENSIONI").assertIsDisplayed()
        rule.onNodeWithText("saltato per il ginocchio").assertIsDisplayed()
    }

    @Test
    fun setRowsAreNumberedInOrderAndOnePerSet() {
        rule.setContent { TrackMyGymGainsTheme { SummaryScreen(state = state(), onHome = {}) } }
        awaitRows(2)

        rule.onAllNodes(hasTestTag(SummaryTags.SET_ROW)).assertCountEquals(2)
        rule.onAllNodes(hasTestTag(SummaryTags.EXERCISE_CARD)).assertCountEquals(2)
        rule.onAllNodes(hasTestTag(SummaryTags.SET_ROW))[0].assert(hasText("1"))
        rule.onAllNodes(hasTestTag(SummaryTags.SET_ROW))[1].assert(hasText("2"))
    }

    @Test
    fun exerciseCardsDoNotShowThePlannedValuesOfTheCurrentPlan() {
        rule.setContent { TrackMyGymGainsTheme { SummaryScreen(state = state(), onHome = {}) } }
        awaitRows(2)

        rule.onNodeWithText("2/3 serie").assertDoesNotExist()
        rule.onNodeWithText("0/2 serie").assertDoesNotExist()
        rule.onNodeWithText("4-6", substring = true).assertDoesNotExist()
        rule.onNodeWithText("6-8", substring = true).assertDoesNotExist()
    }

    @Test
    fun homeButtonInvokesCallback() {
        var homeCalls = 0
        rule.setContent {
            TrackMyGymGainsTheme { SummaryScreen(state = state(), onHome = { homeCalls++ }) }
        }
        rule.waitUntil(5_000) {
            rule.onAllNodes(hasTestTag(SummaryTags.HOME)).fetchSemanticsNodes().isNotEmpty()
        }

        rule.onNodeWithText("Fine").assertIsDisplayed()
        rule.onNodeWithTag(SummaryTags.HOME).performClick()

        assertEquals(1, homeCalls)
    }
}
