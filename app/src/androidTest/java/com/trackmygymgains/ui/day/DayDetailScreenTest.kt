package com.trackmygymgains.ui.day

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.trackmygymgains.R
import com.trackmygymgains.data.model.SetOutcome
import com.trackmygymgains.data.repo.LastPerformance
import com.trackmygymgains.data.repo.LoggedSet
import com.trackmygymgains.data.repo.PlannedExercise
import com.trackmygymgains.ui.theme.TrackMyGymGainsTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DayDetailScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private val pullUp = PlannedExercise(1, 0, "PULL UP", 3, "4-6", "1-2", 180, "NO ELASTICO")
    private val adductor = PlannedExercise(2, 1, "ADDUCTOR", 2, null, null, null, null)
    private val last = LastPerformance(0L, listOf(LoggedSet(1, 1, 1, 80.0, 6, SetOutcome.BUFFER, 2, 0)))

    private var backs = 0
    private var starts = 0

    private fun setContent(state: DayDetailUiState, onEditExercise: ((Long) -> Unit)? = null) {
        rule.setContent {
            TrackMyGymGainsTheme {
                DayDetailScreen(
                    state = state,
                    onBack = { backs++ },
                    onStart = { starts++ },
                    onEditExercise = onEditExercise,
                )
            }
        }
    }

    private fun ready(vararg exercises: DayExerciseUi, canStart: Boolean = true) =
        DayDetailUiState.Ready("FULL BODY 1", exercises.toList(), canStart)

    @Test
    fun showsDayNameExercisesTargetsLastPerformanceAndNote() {
        setContent(ready(DayExerciseUi(pullUp, last), DayExerciseUi(adductor)))

        rule.onNodeWithText("FULL BODY 1").assertIsDisplayed()
        rule.onNodeWithText("PULL UP").assertIsDisplayed()
        rule.onNodeWithText("ADDUCTOR").assertIsDisplayed()
        rule.onNodeWithText("4-6", substring = true).assertIsDisplayed()
        rule.onNodeWithTag(DayDetailTags.LAST_PERFORMANCE).assertIsDisplayed()
        rule.onNodeWithText("NO ELASTICO").assertIsDisplayed()
    }

    @Test
    fun showsSummaryLineAndLabelledTargets() {
        setContent(ready(DayExerciseUi(pullUp)))

        rule.onNodeWithText("1 esercizio · 3 serie").assertIsDisplayed()
        for (text in listOf("Serie", "3", "Ripetizioni", "4-6", "RIR", "1-2", "Recupero", "3:00")) {
            rule.onNodeWithText(text).assertIsDisplayed()
        }
    }

    @Test
    fun exercisesAreReadOnlyWithoutAnEditCallback() {
        setContent(ready(DayExerciseUi(pullUp)))

        rule.onNodeWithTag(DayDetailTags.EDIT_ICON, useUnmergedTree = true).assertDoesNotExist()
        rule.onNodeWithTag(DayDetailTags.EXERCISE_CARD).assertHasNoClickAction()
    }

    @Test
    fun tappingAnExerciseEditsItWhenTheCallbackIsGiven() {
        val edited = mutableListOf<Long>()
        setContent(ready(DayExerciseUi(adductor)), onEditExercise = { edited += it })

        rule.onNodeWithTag(DayDetailTags.EDIT_ICON, useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithTag(DayDetailTags.EXERCISE_CARD)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assert(
                SemanticsMatcher("click label is Modifica esercizio") {
                    it.config[SemanticsActions.OnClick].label == context.getString(R.string.day_edit_exercise)
                },
            )
            .performClick()

        assertEquals(listOf(adductor.id), edited)
    }

    @Test
    fun lastPerformanceAndNoteAreAbsentWhenNull() {
        setContent(ready(DayExerciseUi(adductor)))

        rule.onNodeWithTag(DayDetailTags.EXERCISE_CARD).assertIsDisplayed()
        rule.onNodeWithTag(DayDetailTags.LAST_PERFORMANCE).assertDoesNotExist()
        rule.onNodeWithTag(DayDetailTags.NOTE).assertDoesNotExist()
    }

    @Test
    fun startButtonCallsOnStart() {
        setContent(ready(DayExerciseUi(pullUp)))

        rule.onNodeWithTag(DayDetailTags.START_DISABLED_HINT).assertDoesNotExist()
        rule.onNodeWithTag(DayDetailTags.START).assertIsEnabled().performClick()

        assertEquals(1, starts)
    }

    @Test
    fun startIsDisabledWithHintWhileSessionIsOpen() {
        setContent(ready(DayExerciseUi(pullUp), canStart = false))

        rule.onNodeWithTag(DayDetailTags.START).assertIsNotEnabled()
        rule.onNodeWithText(context.getString(R.string.home_start_disabled_hint)).assertIsDisplayed()
    }

    @Test
    fun backArrowCallsOnBack() {
        setContent(ready(DayExerciseUi(pullUp)))

        rule.onNodeWithContentDescription(context.getString(R.string.workout_back)).performClick()

        assertEquals(1, backs)
    }
}
