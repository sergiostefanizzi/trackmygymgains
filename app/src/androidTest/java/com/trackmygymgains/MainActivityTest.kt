package com.trackmygymgains

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.performScrollTo
import com.trackmygymgains.ui.common.NoPlanTags
import com.trackmygymgains.ui.navigation.BottomBarTags
import com.trackmygymgains.ui.settings.SettingsTags
import com.trackmygymgains.ui.workout.WorkoutTabTags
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
import com.trackmygymgains.ui.day.EditExerciseTags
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
    fun withoutPlanShowsEmptyStateThatOpensImport() {
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag(NoPlanTags.IMPORT)).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag(NoPlanTags.IMPORT).performClick()

        composeRule.onNodeWithTag(ImportTags.PICK_FILE).assertIsDisplayed()
        composeRule.onNodeWithTag(BottomBarTags.SETTINGS).assertIsSelected()
        composeRule.onNodeWithContentDescription(
            InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.import_back),
        ).performClick()
        composeRule.onNodeWithTag(SettingsTags.IMPORT).assertIsDisplayed()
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

    private val dayTitle = "FULL BODY 1"
    private val firstDay = referencePlanExpected.first()
    private val totalSets = firstDay.exercises.sumOf { it.sets }

    @Test
    fun allSectionsReachableAndImportOpensFromSettings() {
        waitForText(dayTitle)
        openSection(BottomBarTags.WORKOUT)
        composeRule.onNodeWithTag(WorkoutTabTags.DAY_LIST).assertIsDisplayed()
        openSection(BottomBarTags.HISTORY)
        composeRule.onNodeWithTag(HistoryTags.EMPTY).assertIsDisplayed()
        openSection(BottomBarTags.SETTINGS)
        composeRule.onNodeWithTag(SettingsTags.IMPORT).performClick()
        composeRule.onNodeWithTag(ImportTags.PICK_FILE).assertIsDisplayed()
        openSection(BottomBarTags.PLAN)
        composeRule.onNodeWithText(dayTitle).assertIsDisplayed()
    }

    @Test
    fun switchingSectionKeepsStackAndScrollAndReselectingPopsToRoot() {
        waitForText(dayTitle)
        composeRule.onNodeWithText(dayTitle, useUnmergedTree = true).performClick()
        waitForTag(DayDetailTags.START)
        // Summary line, then one card per exercise.
        composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(firstDay.exercises.size)

        openSection(BottomBarTags.HISTORY)
        openSection(BottomBarTags.PLAN)
        composeRule.onNodeWithTag(DayDetailTags.START).assertIsDisplayed()
        composeRule.onNodeWithText(firstDay.exercises.last().name).assertIsDisplayed()

        openSection(BottomBarTags.PLAN)
        composeRule.onNodeWithText(dayTitle).assertIsDisplayed()
        composeRule.onNodeWithTag(DayDetailTags.START).assertDoesNotExist()
    }

    @Test
    fun systemBackFromASectionRootGoesToTheStartSection() {
        waitForText(dayTitle)
        openSection(BottomBarTags.SETTINGS)

        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(BottomBarTags.PLAN).assertIsSelected()
        composeRule.onNodeWithText(dayTitle).assertIsDisplayed()
    }

    @Test
    fun startFromPlanResumeThenCancelFromOverflow() {
        startFromPlan()
        logSet("0", "6")
        val summary = "0 kg × 6"
        waitForText(summary)
        composeRule.onNodeWithTag(BottomBarTags.WORKOUT).assertIsSelected()

        openSection(BottomBarTags.PLAN)
        composeRule.onNodeWithTag(HomeTags.OPEN_SESSION).assertIsDisplayed()
        composeRule.onNodeWithTag(HomeTags.RESUME).performClick()
        waitForText(summary)

        composeRule.onNodeWithTag(WorkoutTags.MENU).performClick()
        composeRule.onNodeWithTag(WorkoutTags.CANCEL_SESSION).performClick()
        composeRule.onNodeWithTag(WorkoutTags.CANCEL_CONFIRM).performClick()
        waitForTag(WorkoutTabTags.DAY_LIST)
        composeRule.onNodeWithText(context.getString(R.string.workout_not_found)).assertDoesNotExist()

        openSection(BottomBarTags.PLAN)
        composeRule.onNodeWithTag(HomeTags.OPEN_SESSION).assertDoesNotExist()
        composeRule.onAllNodesWithText(context.getString(R.string.home_start_workout)).onFirst().assertIsEnabled()
    }

    @Test
    fun workoutBadgeShowsOnlyWhileASessionIsOpen() {
        waitForText(dayTitle)
        assertWorkoutBadge(shown = false)

        startFromPlan()
        assertWorkoutBadge(shown = true)

        composeRule.onNodeWithTag(WorkoutTags.MENU).performClick()
        composeRule.onNodeWithTag(WorkoutTags.CANCEL_SESSION).performClick()
        composeRule.onNodeWithTag(WorkoutTags.CANCEL_CONFIRM).performClick()
        waitForTag(WorkoutTabTags.DAY_LIST)
        assertWorkoutBadge(shown = false)
    }

    @Test
    fun finishShowsSummaryThenDayListAndSecondWorkoutStartsClean() {
        startFromPlan()
        logSet("80", "8")
        waitForText("80 kg × 8")
        finishAndLeaveSummary()

        composeRule.onNodeWithTag(BottomBarTags.WORKOUT).assertIsSelected()
        composeRule.onNodeWithTag(WorkoutTabTags.DAY_LIST).assertIsDisplayed()
        composeRule.onAllNodesWithText(context.getString(R.string.home_start_workout)).onFirst().performClick()

        waitForTag(WorkoutTags.LOAD_FIELD)
        composeRule.onNodeWithTag(WorkoutTags.SET_SUMMARY).assertDoesNotExist()
        logSet("82", "7")
        waitForText("82 kg × 7")
        finishAndLeaveSummary()
        composeRule.onNodeWithTag(WorkoutTabTags.DAY_LIST).assertIsDisplayed()
    }

    @Test
    fun loggingSetShowsRestBannerAndSkipHidesIt() {
        startFromPlan()
        logSet("80", "6")

        waitForTag(WorkoutTags.REST_BANNER)
        // The banner is compact while the keyboard is still closing.
        waitForTag(WorkoutTags.REST_LABEL)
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
        startFromPlan()
        logSet("80", "8")
        waitForText("80 kg × 8")
        finishAndLeaveSummary()

        openSection(BottomBarTags.HISTORY)
        waitForTag(HistoryTags.CARD)
        composeRule.onNodeWithText("FULL BODY 1").assertIsDisplayed()
        composeRule.onNodeWithText("1/$totalSets serie").assertIsDisplayed()

        composeRule.onNodeWithTag(HistoryTags.CARD).performClick()
        waitForText(context.getString(R.string.summary_title))
        composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(firstDay.exercises.size + 1)
        composeRule.onNodeWithText(context.getString(R.string.summary_back)).assertIsDisplayed()
        composeRule.onNodeWithTag(SummaryTags.HOME).performClick()

        waitForTag(HistoryTags.CARD)
        composeRule.onNodeWithTag(HistoryTags.CARD).assertIsDisplayed()
    }

    @Test
    fun editingSetsAfterAWorkoutKeepsTheHistoryTotal() {
        startFromPlan()
        logSet("80", "8")
        waitForText("80 kg × 8")
        finishAndLeaveSummary()

        openSection(BottomBarTags.PLAN)
        composeRule.onNodeWithText(dayTitle, useUnmergedTree = true).performClick()
        waitForTag(DayDetailTags.START)
        composeRule.onAllNodes(hasTestTag(DayDetailTags.EXERCISE_CARD)).onFirst().performClick()
        waitForTag(EditExerciseTags.SHEET)
        composeRule.onNodeWithTag(EditExerciseTags.SETS_PLUS).performScrollTo().performClick()
        composeRule.onNodeWithTag(EditExerciseTags.SAVE).performScrollTo().performClick()
        waitForText(context.resources.getString(R.string.workout_day_counts,
            context.resources.getQuantityString(R.plurals.exercises_count, firstDay.exercises.size, firstDay.exercises.size),
            context.getString(R.string.exercise_sets_only, totalSets + 1),
        ))

        openSection(BottomBarTags.HISTORY)
        waitForTag(HistoryTags.CARD)
        composeRule.onNodeWithText("1/$totalSets serie").assertIsDisplayed()
    }

    @Test
    fun dayDetailDoesNotStartASessionUntilAsked() {
        val back = context.getString(R.string.workout_back)

        waitForText(dayTitle)
        composeRule.onNodeWithText(dayTitle, useUnmergedTree = true).performClick()
        waitForTag(DayDetailTags.START)
        composeRule.onNodeWithContentDescription(back).performClick()
        waitForText(dayTitle)
        composeRule.onNodeWithTag(HomeTags.OPEN_SESSION).assertDoesNotExist()

        composeRule.onNodeWithText(dayTitle, useUnmergedTree = true).performClick()
        waitForTag(DayDetailTags.START)
        composeRule.onNodeWithTag(DayDetailTags.START).performClick()
        waitForTag(WorkoutTags.LOAD_FIELD)
        composeRule.onNodeWithTag(BottomBarTags.WORKOUT).assertIsSelected()

        // The plan section is back at its root.
        openSection(BottomBarTags.PLAN)
        composeRule.onNodeWithTag(HomeTags.OPEN_SESSION).assertIsDisplayed()
    }

    /** The bar item merges its icon, so the dot is only in the unmerged tree; the item tells its state. */
    private fun assertWorkoutBadge(shown: Boolean) {
        val inProgress = hasStateDescription(context.getString(R.string.nav_workout_in_progress))
        val badge = composeRule.onNodeWithTag(BottomBarTags.WORKOUT_BADGE, useUnmergedTree = true)
        val item = composeRule.onNodeWithTag(BottomBarTags.WORKOUT)
        if (shown) {
            badge.assertIsDisplayed()
            item.assert(inProgress)
        } else {
            badge.assertDoesNotExist()
            item.assert(inProgress.not())
        }
    }

    private fun startFromPlan() {
        waitForText(dayTitle)
        composeRule.onAllNodesWithText(context.getString(R.string.home_start_workout)).onFirst().performClick()
        // The plan lists the exercise names too, so wait for something only the workout has.
        waitForTag(WorkoutTags.LOAD_FIELD)
    }

    private fun logSet(load: String, reps: String) {
        composeRule.onAllNodes(hasTestTag(WorkoutTags.LOAD_FIELD)).onFirst().performScrollTo().performTextInput(load)
        composeRule.onAllNodes(hasTestTag(WorkoutTags.REPS_FIELD)).onFirst().performScrollTo().performTextInput(reps)
        composeRule.onAllNodes(hasTestTag(WorkoutTags.SUBMIT)).onFirst().performScrollTo().performClick()
    }

    private fun finishAndLeaveSummary() {
        // The finish button is the item after the exercise cards; lazy items are not composed until scrolled.
        composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(firstDay.exercises.size)
        composeRule.onNodeWithTag(WorkoutTags.FINISH).performClick()
        composeRule.onNodeWithTag(WorkoutTags.FINISH_CONFIRM).performClick()

        waitForText(context.getString(R.string.summary_title))
        // The summary header shows "Serie" above the total of the whole workout.
        composeRule.onNodeWithTag(SummaryTags.SETS_TOTAL).assert(hasText("1/$totalSets"))
        // Summary list: header, one card per exercise, then the button.
        composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(firstDay.exercises.size + 1)
        composeRule.onNodeWithTag(SummaryTags.HOME).performClick()
        waitForTag(WorkoutTabTags.DAY_LIST)
    }

    private fun openSection(tag: String) {
        composeRule.onNodeWithTag(tag).performClick()
        composeRule.waitForIdle()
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

@RunWith(AndroidJUnit4::class)
class MainActivityWithOpenSessionTest {

    private val containerRule = InMemoryContainerRule(
        ParsedPlan(REFERENCE_SHEET_NAME, referencePlanExpected, emptyList()),
        seedOpenSession = true,
    )
    private val notificationPermission = GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)
    private val composeRule = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val chain: RuleChain = RuleChain.outerRule(containerRule).around(notificationPermission).around(composeRule)

    @Test
    fun startsOnTheWorkoutSection() {
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag(WorkoutTags.MENU)).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag(BottomBarTags.WORKOUT).assertIsSelected()
        composeRule.onNodeWithText("PULL UP").assertIsDisplayed()
    }
}
