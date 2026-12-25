package com.trackmygymgains.ui.day

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.test.core.app.ApplicationProvider
import com.trackmygymgains.data.db.AppDatabase
import com.trackmygymgains.data.model.SetOutcome
import com.trackmygymgains.data.plan.ParsedPlan
import com.trackmygymgains.data.repo.PlanRepository
import com.trackmygymgains.data.repo.PlannedExercise
import com.trackmygymgains.data.repo.SessionRepository
import com.trackmygymgains.data.repo.WorkoutDay
import com.trackmygymgains.testing.REFERENCE_SHEET_NAME
import com.trackmygymgains.testing.referencePlanExpected
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.concurrent.CopyOnWriteArrayList

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class EditExerciseViewModelTest {
    private lateinit var db: AppDatabase
    private lateinit var plans: PlanRepository
    private lateinit var sessions: SessionRepository
    private lateinit var day: WorkoutDay

    /** SQL of the writes to exercise targets and custom notes. */
    private val writes = CopyOnWriteArrayList<String>()

    private val editors = mutableListOf<EditExerciseViewModel>()

    private val first get() = day.exercises.first()

    @Before
    fun setUp(): Unit = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCallback(
                RoomDatabase.QueryCallback { sql, _ ->
                    val write = !sql.startsWith("SELECT", ignoreCase = true) && !sql.contains("TRIGGER")
                    if (write && (sql.contains("targetReps") || sql.contains("custom_exercise_note"))) writes += sql
                },
                { it.run() },
            )
            .build()
        plans = PlanRepository(db)
        sessions = SessionRepository(db)
        plans.importPlan(ParsedPlan(REFERENCE_SHEET_NAME, referencePlanExpected, emptyList()), "scheda.xlsx")
        day = plans.getActivePlan()!!.days.first()
        writes.clear()
    }

    @After
    fun tearDown(): Unit = runBlocking {
        // The editors keep observing the database: stop them before closing it.
        editors.forEach { it.viewModelScope.coroutineContext.job.cancelAndJoin() }
        db.close()
        Dispatchers.resetMain()
    }

    private fun viewModel(savedState: SavedStateHandle = SavedStateHandle()) =
        EditExerciseViewModel(savedState, plans, sessions).also { editors += it }

    private fun opened(exercise: PlannedExercise = first) = viewModel().apply { open(exercise) }

    private suspend fun stored(): PlannedExercise = plans.getDay(day.id)!!.exercises.first()

    private suspend fun await(condition: () -> Boolean) = withTimeout(5_000) {
        while (!condition()) delay(10)
    }

    private suspend fun logSets(count: Int) {
        val sessionId = sessions.startSession(day.id)
        for (n in 1..count) sessions.logSet(sessionId, first.id, n, 50.0, 6, SetOutcome.BUFFER, 2)
    }

    private fun noteWrites() = writes.count { it.contains("custom_exercise_note") }

    private fun targetWrites() = writes.count { it.contains("targetReps") }

    @Test
    fun openPrefillsTheDraft() {
        val draft = opened().draft!!

        assertEquals("PULL UP", draft.name)
        assertEquals(3, draft.sets)
        assertEquals("4-6", draft.reps)
        assertEquals("1-2", draft.rir)
        assertEquals("NO ELASTICO - CLASSICO", draft.note)
        assertTrue(draft.canSave)
    }

    @Test
    fun savingTargetsDoesNotWriteTheNote(): Unit = runBlocking {
        val vm = opened()
        vm.increaseSets()
        vm.setReps("  MAX ")
        vm.setRir("   ")

        vm.save()!!.join()

        assertNull(vm.draft)
        assertEquals(4, stored().sets)
        assertEquals("MAX", stored().targetReps)
        assertNull(stored().targetRir)
        assertEquals(0, noteWrites())
    }

    @Test
    fun savingOnlyTheNoteDoesNotWriteTheTargets(): Unit = runBlocking {
        val vm = opened()
        vm.setNote("  presa larga ")

        vm.save()!!.join()

        assertEquals("presa larga", stored().notes)
        assertEquals(0, targetWrites())
        assertEquals(1, noteWrites())
    }

    @Test
    fun unchangedDraftJustCloses() {
        val vm = opened()
        vm.setReps(" 4-6 ")
        vm.setNote("NO ELASTICO - CLASSICO  ")

        assertNull(vm.save())

        assertNull(vm.draft)
        assertTrue(writes.isEmpty())
    }

    @Test
    fun doubleSaveWritesOnce(): Unit = runBlocking {
        val vm = opened()
        vm.increaseSets()

        val job = vm.save()
        vm.save()
        job!!.join()
        vm.save()

        assertEquals(1, targetWrites())
    }

    @Test
    fun dismissDiscardsTheDraft(): Unit = runBlocking {
        val vm = opened()
        vm.increaseSets()
        vm.setNote("x")

        vm.dismiss()
        vm.open(first)

        assertEquals(3, vm.draft!!.sets)
        assertEquals("NO ELASTICO - CLASSICO", vm.draft!!.note)
        assertTrue(writes.isEmpty())
    }

    @Test
    fun draftIsRestoredFromSavedState() {
        val savedState = SavedStateHandle()
        val vm = viewModel(savedState)
        vm.open(first)
        vm.setReps("8-10")

        assertEquals(vm.draft, viewModel(savedState).draft)
    }

    @Test
    fun stepperStaysWithinTheLimits() {
        val vm = opened()

        repeat(30) { vm.decreaseSets() }
        assertEquals(PlanRepository.MIN_SETS, vm.draft!!.sets)
        assertFalse(vm.canDecreaseSets)

        repeat(30) { vm.increaseSets() }
        assertEquals(PlanRepository.MAX_SETS, vm.draft!!.sets)
        assertFalse(vm.canIncreaseSets)
    }

    @Test
    fun stepperStopsAtTheSetsAlreadyLogged(): Unit = runBlocking {
        logSets(2)
        val vm = opened()
        await { vm.floor == 2 }

        repeat(3) { vm.decreaseSets() }

        assertEquals(2, vm.draft!!.sets)
        assertFalse(vm.canDecreaseSets)
    }

    @Test
    fun setLoggedBeforeSavingKeepsTheEditorOpen(): Unit = runBlocking {
        val sessionId = sessions.startSession(day.id)
        val vm = opened()
        vm.decreaseSets()
        vm.decreaseSets()
        vm.setNote("x")
        for (n in 1..2) sessions.logSet(sessionId, first.id, n, 50.0, 6, SetOutcome.BUFFER, 2)

        vm.save()!!.join()

        assertNotNull(vm.draft)
        assertEquals(2, vm.floor)
        assertEquals(2, vm.draft!!.sets)
        assertEquals(3, stored().sets)
        assertEquals(0, noteWrites())
    }

    @Test
    fun missingExerciseCloses(): Unit = runBlocking {
        val vm = opened(first.copy(id = 9_999))
        vm.increaseSets()
        vm.setNote("x")

        vm.save()!!.join()

        assertNull(vm.draft)
        assertEquals(0, noteWrites())
    }

    @Test
    fun tooLongTargetsBlockSaving() {
        val long = "x".repeat(PlanRepository.MAX_TARGET_LENGTH + 1)
        val vm = opened()

        vm.setReps(long)
        assertTrue(vm.draft!!.repsTooLong)
        assertFalse(vm.draft!!.canSave)
        assertNull(vm.save())
        assertNotNull(vm.draft)

        vm.setReps(" ${long.dropLast(1)} ")
        assertTrue(vm.draft!!.canSave)
        vm.setRir(long)
        assertFalse(vm.draft!!.canSave)
    }

    @Test
    fun outOfRangeSheetValuesAreShownAndOnlyTheyNeedFixing() {
        val long = "y".repeat(PlanRepository.MAX_TARGET_LENGTH + 5)
        val vm = opened(first.copy(sets = 22, targetRir = long))

        assertEquals(22, vm.draft!!.sets)
        assertEquals(long, vm.draft!!.rir)
        assertFalse(vm.canIncreaseSets)
        assertFalse(vm.draft!!.canSave)

        vm.decreaseSets()
        vm.decreaseSets()
        vm.setRir("1-2")

        assertTrue(vm.draft!!.canSave)
    }
}
