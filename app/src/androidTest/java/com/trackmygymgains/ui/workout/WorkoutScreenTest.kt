package com.trackmygymgains.ui.workout

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertRangeInfoEquals
import androidx.compose.ui.test.hasImeAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.trackmygymgains.R
import com.trackmygymgains.data.model.SetOutcome
import com.trackmygymgains.data.repo.LoggedSet
import com.trackmygymgains.data.repo.PlannedExercise
import com.trackmygymgains.timer.RestTimerState
import com.trackmygymgains.ui.theme.TrackMyGymGainsTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkoutScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private val exercise = PlannedExercise(1, 0, "PULL UP", 3, "4-6", "1-2", 180, "NO ELASTICO")

    private fun logged(n: Int, load: Double, reps: Int, outcome: SetOutcome, rir: Int?) =
        LoggedSet(n.toLong(), 1, n, load, reps, outcome, rir, 0)

    private fun ui(
        exercise: PlannedExercise = this.exercise,
        logged: List<LoggedSet> = emptyList(),
        editing: Int? = null,
        form: SetFormValues = SetFormValues("", "", SetOutcome.BUFFER, 1),
    ) = WorkoutUiState.Ready(
        "FULL BODY 1",
        listOf(
            ExerciseUi(
                exercise = exercise,
                loggedSets = logged,
                currentSet = (1..exercise.sets).firstOrNull { n -> logged.none { it.setNumber == n } },
                currentForm = form,
                editingSet = editing,
            ),
        ),
    )

    private class Submitted {
        val calls = mutableListOf<List<Any?>>()
        val edits = mutableListOf<Pair<Long, Int>>()
        var finishes = 0
    }

    private fun show(state: WorkoutUiState, submitted: Submitted = Submitted()) {
        rule.setContent {
            TrackMyGymGainsTheme {
                WorkoutScreen(
                    state = state,
                    onSubmitSet = { id, n, l, r, o, rir -> submitted.calls += listOf(id, n, l, r, o, rir) },
                    onEditSet = { id, n -> submitted.edits += id to n },
                    onFinish = { submitted.finishes++ },
                )
            }
        }
    }

    @Test
    fun finishDialogShowsMissingSetsAndConfirmCallsBack() {
        val submitted = Submitted()
        show(ui(logged = listOf(logged(1, 80.0, 8, SetOutcome.BUFFER, 2))), submitted)

        rule.onNodeWithTag(WorkoutTags.FINISH).performScrollTo().performClick()
        rule.onNodeWithTag(WorkoutTags.FINISH_DIALOG_TEXT)
            .assertTextEquals("Hai completato 1 serie su 3. Vuoi terminare l'allenamento?")
        assertEquals(0, submitted.finishes)

        rule.onNodeWithTag(WorkoutTags.FINISH_CONFIRM).performClick()

        assertEquals(1, submitted.finishes)
        rule.onNodeWithTag(WorkoutTags.FINISH_DIALOG_TEXT).assertDoesNotExist()
    }

    @Test
    fun finishDialogDismissDoesNotFinish() {
        val submitted = Submitted()
        show(ui(), submitted)

        rule.onNodeWithTag(WorkoutTags.FINISH).performClick()
        rule.onNodeWithTag(WorkoutTags.FINISH_DIALOG_TEXT).assertIsDisplayed()
        rule.onNodeWithTag(WorkoutTags.FINISH_DISMISS).performClick()

        assertEquals(0, submitted.finishes)
        rule.onNodeWithTag(WorkoutTags.FINISH_DIALOG_TEXT).assertDoesNotExist()
    }

    @Test
    fun finishDialogWhenAllSetsDoneShowsSimpleConfirmation() {
        val all = (1..3).map { logged(it, 80.0, 8, SetOutcome.BUFFER, 2) }
        show(ui(logged = all))

        rule.onNodeWithTag(WorkoutTags.FINISH).performClick()
        rule.onNodeWithTag(WorkoutTags.FINISH_DIALOG_TEXT)
            .assertTextEquals("Hai completato tutte le serie. Vuoi terminare l'allenamento?")
    }

    private fun assertHeader(text: String, fraction: Float) {
        rule.onNodeWithTag(WorkoutTags.HEADER_PROGRESS).assertTextEquals(text).assertIsDisplayed()
        rule.waitForIdle()
        rule.onNodeWithTag(WorkoutTags.HEADER_PROGRESS_BAR)
            .assertRangeInfoEquals(ProgressBarRangeInfo(fraction, 0f..1f))
    }

    @Test
    fun headerShowsOverallProgressAcrossExercisesAndStaysWhileScrolling() {
        val first = ui(logged = (1..3).map { logged(it, 80.0, 8, SetOutcome.BUFFER, 2) }).exercises.first()
        val second = ui(exercise = exercise.copy(id = 2, name = "DIP")).exercises.first()
        show(WorkoutUiState.Ready("FULL BODY 1", listOf(first, second)))

        assertHeader("3/6 serie", 0.5f)
        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(2)
        assertHeader("3/6 serie", 0.5f)
    }

    @Test
    fun completedExerciseShowsCheck() {
        show(ui(logged = (1..3).map { logged(it, 80.0, 8, SetOutcome.BUFFER, 2) }))

        rule.onNodeWithContentDescription("Esercizio completato").assertIsDisplayed()
    }

    @Test
    fun exerciseWithSetsToDoHasNoCheck() {
        show(ui(logged = listOf(logged(1, 80.0, 8, SetOutcome.BUFFER, 2))))

        rule.onNodeWithTag(WorkoutTags.EXERCISE_DONE).assertDoesNotExist()
    }

    @Test
    fun finishButtonTellsWhetherSetsAreMissing() {
        var state by mutableStateOf(ui())
        rule.setContent { TrackMyGymGainsTheme { WorkoutScreen(state = state) } }
        val button = rule.onNodeWithTag(WorkoutTags.FINISH)

        button.performScrollTo()
            .assert(hasStateDescription(context.getString(R.string.workout_sets_missing)))
        rule.runOnIdle { state = ui(logged = (1..3).map { logged(it, 80.0, 8, SetOutcome.BUFFER, 2) }) }

        button.performScrollTo()
            .assert(hasStateDescription(context.getString(R.string.workout_sets_complete)))
    }

    @Test
    fun keyboardActionsGoFromLoadToRepsThenDoneWithoutSubmitting() {
        val submitted = Submitted()
        show(ui(), submitted)

        rule.onNodeWithTag(WorkoutTags.LOAD_FIELD).assert(hasImeAction(ImeAction.Next)).performTextInput("80")
        rule.onNodeWithTag(WorkoutTags.LOAD_FIELD).performImeAction()
        rule.onNodeWithTag(WorkoutTags.REPS_FIELD).assertIsFocused().assert(hasImeAction(ImeAction.Done))
        rule.onNodeWithTag(WorkoutTags.REPS_FIELD).performTextInput("8")
        rule.onNodeWithTag(WorkoutTags.REPS_FIELD).performImeAction()

        rule.onNodeWithTag(WorkoutTags.REPS_FIELD).assertIsNotFocused()
        assertEquals(emptyList<List<Any?>>(), submitted.calls)
    }

    @Test
    fun showsExerciseTargetsNotesAndProgress() {
        show(ui(logged = listOf(logged(1, 80.0, 8, SetOutcome.BUFFER, 2))))

        rule.onNodeWithText("PULL UP").assertIsDisplayed()
        rule.onNodeWithText("3 × 4-6 · RIR 1-2 · Rec. 3:00").assertIsDisplayed()
        rule.onNodeWithText("NO ELASTICO").assertIsDisplayed()
        rule.onNodeWithTag(WorkoutTags.EXERCISE_PROGRESS).assertTextEquals("1/3 serie")
        rule.onNodeWithText("Serie 3").assertIsDisplayed()
    }

    @Test
    fun targetsLineOmitsNullPartsAndShowsJumpSet() {
        show(ui(exercise = exercise.copy(targetReps = null, targetRir = null, restSeconds = null, notes = null)))

        rule.onNodeWithText("3 serie · Jump set").assertIsDisplayed()
    }

    @Test
    fun completedSetsShowCompactSummary() {
        show(
            ui(
                logged = listOf(
                    logged(1, 80.0, 8, SetOutcome.BUFFER, 2),
                    logged(2, 82.5, 6, SetOutcome.FAILURE, null),
                ),
            ),
        )

        rule.onAllNodesWithTag(WorkoutTags.SET_SUMMARY)[0].assertIsDisplayed()
            .assertTextContains("80 kg × 8").assertTextContains("Buffer RIR 2")
        rule.onAllNodesWithTag(WorkoutTags.SET_SUMMARY)[1].assertIsDisplayed()
            .assertTextContains("82,5 kg × 6").assertTextContains("Cedimento")
        rule.onNodeWithContentDescription("Serie 1 completata").assertIsDisplayed()
        rule.onNodeWithContentDescription("Serie 2 completata").assertIsDisplayed()
    }

    @Test
    fun completedBufferSetWithoutRirShowsNd() {
        show(ui(logged = listOf(logged(1, 80.0, 8, SetOutcome.BUFFER, null))))

        rule.onNodeWithTag(WorkoutTags.SET_SUMMARY)
            .assertTextContains("80 kg × 8").assertTextContains("Buffer RIR n/d")
    }

    @Test
    fun tappingCompletedSetRequestsEdit() {
        val submitted = Submitted()
        show(ui(logged = listOf(logged(1, 80.0, 8, SetOutcome.BUFFER, 2))), submitted)

        rule.onNodeWithText("80 kg × 8").performClick()

        assertEquals(listOf(1L to 1), submitted.edits)
    }

    @Test
    fun editingSetShowsFormWithSaveButton() {
        show(
            ui(
                logged = listOf(logged(1, 80.0, 8, SetOutcome.BUFFER, 2)),
                editing = 1,
            ),
        )

        rule.onNodeWithText(context.getString(R.string.workout_save_set)).assertIsDisplayed()
        rule.onNodeWithText("80").assertIsDisplayed()
    }

    @Test
    fun invalidInputShowsErrorAndDisablesSubmit() {
        show(ui())

        rule.onNodeWithTag(WorkoutTags.SUBMIT).assertIsNotEnabled()

        rule.onNodeWithTag(WorkoutTags.LOAD_FIELD).performTextInput("80,123")
        rule.onNodeWithTag(WorkoutTags.REPS_FIELD).performTextInput("8")
        rule.onNodeWithText(context.getString(R.string.workout_error_decimals)).assertIsDisplayed()
        rule.onNodeWithTag(WorkoutTags.SUBMIT).assertIsNotEnabled()

        rule.onNodeWithTag(WorkoutTags.LOAD_FIELD).performTextClearance()
        rule.onNodeWithTag(WorkoutTags.LOAD_FIELD).performTextInput("abc")
        rule.onNodeWithText(context.getString(R.string.workout_error_not_a_number)).assertIsDisplayed()
        rule.onNodeWithTag(WorkoutTags.SUBMIT).assertIsNotEnabled()
    }

    @Test
    fun validInputSubmitsParsedValues() {
        val submitted = Submitted()
        show(ui(), submitted)

        rule.onNodeWithTag(WorkoutTags.LOAD_FIELD).performTextInput("82,5")
        rule.onNodeWithTag(WorkoutTags.REPS_FIELD).performTextInput("6")
        rule.onNodeWithTag(WorkoutTags.RIR_PLUS).performClick()
        rule.onNodeWithTag(WorkoutTags.SUBMIT).assertIsEnabled().performClick()

        assertEquals(listOf(listOf(1L, 1, 82.5, 6, SetOutcome.BUFFER, 2)), submitted.calls)
    }

    @Test
    fun failureSubmitsWithoutRir() {
        val submitted = Submitted()
        show(ui(), submitted)

        rule.onNodeWithTag(WorkoutTags.LOAD_FIELD).performTextInput("0")
        rule.onNodeWithTag(WorkoutTags.REPS_FIELD).performTextInput("10")
        rule.onNodeWithTag(WorkoutTags.OUTCOME_FAILURE).performClick()
        rule.onNodeWithTag(WorkoutTags.SUBMIT).performClick()

        assertEquals(listOf(listOf(1L, 1, 0.0, 10, SetOutcome.FAILURE, null)), submitted.calls)
    }

    @Test
    fun outcomeToggleHidesAndShowsRirStepper() {
        show(ui())

        rule.onNodeWithTag(WorkoutTags.RIR_VALUE).assertIsDisplayed()
        rule.onNodeWithText("1").assertIsDisplayed()

        rule.onNodeWithTag(WorkoutTags.OUTCOME_FAILURE).performClick()
        rule.onNodeWithTag(WorkoutTags.RIR_VALUE).assertDoesNotExist()
        rule.onNodeWithTag(WorkoutTags.RIR_PLUS).assertDoesNotExist()

        rule.onNodeWithTag(WorkoutTags.OUTCOME_BUFFER).performClick()
        rule.onNodeWithTag(WorkoutTags.RIR_VALUE).assertIsDisplayed()
    }

    @Test
    fun rirStepperStaysWithinZeroAndTen() {
        show(ui(form = SetFormValues("", "", SetOutcome.BUFFER, 0)))

        rule.onNodeWithTag(WorkoutTags.RIR_MINUS).assertIsNotEnabled()
        rule.onNodeWithTag(WorkoutTags.RIR_PLUS).assertIsEnabled()
    }

    private class RestCalls {
        val adjusts = mutableListOf<Int>()
        var skips = 0
        var stops = 0
        val manualStarts = mutableListOf<String>()
    }

    private fun showRest(
        state: WorkoutUiState,
        rest: RestTimerState,
        calls: RestCalls = RestCalls(),
        keyboardOpen: Boolean = false,
    ) {
        rule.setContent {
            TrackMyGymGainsTheme {
                WorkoutScreen(
                    state = state,
                    restState = rest,
                    onStartRest = { calls.manualStarts += it },
                    onRestAdjust = { calls.adjusts += it },
                    onRestSkip = { calls.skips++ },
                    onRestFinishedShown = { calls.stops++ },
                    keyboardOpen = keyboardOpen,
                )
            }
        }
    }

    @Test
    fun runningBannerShowsLabelTimeAndButtons() {
        val calls = RestCalls()
        showRest(ui(), RestTimerState.Running(0L, 180, 150_000L, "PULL UP"), calls)

        rule.onNodeWithTag(WorkoutTags.REST_BANNER).assertIsDisplayed()
        rule.onNodeWithTag(WorkoutTags.REST_LABEL).assertTextEquals("PULL UP")
        rule.onNodeWithTag(WorkoutTags.REST_TIME).assertTextEquals("2:30")
        rule.onNodeWithTag(WorkoutTags.REST_MINUS).performClick()
        rule.onNodeWithTag(WorkoutTags.REST_PLUS).performClick()
        rule.onNodeWithTag(WorkoutTags.REST_SKIP).performClick()
        assertEquals(listOf(-15, 15), calls.adjusts)
        assertEquals(1, calls.skips)
    }

    @Test
    fun finishedBannerShowsFermaAndStaysUntilTapped() {
        val calls = RestCalls()
        showRest(ui(), RestTimerState.Finished(180, "PULL UP"), calls)

        rule.onNodeWithText(context.getString(R.string.workout_rest_finished)).assertIsDisplayed()
        rule.onNodeWithTag(WorkoutTags.REST_STOP).assertIsDisplayed()
        rule.mainClock.advanceTimeBy(10_000)
        rule.onNodeWithTag(WorkoutTags.REST_STOP).assertIsDisplayed()
        assertEquals(0, calls.stops)
        rule.onNodeWithTag(WorkoutTags.REST_STOP).performClick()
        assertEquals(1, calls.stops)
    }

    @Test
    fun runningBannerIsOneLineWithKeyboardOpen() {
        val calls = RestCalls()
        showRest(ui(), RestTimerState.Running(0L, 180, 150_000L, "PULL UP"), calls, keyboardOpen = true)

        rule.onNodeWithTag(WorkoutTags.REST_TIME).assertTextEquals("2:30")
        rule.onNodeWithTag(WorkoutTags.REST_LABEL).assertDoesNotExist()
        rule.onNodeWithTag(WorkoutTags.REST_MINUS).assertDoesNotExist()
        rule.onNodeWithTag(WorkoutTags.REST_PLUS).assertDoesNotExist()
        rule.onNodeWithTag(WorkoutTags.REST_SKIP).performClick()
        assertEquals(1, calls.skips)
    }

    @Test
    fun finishedBannerKeepsFermaWithKeyboardOpen() {
        val calls = RestCalls()
        showRest(ui(), RestTimerState.Finished(180, "PULL UP"), calls, keyboardOpen = true)

        rule.onNodeWithTag(WorkoutTags.REST_FINISHED).assertIsDisplayed()
        rule.onNodeWithTag(WorkoutTags.REST_STOP).performClick()
        assertEquals(1, calls.stops)
    }

    @Test
    fun noBannerWhenIdle() {
        showRest(ui(), RestTimerState.Idle)

        rule.onNodeWithTag(WorkoutTags.REST_BANNER).assertDoesNotExist()
    }

    @Test
    fun jumpSetCardShowsManualStartButtonWhileNotRunning() {
        val calls = RestCalls()
        val jump = PlannedExercise(2, 1, "ADDUCTOR MACHINE", 2, "8-10", "1-2", null, null)
        showRest(ui(exercise = jump), RestTimerState.Idle, calls)

        rule.onNodeWithText("Avvia recupero 1:00").assertIsDisplayed()
        rule.onNodeWithTag(WorkoutTags.REST_START_MANUAL).performClick()
        assertEquals(listOf("ADDUCTOR MACHINE"), calls.manualStarts)
    }

    @Test
    fun manualStartButtonHiddenForExerciseWithRestAndWhileRunning() {
        showRest(ui(), RestTimerState.Idle)
        rule.onNodeWithTag(WorkoutTags.REST_START_MANUAL).assertDoesNotExist()
    }

    @Test
    fun manualStartButtonHiddenWhileTimerRunning() {
        val jump = PlannedExercise(2, 1, "ADDUCTOR MACHINE", 2, "8-10", "1-2", null, null)
        showRest(ui(exercise = jump), RestTimerState.Running(0L, 60, 60_000L, "x"))
        rule.onNodeWithTag(WorkoutTags.REST_START_MANUAL).assertDoesNotExist()
    }

    private fun uiWithLast(
        reps: List<Int>,
        form: SetFormValues = SetFormValues("", "", SetOutcome.BUFFER, 1, "30", "8"),
    ): WorkoutUiState.Ready {
        val ex = exercise.copy(targetReps = "6-8")
        val sets = reps.mapIndexed { i, r -> logged(i + 1, 30.0, r, SetOutcome.BUFFER, 1) }
        val startedAt = java.time.ZonedDateTime.now().withMonth(1).withDayOfMonth(26).withHour(12)
            .toInstant().toEpochMilli()
        val base = ui(exercise = ex, form = form).exercises.first()
        return WorkoutUiState.Ready(
            "FULL BODY 1",
            listOf(
                base.copy(
                    lastPerformance = com.trackmygymgains.data.repo.LastPerformance(startedAt, sets),
                    suggestIncrease = SetInput.shouldSuggestIncrease(ex, sets),
                ),
            ),
        )
    }

    @Test
    fun lastPerformanceLineAndIncreaseHintShownWhenAllAtMax() {
        show(uiWithLast(listOf(8, 8, 8)))

        rule.onNodeWithTag(WorkoutTags.LAST_PERFORMANCE)
            .assertTextEquals("Ultima volta · 26 gen: 30 kg × 8 / 8 / 8 · RIR 1")
        rule.onNodeWithTag(WorkoutTags.INCREASE_HINT).assertIsDisplayed()
        rule.onNodeWithText("Hai raggiunto il massimo delle ripetizioni: prova ad aumentare il carico")
            .assertIsDisplayed()
        rule.onNodeWithTag(WorkoutTags.LOAD_FIELD).assertTextContains("30")
    }

    @Test
    fun lastPerformanceShownWithoutHintWhenBelowMax() {
        show(uiWithLast(listOf(8, 7, 8), SetFormValues("", "", SetOutcome.BUFFER, 1, "30", "8")))

        rule.onNodeWithTag(WorkoutTags.LAST_PERFORMANCE).assertIsDisplayed()
        rule.onNodeWithTag(WorkoutTags.INCREASE_HINT).assertDoesNotExist()
        rule.onNodeWithTag(WorkoutTags.LOAD_FIELD).assertTextContains("30")
    }

    @Test
    fun emptyFieldsSubmitSuggestedValues() {
        val submitted = Submitted()
        show(ui(form = SetFormValues("", "", SetOutcome.BUFFER, 1, "70", "9")), submitted)

        rule.onNodeWithTag(WorkoutTags.LOAD_FIELD).assertTextContains("70")
        rule.onNodeWithTag(WorkoutTags.REPS_FIELD).assertTextContains("9")
        rule.onNodeWithTag(WorkoutTags.SUBMIT).assertIsEnabled().performClick()

        assertEquals(listOf(listOf(1L, 1, 70.0, 9, SetOutcome.BUFFER, 1)), submitted.calls)
    }

    @Test
    fun typedValuesOverrideSuggestion() {
        val submitted = Submitted()
        show(ui(form = SetFormValues("", "", SetOutcome.BUFFER, 1, "70", "9")), submitted)

        rule.onNodeWithTag(WorkoutTags.LOAD_FIELD).performTextInput("72,5")
        rule.onNodeWithTag(WorkoutTags.SUBMIT).performClick()

        assertEquals(listOf(listOf(1L, 1, 72.5, 9, SetOutcome.BUFFER, 1)), submitted.calls)
    }

    @Test
    fun editingWithoutTypingKeepsLoggedValues() {
        val submitted = Submitted()
        show(ui(logged = listOf(logged(1, 80.0, 8, SetOutcome.BUFFER, 2)), editing = 1), submitted)

        rule.onNodeWithTag(WorkoutTags.SUBMIT).performClick()

        assertEquals(listOf(listOf(1L, 1, 80.0, 8, SetOutcome.BUFFER, 2)), submitted.calls)
    }

    @Test
    fun incrementChipsChangeSuggestionAndToggle() {
        val submitted = Submitted()
        show(uiWithLast(listOf(8, 8, 8)), submitted)

        rule.onNodeWithTag(WorkoutTags.INCREASE_HINT).assertIsDisplayed()
        rule.onNodeWithTag(WorkoutTags.INCREMENT_1).assertIsDisplayed()
        rule.onNodeWithTag(WorkoutTags.INCREMENT_2_5).assertIsDisplayed()
        rule.onNodeWithTag(WorkoutTags.INCREMENT_5).assertIsDisplayed()
        rule.onNodeWithText("+2,5 kg").assertIsDisplayed()

        // typed text is cleared when a chip is selected
        rule.onNodeWithTag(WorkoutTags.LOAD_FIELD).performTextInput("99")
        rule.onNodeWithTag(WorkoutTags.INCREMENT_5).performScrollTo().performClick()
        rule.onNodeWithTag(WorkoutTags.LOAD_FIELD).assertTextContains("35")
        rule.onNodeWithTag(WorkoutTags.SUBMIT).performScrollTo().performClick()
        assertEquals(listOf(listOf(1L, 1, 35.0, 8, SetOutcome.BUFFER, 1)), submitted.calls)

        // tapping again deselects: back to the history load
        rule.onNodeWithTag(WorkoutTags.INCREMENT_5).performScrollTo().performClick()
        rule.onNodeWithTag(WorkoutTags.LOAD_FIELD).assertTextContains("30")
        rule.onNodeWithTag(WorkoutTags.SUBMIT).performScrollTo().performClick()
        assertEquals(listOf(1L, 1, 30.0, 8, SetOutcome.BUFFER, 1), submitted.calls.last())

        // switching chips
        rule.onNodeWithTag(WorkoutTags.INCREMENT_1).performScrollTo().performClick()
        rule.onNodeWithTag(WorkoutTags.LOAD_FIELD).assertTextContains("31")
        rule.onNodeWithTag(WorkoutTags.INCREMENT_2_5).performScrollTo().performClick()
        rule.onNodeWithTag(WorkoutTags.LOAD_FIELD).assertTextContains("32,5")
    }

    @Test
    fun incrementChipsHiddenOnceASetIsLogged() {
        val base = uiWithLast(listOf(8, 8, 8))
        val ex = base.exercises.first()
        val state = WorkoutUiState.Ready(
            base.dayName,
            listOf(
                ex.copy(
                    loggedSets = listOf(logged(1, 30.0, 8, SetOutcome.BUFFER, 1)),
                    currentSet = 2,
                    currentForm = SetFormValues("", "", SetOutcome.BUFFER, 1, "30", "8"),
                ),
            ),
        )
        show(state)

        rule.onNodeWithTag(WorkoutTags.INCREMENT_1).assertDoesNotExist()
        rule.onNodeWithTag(WorkoutTags.INCREMENT_2_5).assertDoesNotExist()
        rule.onNodeWithTag(WorkoutTags.INCREMENT_5).assertDoesNotExist()
    }

    @Test
    fun noIncrementChipsWithoutSuggestion() {
        show(uiWithLast(listOf(8, 7, 8)))

        rule.onNodeWithTag(WorkoutTags.INCREMENT_5).assertDoesNotExist()
    }

    private val savedNotes = mutableListOf<Pair<String, String>>()

    private var noteState by mutableStateOf<WorkoutUiState>(WorkoutUiState.Loading)

    private fun showNotes(state: WorkoutUiState = ui()) {
        noteState = state
        rule.setContent {
            TrackMyGymGainsTheme {
                WorkoutScreen(
                    state = noteState,
                    onSaveNote = { name, note -> savedNotes += name to note },
                )
            }
        }
    }

    private fun replaceNote(text: String) {
        rule.onNodeWithTag(WorkoutTags.NOTE_FIELD).performTextClearance()
        rule.onNodeWithTag(WorkoutTags.NOTE_FIELD).performTextInput(text)
    }

    @Test
    fun tappingNoteOpensPrefilledDialogAndSaveCallsBack() {
        showNotes()

        rule.onNodeWithContentDescription("Modifica nota").assertIsDisplayed()
        rule.onNodeWithTag(WorkoutTags.NOTE).performClick()
        rule.onNodeWithTag(WorkoutTags.NOTE_FIELD).assertTextContains("NO ELASTICO")
        rule.onNodeWithText("La nota vale per tutti i giorni con questo esercizio", useUnmergedTree = true)
            .assertIsDisplayed()
        replaceNote("CON ELASTICO")
        rule.onNodeWithTag(WorkoutTags.NOTE_SAVE).performClick()

        assertEquals(listOf("PULL UP" to "CON ELASTICO"), savedNotes)
        rule.onNodeWithTag(WorkoutTags.NOTE_FIELD).assertDoesNotExist()
    }

    @Test
    fun cancellingNoteDialogDoesNotCallBackAndDiscardsText() {
        showNotes()

        rule.onNodeWithTag(WorkoutTags.NOTE).performClick()
        replaceNote("ALTRO")
        rule.onNodeWithTag(WorkoutTags.NOTE_CANCEL).performClick()

        rule.onNodeWithTag(WorkoutTags.NOTE_FIELD).assertDoesNotExist()
        rule.onNodeWithTag(WorkoutTags.NOTE).performClick()
        rule.onNodeWithTag(WorkoutTags.NOTE_FIELD).assertTextContains("NO ELASTICO")
        assertEquals(emptyList<Pair<String, String>>(), savedNotes)
    }

    @Test
    fun savingUnchangedNoteDoesNotCallBack() {
        showNotes()

        rule.onNodeWithTag(WorkoutTags.NOTE).performClick()
        replaceNote("  NO ELASTICO ")
        rule.onNodeWithTag(WorkoutTags.NOTE_SAVE).performClick()

        rule.onNodeWithTag(WorkoutTags.NOTE_FIELD).assertDoesNotExist()
        assertEquals(emptyList<Pair<String, String>>(), savedNotes)
    }

    @Test
    fun exerciseWithoutNoteOffersToAddOne() {
        showNotes(ui(exercise = exercise.copy(notes = null)))

        rule.onNodeWithTag(WorkoutTags.NOTE).assertDoesNotExist()
        rule.onNodeWithText("Aggiungi nota").performClick()
        rule.onNodeWithTag(WorkoutTags.NOTE_FIELD).performTextInput("Gomiti stretti")
        rule.onNodeWithTag(WorkoutTags.NOTE_SAVE).performClick()

        assertEquals(listOf("PULL UP" to "Gomiti stretti"), savedNotes)
    }

    @Test
    fun clearingNoteCallsBackWithBlank() {
        showNotes()

        rule.onNodeWithTag(WorkoutTags.NOTE).performClick()
        rule.onNodeWithTag(WorkoutTags.NOTE_FIELD).performTextClearance()
        rule.onNodeWithTag(WorkoutTags.NOTE_SAVE).performClick()

        assertEquals(listOf("PULL UP" to ""), savedNotes)
    }

    @Test
    fun typedSetValuesSurviveNoteChange() {
        showNotes(ui(exercise = exercise.copy(notes = null)))
        rule.onNodeWithTag(WorkoutTags.LOAD_FIELD).performTextInput("72,5")
        rule.onNodeWithTag(WorkoutTags.REPS_FIELD).performTextInput("6")

        for (note in listOf("Prima", "Seconda", null)) {
            rule.runOnIdle { noteState = ui(exercise = exercise.copy(notes = note)) }

            rule.onNodeWithTag(WorkoutTags.LOAD_FIELD).assertTextContains("72,5")
            rule.onNodeWithTag(WorkoutTags.REPS_FIELD).assertTextContains("6")
        }
    }

    @Test
    fun noteDialogAndTextSurviveStateRestoration() {
        val restoration = StateRestorationTester(rule)
        restoration.setContent {
            TrackMyGymGainsTheme { WorkoutScreen(state = ui()) }
        }
        rule.onNodeWithTag(WorkoutTags.NOTE).performClick()
        replaceNote("BOZZA")

        restoration.emulateSavedInstanceStateRestore()

        rule.onNodeWithTag(WorkoutTags.NOTE_FIELD).assertTextContains("BOZZA")
    }

    @Test
    fun noLastPerformanceLineWithoutHistory() {
        show(ui())

        rule.onNodeWithTag(WorkoutTags.LAST_PERFORMANCE).assertDoesNotExist()
        rule.onNodeWithTag(WorkoutTags.INCREASE_HINT).assertDoesNotExist()
    }

    @Test
    fun cancelFromOverflowMenuAsksForConfirmation() {
        var discards = 0
        rule.setContent {
            TrackMyGymGainsTheme { WorkoutScreen(state = ui(), onDiscard = { discards++ }) }
        }

        rule.onNodeWithTag(WorkoutTags.MENU).performClick()
        rule.onNodeWithTag(WorkoutTags.CANCEL_SESSION).performClick()
        rule.onNodeWithText(context.getString(R.string.workout_cancel_dialog_title)).assertIsDisplayed()
        rule.onNodeWithTag(WorkoutTags.CANCEL_DISMISS).performClick()
        assertEquals(0, discards)

        rule.onNodeWithTag(WorkoutTags.MENU).performClick()
        rule.onNodeWithTag(WorkoutTags.CANCEL_SESSION).performClick()
        rule.onNodeWithTag(WorkoutTags.CANCEL_CONFIRM).performClick()
        assertEquals(1, discards)
    }
}
