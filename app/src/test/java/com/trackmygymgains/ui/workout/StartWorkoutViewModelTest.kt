package com.trackmygymgains.ui.workout

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.trackmygymgains.data.db.AppDatabase
import com.trackmygymgains.data.plan.ParsedPlan
import com.trackmygymgains.data.repo.PlanRepository
import com.trackmygymgains.data.repo.SessionRepository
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
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class StartWorkoutViewModelTest {
    private lateinit var db: AppDatabase
    private lateinit var plans: PlanRepository

    @Before
    fun setUp() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        plans = PlanRepository(db)
        plans.importPlan(ParsedPlan(REFERENCE_SHEET_NAME, referencePlanExpected, emptyList()), "scheda.xlsx")
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private fun sessionsAt(instant: String) =
        SessionRepository(db, Clock.fixed(Instant.parse(instant), ZoneOffset.UTC))

    private suspend fun content(
        vm: StartWorkoutViewModel,
        predicate: (StartWorkoutUiState.Content) -> Boolean = { true },
    ) = vm.state.first { it is StartWorkoutUiState.Content && predicate(it) } as StartWorkoutUiState.Content

    private suspend fun finishWorkout(dayId: Long, instant: String) {
        val sessions = sessionsAt(instant)
        sessions.finishSession(sessions.startSession(dayId))
    }

    @Test
    fun listsDaysWithCountsAndNeverDone() = runTest {
        val vm = StartWorkoutViewModel(plans, SessionRepository(db))

        val days = content(vm).days

        assertEquals(referencePlanExpected.map { it.name }, days.map { it.name })
        assertEquals(referencePlanExpected.map { it.exercises.size }, days.map { it.exerciseCount })
        assertEquals(referencePlanExpected.map { day -> day.exercises.sumOf { it.sets } }, days.map { it.setCount })
        days.forEach { assertNull(it.lastDoneAt) }
    }

    @Test
    fun lastDoneIsTheLatestFinishedSessionOfTheDay() = runTest {
        val day = plans.getActivePlan()!!.days.first()
        finishWorkout(day.id, "2026-12-14T10:00:00Z")
        finishWorkout(day.id, "2026-12-02T10:00:00Z")
        // An open session does not count.
        sessionsAt("2026-12-20T10:00:00Z").startSession(day.id)

        val days = content(StartWorkoutViewModel(plans, SessionRepository(db))).days

        assertEquals(Instant.parse("2026-12-14T10:00:00Z").toEpochMilli(), days.first().lastDoneAt)
        days.drop(1).forEach { assertNull(it.lastDoneAt) }
    }

    @Test
    fun lastDoneSurvivesAReimportMatchingNamesIgnoringCaseAndSpaces() = runTest {
        finishWorkout(plans.getActivePlan()!!.days.first().id, "2026-12-14T10:00:00Z")
        val renamed = referencePlanExpected.map { it.copy(name = "  ${it.name.lowercase()} ") }
        plans.importPlan(ParsedPlan(REFERENCE_SHEET_NAME, renamed, emptyList()), "nuova.xlsx")

        val days = content(StartWorkoutViewModel(plans, SessionRepository(db))).days

        assertEquals(Instant.parse("2026-12-14T10:00:00Z").toEpochMilli(), days.first().lastDoneAt)
    }

    @Test
    fun startingADayOpensOneSession() = runTest {
        val sessions = SessionRepository(db)
        val vm = StartWorkoutViewModel(plans, sessions)
        val dayId = content(vm).days.first().id

        vm.startWorkout(dayId)
        vm.startWorkout(dayId)

        assertEquals(dayId, sessions.observeOpenSession().first { it != null }!!.dayId)
    }
}
