package com.trackmygymgains.ui.day

import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.trackmygymgains.R
import com.trackmygymgains.data.model.SetOutcome
import com.trackmygymgains.data.plan.ParsedPlan
import com.trackmygymgains.testing.InMemoryContainerRule
import com.trackmygymgains.testing.REFERENCE_SHEET_NAME
import com.trackmygymgains.testing.referencePlanExpected
import com.trackmygymgains.ui.theme.TrackMyGymGainsTheme
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EditExerciseSheetTest {

    private val containerRule = InMemoryContainerRule(
        ParsedPlan(REFERENCE_SHEET_NAME, referencePlanExpected, emptyList()),
    )
    private val rule = createComposeRule()

    @get:Rule
    val chain: RuleChain = RuleChain.outerRule(containerRule).around(rule)

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private val container get() = checkNotNull(containerRule.container)

    private fun day() = runBlocking { checkNotNull(container.planRepository.getActivePlan()).days.first() }

    private fun showDay() {
        val dayId = day().id
        rule.setContent {
            TrackMyGymGainsTheme {
                DayDetailRoute(
                    onBack = {},
                    onOpenWorkout = {},
                    viewModel = remember {
                        DayDetailViewModel(dayId, container.planRepository, container.sessionRepository)
                    },
                    editor = remember {
                        EditExerciseViewModel(SavedStateHandle(), container.planRepository, container.sessionRepository)
                    },
                )
            }
        }
        waitFor(hasTestTag(DayDetailTags.EXERCISE_CARD))
    }

    private fun openFirstExercise() {
        rule.onAllNodesWithTag(DayDetailTags.EXERCISE_CARD).onFirst().performClick()
        waitFor(hasTestTag(EditExerciseTags.SHEET))
    }

    private fun waitFor(matcher: androidx.compose.ui.test.SemanticsMatcher) {
        rule.waitUntil(5_000) { rule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun waitForSheetClosed() {
        rule.waitUntil(5_000) {
            rule.onAllNodes(hasTestTag(EditExerciseTags.SHEET)).fetchSemanticsNodes().isEmpty()
        }
    }

    private fun edit() {
        rule.onNodeWithTag(EditExerciseTags.SETS_PLUS).performScrollTo().performClick()
        rule.onNodeWithTag(EditExerciseTags.REPS).performScrollTo().performTextReplacement("10-12")
        rule.onNodeWithTag(EditExerciseTags.NOTE).performScrollTo().performTextReplacement("presa larga")
    }

    @Test
    fun savingUpdatesTheDayDetail() {
        showDay()
        openFirstExercise()
        rule.onNodeWithTag(EditExerciseTags.SETS_VALUE).assertTextEquals("3")

        edit()
        rule.onNodeWithTag(EditExerciseTags.SAVE).performScrollTo().performClick()
        waitForSheetClosed()

        waitFor(hasText("10-12"))
        waitFor(hasText("presa larga"))
        rule.onNodeWithText("presa larga").assertIsDisplayed()
        rule.onNodeWithText("4-6").assertDoesNotExist()
    }

    @Test
    fun cancellingLeavesTheDayDetailUnchanged() {
        showDay()
        openFirstExercise()

        edit()
        rule.onNodeWithTag(EditExerciseTags.CANCEL).performScrollTo().performClick()
        waitForSheetClosed()

        rule.onNodeWithText("4-6").assertIsDisplayed()
        rule.onNodeWithText("10-12").assertDoesNotExist()
        rule.onNodeWithText("presa larga").assertDoesNotExist()
    }

    @Test
    fun loggedSetsBlockTheMinusButtonWithAMessage() {
        val day = day()
        runBlocking {
            val sessionId = container.sessionRepository.startSession(day.id)
            for (n in 1..3) {
                container.sessionRepository.logSet(
                    sessionId, day.exercises.first().id, n, 50.0, 6, SetOutcome.BUFFER, 2,
                )
            }
        }
        showDay()
        openFirstExercise()

        waitFor(hasTestTag(EditExerciseTags.FLOOR_MESSAGE))
        rule.onNodeWithTag(EditExerciseTags.FLOOR_MESSAGE)
            .performScrollTo()
            .assertTextEquals(context.getString(R.string.edit_sets_floor, 3))
        rule.onNodeWithTag(EditExerciseTags.SETS_MINUS).assertIsNotEnabled()
    }
}
