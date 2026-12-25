package com.trackmygymgains.ui.history

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.trackmygymgains.ui.theme.TrackMyGymGainsTheme
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HistoryScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val friday = Instant.parse("2026-11-27T18:30:00Z").toEpochMilli()

    private val items = listOf(
        HistoryItem(
            sessionId = 1,
            dayName = "FULL BODY 1",
            startedAt = friday,
            durationMillis = 65 * 60_000L,
            doneSets = 2,
            plannedSets = 18,
        ),
        HistoryItem(
            sessionId = 2,
            dayName = "FULL BODY 2",
            startedAt = friday - 86_400_000L,
            durationMillis = 30 * 60_000L,
            doneSets = 3,
            plannedSets = null,
        ),
    )

    private class Calls {
        val opened = mutableListOf<Long>()
        val deleted = mutableListOf<Long>()
    }

    private fun setContent(state: HistoryUiState, calls: Calls) {
        rule.setContent {
            TrackMyGymGainsTheme {
                HistoryScreen(
                    state = state,
                    onOpenSummary = { calls.opened += it },
                    onDelete = { calls.deleted += it },
                    zone = ZoneOffset.UTC,
                    locale = Locale.ITALIAN,
                )
            }
        }
    }

    private fun awaitTag(tag: String) {
        rule.waitUntil(5_000) {
            rule.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun item(id: Long, dayName: String, startedAt: String) = HistoryItem(
        sessionId = id,
        dayName = dayName,
        startedAt = Instant.parse(startedAt).toEpochMilli(),
        durationMillis = 45 * 60_000L,
        doneSets = 1,
        plannedSets = 4,
    )

    @Test
    fun showsDateDayDurationAndSetsOfEachCard() {
        setContent(HistoryUiState.Content(items), Calls())
        awaitTag(HistoryTags.CARD)

        rule.onAllNodes(hasTestTag(HistoryTags.CARD)).assertCountEquals(2)
        rule.onNodeWithText("ven 27 nov · 18:30").assertIsDisplayed()
        rule.onNodeWithText("FULL BODY 1").assertIsDisplayed()
        rule.onNodeWithText("Durata: 1 h 05 min").assertIsDisplayed()
        rule.onNodeWithText("2/18 serie").assertIsDisplayed()
        rule.onNodeWithText("FULL BODY 2").assertIsDisplayed()
        rule.onNodeWithText("3 serie").assertIsDisplayed()
    }

    @Test
    fun workoutsOfOneMonthShareOneHeader() {
        setContent(HistoryUiState.Content(items), Calls())
        awaitTag(HistoryTags.MONTH)

        rule.onAllNodes(hasTestTag(HistoryTags.MONTH)).assertCountEquals(1)
        rule.onNodeWithTag(HistoryTags.MONTH).assert(hasText("Novembre 2026"))
    }

    @Test
    fun monthHeadersFollowNewestFirstAndSplitAtTheYearChange() {
        val newestFirst = listOf(
            item(10, "FULL BODY 1", "2027-01-05T10:00:00Z"),
            item(11, "FULL BODY 2", "2026-12-28T10:00:00Z"),
            item(12, "FULL BODY 3", "2026-12-03T10:00:00Z"),
        )
        setContent(HistoryUiState.Content(newestFirst), Calls())
        awaitTag(HistoryTags.MONTH)

        rule.onAllNodes(hasTestTag(HistoryTags.MONTH)).assertCountEquals(2)
        rule.onAllNodes(hasTestTag(HistoryTags.MONTH))[0].assert(hasText("Gennaio 2027"))
        rule.onAllNodes(hasTestTag(HistoryTags.MONTH))[1].assert(hasText("Dicembre 2026"))
        rule.onAllNodes(hasTestTag(HistoryTags.CARD)).assertCountEquals(3)
    }

    @Test
    fun importedCardShowsDateOnlyImportedLabelAndNoDuration() {
        val imported = HistoryItem(
            sessionId = 3,
            dayName = "FULL BODY 3",
            startedAt = Instant.parse("2026-10-13T12:00:00Z").toEpochMilli(),
            durationMillis = 0,
            doneSets = 4,
            plannedSets = 9,
            imported = true,
        )
        setContent(HistoryUiState.Content(listOf(imported)), Calls())
        awaitTag(HistoryTags.CARD)

        rule.onNodeWithText("mar 13 ott 2026").assertIsDisplayed()
        rule.onNodeWithText("Importato").assertIsDisplayed()
        rule.onNodeWithTag(HistoryTags.DURATION).assertDoesNotExist()
        rule.onNodeWithText("4/9 serie").assertIsDisplayed()
    }

    @Test
    fun appCardHasNoImportedLabel() {
        setContent(HistoryUiState.Content(items), Calls())
        awaitTag(HistoryTags.CARD)

        rule.onNodeWithTag(HistoryTags.IMPORTED).assertDoesNotExist()
    }

    @Test
    fun emptyStateWhenNothingFinished() {
        setContent(HistoryUiState.Content(emptyList()), Calls())
        awaitTag(HistoryTags.EMPTY)

        rule.onNodeWithTag(HistoryTags.EMPTY).assertIsDisplayed()
        rule.onNodeWithText("Ancora nessun allenamento").assertIsDisplayed()
        rule.onNodeWithText("Qui troverai gli allenamenti completati.").assertIsDisplayed()
    }

    @Test
    fun tappingCardOpensItsSummary() {
        val calls = Calls()
        setContent(HistoryUiState.Content(items), calls)
        awaitTag(HistoryTags.CARD)

        rule.onAllNodes(hasTestTag(HistoryTags.CARD))[0].performClick()
        rule.onAllNodes(hasTestTag(HistoryTags.CARD))[1].performClick()

        assertEquals(listOf(1L, 2L), calls.opened)
        assertEquals(0, calls.deleted.size)
    }

    @Test
    fun deleteDialogDismissKeepsSession() {
        val calls = Calls()
        setContent(HistoryUiState.Content(items), calls)
        awaitTag(HistoryTags.DELETE)

        rule.onAllNodes(hasTestTag(HistoryTags.DELETE)).onFirst().performClick()
        rule.onNodeWithText("Eliminare l'allenamento?").assertIsDisplayed()
        rule.onNodeWithText("Le serie registrate verranno cancellate.").assertIsDisplayed()
        rule.onNodeWithTag(HistoryTags.DELETE_DISMISS).performClick()

        rule.onAllNodes(hasTestTag(HistoryTags.DELETE_CONFIRM)).assertCountEquals(0)
        assertEquals(0, calls.deleted.size)
        assertEquals(0, calls.opened.size)
    }

    @Test
    fun deleteDialogConfirmDeletesThatSession() {
        val calls = Calls()
        setContent(HistoryUiState.Content(items), calls)
        awaitTag(HistoryTags.DELETE)

        rule.onAllNodes(hasTestTag(HistoryTags.DELETE)).onFirst().performClick()
        rule.onNodeWithTag(HistoryTags.DELETE_CONFIRM).performClick()

        assertEquals(listOf(1L), calls.deleted)
        assertEquals(0, calls.opened.size)
    }
}
