package com.trackmygymgains

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextEquals
import org.junit.Assert.assertTrue
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import com.trackmygymgains.ui.summary.SummaryTags
import com.trackmygymgains.ui.workout.WorkoutTags
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.trackmygymgains.data.plan.ParsedPlan
import com.trackmygymgains.testing.InMemoryContainerRule
import com.trackmygymgains.testing.REFERENCE_SHEET_NAME
import com.trackmygymgains.testing.referencePlanExpected
import com.trackmygymgains.ui.day.DayDetailTags
import com.trackmygymgains.ui.history.HistoryTags
import com.trackmygymgains.ui.home.HomeTags
import com.trackmygymgains.ui.importplan.ImportTags
import androidx.test.rule.GrantPermissionRule
import android.Manifest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityTest {

    private val containerRule = InMemoryContainerRule()
    private val notificationPermission = GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)
    private val composeRule = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val chain: RuleChain = RuleChain.outerRule(containerRule).around(notificationPermission).around(composeRule)

    @Test
    fun withoutPlanShowsOnboarding() {
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag(ImportTags.PICK_FILE)).fetchSemanticsNodes().isNotEmpty()
        }
        val label = InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.import_pick_file)
        composeRule.onNodeWithText(label).assertIsDisplayed()
    }
}

@RunWith(AndroidJUnit4::class)
class MainActivityWithPlanTest {

    private val containerRule = InMemoryContainerRule(
        ParsedPlan(REFERENCE_SHEET_NAME, referencePlanExpected, emptyList()),
    )
    private val notificationPermission = GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)
    private val composeRule = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val chain: RuleChain = RuleChain.outerRule(containerRule).around(notificationPermission).around(composeRule)

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun withPlanShowsHomeAndCanOpenImport() {
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasText("FULL BODY 1", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("FULL BODY 1 · 7 esercizi").assertIsDisplayed()

        composeRule.onNodeWithTag(HomeTags.MENU).performClick()
        composeRule.onNodeWithTag(HomeTags.IMPORT_NEW).performClick()
        composeRule.onNodeWithTag(ImportTags.PICK_FILE).assertIsDisplayed()
    }

    @Test
    fun startWorkoutBackToHomeResumeThenCancel() {
        val back = context.getString(R.string.workout_back)
        val start = context.getString(R.string.home_start_workout)

        waitForText("FULL BODY 1 · 7 esercizi")
        composeRule.onAllNodesWithText(start).onFirst().performClick()

        waitForText("PULL UP")

        composeRule.onAllNodes(hasTestTag(WorkoutTags.LOAD_FIELD)).onFirst().performTextInput("0")
        composeRule.onAllNodes(hasTestTag(WorkoutTags.REPS_FIELD)).onFirst().performTextInput("6")
        composeRule.onAllNodes(hasTestTag(WorkoutTags.SUBMIT)).onFirst().performClick()
        val summary = "1 · 0 kg × 6 · Buffer RIR 1"
        waitForText(summary)
        composeRule.onNodeWithText("FULL BODY 1").assertIsDisplayed()

        composeRule.onNodeWithContentDescription(back).performClick()
        waitForTag(HomeTags.OPEN_SESSION)
        composeRule.onNodeWithTag(HomeTags.OPEN_SESSION).assertIsDisplayed()

        composeRule.onNodeWithTag(HomeTags.RESUME).performClick()
        waitForText(summary)

        composeRule.onNodeWithContentDescription(back).performClick()
        waitForTag(HomeTags.CANCEL_SESSION)
        composeRule.onNodeWithTag(HomeTags.CANCEL_SESSION).performClick()
        composeRule.onNodeWithTag(HomeTags.CANCEL_CONFIRM).performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag(HomeTags.OPEN_SESSION)).fetchSemanticsNodes().isEmpty()
        }
        composeRule.onAllNodesWithText(start).onFirst().assertIsEnabled()
    }

    @Test
    fun finishWorkoutShowsSummaryAndBackToHomeClosesSession() {
        val start = context.getString(R.string.home_start_workout)
        val totalSets = referencePlanExpected.first().exercises.sumOf { it.sets }

        waitForText("FULL BODY 1 · 7 esercizi")
        composeRule.onAllNodesWithText(start).onFirst().performClick()
        waitForText("PULL UP")

        composeRule.onAllNodes(hasTestTag(WorkoutTags.LOAD_FIELD)).onFirst().performTextInput("80")
        composeRule.onAllNodes(hasTestTag(WorkoutTags.REPS_FIELD)).onFirst().performTextInput("8")
        composeRule.onAllNodes(hasTestTag(WorkoutTags.SUBMIT)).onFirst().performClick()
        waitForText("1 · 80 kg × 8 · Buffer RIR 1")

        // The finish button is the item after the 7 exercise cards; lazy items are not composed until scrolled.
        composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(referencePlanExpected.first().exercises.size)
        composeRule.onNodeWithTag(WorkoutTags.FINISH).performClick()
        composeRule.onNodeWithTag(WorkoutTags.FINISH_CONFIRM).performClick()

        waitForTag(SummaryTags.HOME)
        composeRule.onNodeWithText("1/$totalSets serie").assertIsDisplayed()

        // Summary list: header, one card per exercise, then the home button.
        composeRule.onNode(hasScrollToIndexAction())
            .performScrollToIndex(referencePlanExpected.first().exercises.size + 1)
        composeRule.onNodeWithTag(SummaryTags.HOME).performClick()
        waitForText("FULL BODY 1 · 7 esercizi")
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag(HomeTags.OPEN_SESSION)).fetchSemanticsNodes().isEmpty()
        }
        composeRule.onAllNodesWithText(start).onFirst().assertIsEnabled()
    }

    @Test
    fun loggingSetShowsRestBannerAndSkipHidesIt() {
        val start = context.getString(R.string.home_start_workout)
        waitForText("FULL BODY 1 · 7 esercizi")
        composeRule.onAllNodesWithText(start).onFirst().performClick()
        waitForText("PULL UP")

        composeRule.onAllNodes(hasTestTag(WorkoutTags.LOAD_FIELD)).onFirst().performTextInput("80")
        composeRule.onAllNodes(hasTestTag(WorkoutTags.REPS_FIELD)).onFirst().performTextInput("6")
        composeRule.onAllNodes(hasTestTag(WorkoutTags.SUBMIT)).onFirst().performClick()

        waitForTag(WorkoutTags.REST_BANNER)
        composeRule.onNodeWithTag(WorkoutTags.REST_LABEL).assertTextEquals("PULL UP")
        val time = composeRule.onNodeWithTag(WorkoutTags.REST_TIME).fetchSemanticsNode()
            .config[SemanticsProperties.Text].joinToString("") { it.text }
        assertTrue("unexpected rest time $time", time.startsWith("2:5") || time == "3:00")

        composeRule.onNodeWithTag(WorkoutTags.REST_SKIP).performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag(WorkoutTags.REST_BANNER)).fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun finishedWorkoutIsInHistoryAndSummaryFromHistoryGoesBackToIt() {
        val start = context.getString(R.string.home_start_workout)
        val summaryBack = context.getString(R.string.summary_back)
        val totalSets = referencePlanExpected.first().exercises.sumOf { it.sets }
        val summaryButtonIndex = referencePlanExpected.first().exercises.size + 1

        waitForText("FULL BODY 1 · 7 esercizi")
        composeRule.onAllNodesWithText(start).onFirst().performClick()
        waitForText("PULL UP")
        composeRule.onAllNodes(hasTestTag(WorkoutTags.LOAD_FIELD)).onFirst().performTextInput("80")
        composeRule.onAllNodes(hasTestTag(WorkoutTags.REPS_FIELD)).onFirst().performTextInput("8")
        composeRule.onAllNodes(hasTestTag(WorkoutTags.SUBMIT)).onFirst().performClick()
        waitForText("1 · 80 kg × 8 · Buffer RIR 1")
        composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(referencePlanExpected.first().exercises.size)
        composeRule.onNodeWithTag(WorkoutTags.FINISH).performClick()
        composeRule.onNodeWithTag(WorkoutTags.FINISH_CONFIRM).performClick()

        waitForText(context.getString(R.string.summary_title))
        composeRule.onNodeWithText("1/$totalSets serie").assertIsDisplayed()
        composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(summaryButtonIndex)
        composeRule.onNodeWithTag(SummaryTags.HOME).performClick()
        waitForText("FULL BODY 1 · 7 esercizi")

        composeRule.onNodeWithTag(HomeTags.MENU).performClick()
        composeRule.onNodeWithTag(HomeTags.HISTORY).performClick()
        waitForTag(HistoryTags.CARD)
        composeRule.onNodeWithText("FULL BODY 1").assertIsDisplayed()
        composeRule.onNodeWithText("1/$totalSets serie").assertIsDisplayed()

        composeRule.onNodeWithTag(HistoryTags.CARD).performClick()
        waitForText(context.getString(R.string.summary_title))
        composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(summaryButtonIndex)
        composeRule.onNodeWithText(summaryBack).assertIsDisplayed()
        composeRule.onNodeWithTag(SummaryTags.HOME).performClick()

        waitForTag(HistoryTags.CARD)
        composeRule.onNodeWithTag(HistoryTags.CARD).assertIsDisplayed()
    }

    @Test
    fun dayDetailDoesNotStartASessionUntilAsked() {
        val back = context.getString(R.string.workout_back)
        val dayTitle = "FULL BODY 1 · 7 esercizi"

        waitForText(dayTitle)
        composeRule.onNodeWithText(dayTitle, useUnmergedTree = true).performClick()
        waitForText("PULL UP")
        composeRule.onNodeWithContentDescription(back).performClick()
        waitForText(dayTitle)
        composeRule.onNodeWithTag(HomeTags.OPEN_SESSION).assertDoesNotExist()

        composeRule.onNodeWithText(dayTitle, useUnmergedTree = true).performClick()
        waitForText("PULL UP")
        composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(referencePlanExpected.first().exercises.size)
        composeRule.onNodeWithTag(DayDetailTags.START).performClick()
        waitForTag(WorkoutTags.LOAD_FIELD)

        composeRule.onNodeWithContentDescription(back).performClick()
        waitForTag(HomeTags.OPEN_SESSION)
        composeRule.onNodeWithTag(HomeTags.OPEN_SESSION).assertIsDisplayed()
    }

    private fun waitForText(text: String) {
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForTag(tag: String) {
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
