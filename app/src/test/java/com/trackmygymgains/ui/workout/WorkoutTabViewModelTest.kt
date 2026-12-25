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
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class WorkoutTabViewModelTest {
    private lateinit var db: AppDatabase
    private lateinit var sessions: SessionRepository
    private var dayId = 0L

    @Before
    fun setUp() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val plans = PlanRepository(db)
        sessions = SessionRepository(db)
        plans.importPlan(ParsedPlan(REFERENCE_SHEET_NAME, referencePlanExpected, emptyList()), "scheda.xlsx")
        dayId = plans.getActivePlan()!!.days.first().id
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private suspend fun WorkoutTabViewModel.next(expected: WorkoutTabState) =
        assertEquals(expected, state.first { it == expected })

    @Test
    fun finishedSessionAsksForItsSummaryOnce() = runTest {
        val vm = WorkoutTabViewModel(sessions)
        vm.next(WorkoutTabState.Idle)

        val id = sessions.startSession(dayId)
        vm.next(WorkoutTabState.Open(id))
        sessions.finishSession(id)
        vm.next(WorkoutTabState.Finished(id))

        vm.onSummaryOpened()
        assertEquals(WorkoutTabState.Idle, vm.state.value)
    }

    @Test
    fun discardedSessionGoesBackToIdle() = runTest {
        val id = sessions.startSession(dayId)
        val vm = WorkoutTabViewModel(sessions)
        vm.next(WorkoutTabState.Open(id))

        sessions.discardSession(id)

        assertEquals(WorkoutTabState.Idle, vm.state.first { it !is WorkoutTabState.Open })
    }

    @Test
    fun newSessionReplacesAPendingSummary() = runTest {
        val first = sessions.startSession(dayId)
        val vm = WorkoutTabViewModel(sessions)
        vm.next(WorkoutTabState.Open(first))
        sessions.finishSession(first)
        vm.next(WorkoutTabState.Finished(first))

        val second = sessions.startSession(dayId)

        vm.next(WorkoutTabState.Open(second))
        vm.onSummaryOpened()
        assertEquals(WorkoutTabState.Open(second), vm.state.value)
    }
}
