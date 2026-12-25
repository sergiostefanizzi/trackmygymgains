package com.trackmygymgains.ui.day

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.trackmygymgains.data.db.AppDatabase
import com.trackmygymgains.data.model.SetOutcome
import com.trackmygymgains.data.plan.ParsedPlan
import com.trackmygymgains.data.repo.PlanRepository
import com.trackmygymgains.data.repo.SessionRepository
import com.trackmygymgains.data.repo.WorkoutDay
import com.trackmygymgains.testing.REFERENCE_SHEET_NAME
import com.trackmygymgains.testing.referencePlanExpected
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class DayDetailViewModelTest {
    private lateinit var db: AppDatabase
    private lateinit var plans: PlanRepository
    private lateinit var sessions: SessionRepository
    private lateinit var day: WorkoutDay

    @Before
    fun setUp() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        plans = PlanRepository(db)
        sessions = SessionRepository(db)
        plans.importPlan(ParsedPlan(REFERENCE_SHEET_NAME, referencePlanExpected, emptyList()), "scheda.xlsx")
        day = plans.getActivePlan()!!.days.first()
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private fun viewModel(dayId: Long = day.id) = DayDetailViewModel(dayId, plans, sessions)

    private suspend fun DayDetailViewModel.ready(predicate: (DayDetailUiState.Ready) -> Boolean = { true }) =
        state.first { it is DayDetailUiState.Ready && predicate(it) } as DayDetailUiState.Ready

    private suspend fun logFirstExercise(sessionId: Long, loadKg: Double) {
        sessions.logSet(sessionId, day.exercises.first().id, 1, loadKg, 6, SetOutcome.BUFFER, 2)
    }

    @Test
    fun showsDayContentWithCustomNoteAndLastPerformance() = runTest {
        val sessionId = sessions.startSession(day.id)
        logFirstExercise(sessionId, 80.0)
        sessions.finishSession(sessionId)
        plans.setExerciseNote(day.exercises.first().name, "nota mia")

        val state = viewModel().ready()

        assertEquals(day.name, state.dayName)
        assertEquals(day.exercises.map { it.name }, state.exercises.map { it.exercise.name })
        assertEquals("nota mia", state.exercises.first().exercise.notes)
        assertEquals(80.0, state.exercises.first().lastPerformance!!.sets.single().loadKg, 0.0)
        assertNull(state.exercises[1].lastPerformance)
        assertTrue(state.canStart)
    }

    @Test
    fun lastPerformanceIgnoresTheOpenSessionAndRefreshesWhenItFinishes() = runTest {
        val vm = viewModel()
        val sessionId = sessions.startSession(day.id)
        logFirstExercise(sessionId, 82.5)

        assertNull(vm.ready { !it.canStart }.exercises.first().lastPerformance)

        sessions.finishSession(sessionId)
        val after = vm.ready { it.canStart && it.exercises.first().lastPerformance != null }
        assertEquals(82.5, after.exercises.first().lastPerformance!!.sets.single().loadKg, 0.0)
    }

    @Test
    fun openingCreatesNoSession() = runTest {
        viewModel().ready()

        assertNull(sessions.getOpenSession())
        assertTrue(sessions.observeFinishedSessions().first().isEmpty())
    }

    @Test
    fun unknownDayIsNotFound() = runTest {
        val state = viewModel(dayId = 9_999).state.first { it !is DayDetailUiState.Loading }

        assertEquals(DayDetailUiState.NotFound, state)
    }

    @Test
    fun startCreatesSessionAndEmitsItsId() = runTest {
        val vm = viewModel()

        vm.startWorkout()
        val sessionId = vm.sessionStarted.first()

        val open = sessions.getOpenSession()!!
        assertEquals(sessionId, open.id)
        assertEquals(day.id, open.dayId)
    }

    @Test
    fun cannotStartWhileASessionIsOpen() = runTest {
        val other = plans.getActivePlan()!!.days[1]
        val openId = sessions.startSession(other.id)
        val vm = viewModel()

        assertFalse(vm.ready().canStart)
        vm.startWorkout()

        assertEquals(openId, sessions.getOpenSession()!!.id)
    }
}
