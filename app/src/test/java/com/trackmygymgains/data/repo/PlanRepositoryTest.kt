package com.trackmygymgains.data.repo

import com.trackmygymgains.data.model.SetOutcome
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.trackmygymgains.data.db.AppDatabase
import com.trackmygymgains.data.plan.ParsedDay
import com.trackmygymgains.data.plan.ParsedExercise
import com.trackmygymgains.data.plan.ParsedPlan
import com.trackmygymgains.testing.REFERENCE_SHEET_NAME
import com.trackmygymgains.testing.referencePlanExpected
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
class PlanRepositoryTest {

    private lateinit var db: AppDatabase
    private lateinit var repo: PlanRepository
    private val fixedInstant = Instant.parse("2026-11-24T10:15:30Z")

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = PlanRepository(db, Clock.fixed(fixedInstant, ZoneOffset.UTC))
    }

    @After
    fun tearDown() {
        db.close()
    }

    private val otherPlan = ParsedPlan(
        "OTHER SHEET",
        listOf(ParsedDay("UPPER", listOf(ParsedExercise("SQUAT", 5, "5", "2", null, null)))),
        emptyList(),
    )

    private fun referenceParsed() = ParsedPlan(REFERENCE_SHEET_NAME, referencePlanExpected, emptyList())

    private fun WorkoutPlan.asParsedDays(): List<ParsedDay> = days.map { d ->
        ParsedDay(
            d.name,
            d.exercises.map { e ->
                ParsedExercise(e.name, e.sets, e.targetReps, e.targetRir, e.restSeconds, e.notes)
            },
        )
    }

    private fun countRows(table: String): Int =
        db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM $table").use {
            it.moveToFirst()
            it.getInt(0)
        }

    @Test
    fun importRoundTripsReferencePlanExactly() = runTest {
        val id = repo.importPlan(referenceParsed(), sourceFileName = "scheda.xlsx").planId

        val plan = repo.getActivePlan()!!
        assertEquals(id, plan.id)
        assertEquals(REFERENCE_SHEET_NAME, plan.name)
        assertEquals(REFERENCE_SHEET_NAME, plan.sheetName)
        assertEquals("scheda.xlsx", plan.sourceFileName)
        assertEquals(fixedInstant.toEpochMilli(), plan.importedAt)
        assertEquals(referencePlanExpected, plan.asParsedDays())
        assertEquals(listOf(0, 1, 2), plan.days.map { it.position })
        plan.days.forEach { day ->
            assertEquals(day.exercises.indices.toList(), day.exercises.map { it.position })
        }
        // Null rest (jump set) and null notes survive the round trip.
        assertNull(plan.days[2].exercises[0].restSeconds)
        assertNull(plan.days[0].exercises[2].notes)
    }

    @Test
    fun importPlanDefaultsNameToSheetName() = runTest {
        repo.importPlan(otherPlan, sourceFileName = null)
        assertEquals("OTHER SHEET", repo.getActivePlan()!!.name)
        assertNull(repo.getActivePlan()!!.sourceFileName)
    }

    @Test
    fun secondImportBecomesOnlyActiveAndFirstIsKept() = runTest {
        val firstId = repo.importPlan(referenceParsed(), sourceFileName = "a.xlsx").planId
        val secondId = repo.importPlan(otherPlan, sourceFileName = "b.xlsx", planName = "Scheda nuova").planId

        val active = repo.getActivePlan()!!
        assertEquals(secondId, active.id)
        assertEquals("Scheda nuova", active.name)
        assertEquals(listOf(ParsedDay("UPPER", listOf(ParsedExercise("SQUAT", 5, "5", "2", null, null)))), active.asParsedDays())

        // The first plan still exists, deactivated, with its days and exercises.
        assertEquals(2, countRows("workout_plan"))
        val isActiveFirst = db.openHelper.readableDatabase
            .query("SELECT isActive FROM workout_plan WHERE id = $firstId").use {
                it.moveToFirst()
                it.getInt(0)
            }
        assertEquals(0, isActiveFirst)
        assertEquals(3 + 1, countRows("workout_day"))
        assertEquals(referencePlanExpected.sumOf { it.exercises.size } + 1, countRows("planned_exercise"))
    }

    @Test
    fun observeActivePlanEmitsNullThenPlan() = runTest {
        assertNull(repo.observeActivePlan().first())

        repo.importPlan(referenceParsed(), sourceFileName = null)
        val emitted = repo.observeActivePlan().first { it != null }
        assertEquals(referencePlanExpected, emitted!!.asParsedDays())
    }

    @Test
    fun observeHasActivePlanReflectsImport() = runTest {
        assertFalse(repo.observeHasActivePlan().first())

        repo.importPlan(referenceParsed(), sourceFileName = null)
        assertTrue(repo.observeHasActivePlan().first { it })
    }

    private fun sheet(vararg days: ParsedDay) = ParsedPlan("SHEET", days.toList(), emptyList())

    private fun day(name: String, vararg exercises: Pair<String, String?>) =
        ParsedDay(name, exercises.map { (ex, note) -> ParsedExercise(ex, 3, "8", "1-2", 120, note) })

    private suspend fun activeNotes(): List<String?> =
        repo.getActivePlan()!!.days.flatMap { d -> d.exercises.map { it.notes } }

    @Test
    fun customNoteReplacesSheetNoteAndCanBeEditedAgain() = runTest {
        repo.importPlan(sheet(day("A", "SQUAT" to "sheet", "PULL UP" to "other")), sourceFileName = null)

        repo.setExerciseNote("SQUAT", "  first edit  ")
        assertEquals(listOf("first edit", "other"), activeNotes())

        repo.setExerciseNote("SQUAT", "second edit")
        assertEquals(listOf("second edit", "other"), activeNotes())
        assertEquals(1, countRows("custom_exercise_note"))
    }

    @Test
    fun clearedNoteHidesSheetNoteEvenAfterReimport() = runTest {
        repo.importPlan(sheet(day("A", "SQUAT" to "sheet")), sourceFileName = null)

        repo.setExerciseNote("SQUAT", "   ")
        assertEquals(listOf<String?>(null), activeNotes())

        repo.importPlan(sheet(day("A", "SQUAT" to "new sheet")), sourceFileName = null)
        assertEquals(listOf<String?>(null), activeNotes())
    }

    @Test
    fun customNoteAppliesToSameExerciseOnEveryDay() = runTest {
        repo.importPlan(
            sheet(day("A", "Squat" to "a"), day("B", " SQUAT " to null), day("C", "squat" to "c")),
            sourceFileName = null,
        )

        repo.setExerciseNote("  sQuAt", "shared")

        assertEquals(listOf("shared", "shared", "shared"), activeNotes())
        val plan = repo.getActivePlan()!!
        plan.days.forEach { d -> assertEquals("shared", repo.getDay(d.id)!!.exercises.single().notes) }
        assertEquals(plan, repo.observeActivePlan().first())
    }

    @Test
    fun reimportKeepsCustomNoteAndTakesNewNotesForUntouchedExercises() = runTest {
        repo.importPlan(sheet(day("A", "SQUAT" to "old", "PULL UP" to "old")), sourceFileName = null)
        repo.setExerciseNote("SQUAT", "mine")

        repo.importPlan(sheet(day("A", "SQUAT" to "new", "PULL UP" to "new")), sourceFileName = null)

        assertEquals(listOf("mine", "new"), activeNotes())
    }

    @Test
    fun observeDayEmitsNewNote() = runTest {
        repo.importPlan(sheet(day("A", "SQUAT" to "sheet")), sourceFileName = null)
        val dayId = repo.getActivePlan()!!.days.single().id

        val emitted = Channel<String?>(Channel.UNLIMITED)
        backgroundScope.launch {
            repo.observeDay(dayId).collect { emitted.send(it!!.exercises.single().notes) }
        }
        assertEquals("sheet", emitted.receive())

        repo.setExerciseNote("SQUAT", "mine")
        var note = emitted.receive()
        while (note == "sheet") note = emitted.receive()
        assertEquals("mine", note)
    }

    @Test
    fun failedImportRollsBackAndKeepsPreviousPlanActive() = runTest {
        val firstId = repo.importPlan(referenceParsed(), sourceFileName = "a.xlsx").planId

        // A trigger that aborts the insert of one specific exercise, i.e. midway through the import
        // (after the new plan row and its first day were already written).
        db.openHelper.writableDatabase.execSQL(
            """
            CREATE TRIGGER fail_on_boom BEFORE INSERT ON planned_exercise
            WHEN NEW.name = 'BOOM'
            BEGIN SELECT RAISE(ABORT, 'boom'); END
            """.trimIndent(),
        )
        val broken = ParsedPlan(
            "BROKEN",
            listOf(
                ParsedDay("DAY A", listOf(ParsedExercise("SQUAT", 5, "5", "2", 180, null))),
                ParsedDay("DAY B", listOf(ParsedExercise("BOOM", 3, "8", null, null, null))),
            ),
            emptyList(),
        )

        assertTrue(runCatching { repo.importPlan(broken, sourceFileName = "broken.xlsx") }.isFailure)

        val active = repo.getActivePlan()!!
        assertEquals(firstId, active.id)
        assertEquals(referencePlanExpected, active.asParsedDays())
        assertEquals(1, countRows("workout_plan"))
        assertEquals(referencePlanExpected.size, countRows("workout_day"))
        assertEquals(referencePlanExpected.sumOf { it.exercises.size }, countRows("planned_exercise"))
    }

    private fun twoDays() = sheet(
        ParsedDay(
            "A",
            listOf(
                ParsedExercise("SQUAT", 3, "8", "1-2", 120, "sheet"),
                ParsedExercise("PULL UP", 2, "4-6", "1", null, null),
            ),
        ),
        ParsedDay("B", listOf(ParsedExercise("SQUAT", 4, "5", "2", 180, "other"))),
    )

    private suspend fun importTwoDays(): WorkoutPlan {
        repo.importPlan(twoDays(), sourceFileName = null)
        return repo.getActivePlan()!!
    }

    private fun sessions() = SessionRepository(db, Clock.fixed(fixedInstant, ZoneOffset.UTC))

    private suspend fun finished(dayId: Long): Long {
        val id = sessions().startSession(dayId)
        sessions().finishSession(id)
        return id
    }

    /** A session saved before planned totals were recorded. */
    private fun forgetPlannedSets(sessionId: Long) {
        db.openHelper.writableDatabase.execSQL("UPDATE workout_session SET plannedSets = NULL WHERE id = $sessionId")
    }

    private suspend fun plannedSetsOf(sessionId: Long): Int? = sessions().observeSession(sessionId).first()!!.plannedSets

    @Test
    fun updateExerciseChangesOnlyTheTargetsOfThatRow() = runTest {
        val before = importTwoDays()
        val squat = before.days[0].exercises[0]

        val result = repo.updateExercise(squat.id, 5, "  6-8 ", " 0 ")

        assertEquals(UpdateExerciseResult.Updated, result)
        val after = repo.getActivePlan()!!
        assertEquals(squat.copy(sets = 5, targetReps = "6-8", targetRir = "0"), after.days[0].exercises[0])
        assertEquals(before.days[0].exercises[1], after.days[0].exercises[1])
        // Same name on another day.
        assertEquals(before.days[1], after.days[1])
    }

    @Test
    fun updateExerciseTurnsBlankTargetsIntoNull() = runTest {
        val squat = importTwoDays().days[0].exercises[0]

        repo.updateExercise(squat.id, 3, "   ", null)

        val after = repo.getActivePlan()!!.days[0].exercises[0]
        assertNull(after.targetReps)
        assertNull(after.targetRir)
    }

    @Test
    fun updateExerciseValidatesRanges() = runTest {
        val plan = importTwoDays()
        val id = plan.days[0].exercises[0].id
        val longest = "x".repeat(PlanRepository.MAX_TARGET_LENGTH)

        assertTrue(runCatching { repo.updateExercise(id, 0, "8", "1") }.exceptionOrNull() is IllegalArgumentException)
        assertTrue(runCatching { repo.updateExercise(id, 21, "8", "1") }.exceptionOrNull() is IllegalArgumentException)
        assertTrue(runCatching { repo.updateExercise(id, 3, longest + "x", "1") }.exceptionOrNull() is IllegalArgumentException)
        assertTrue(runCatching { repo.updateExercise(id, 3, "8", longest + "x") }.exceptionOrNull() is IllegalArgumentException)
        assertEquals(plan, repo.getActivePlan())

        assertEquals(UpdateExerciseResult.Updated, repo.updateExercise(id, PlanRepository.MIN_SETS, " $longest ", "1"))
        assertEquals(UpdateExerciseResult.Updated, repo.updateExercise(id, PlanRepository.MAX_SETS, "8", longest))
    }

    @Test
    fun updateExerciseReportsUnknownId() = runTest {
        importTwoDays()

        assertEquals(UpdateExerciseResult.NotFound, repo.updateExercise(9999, 3, "8", "1"))
    }

    @Test
    fun editFreezesTheOldTotalOfFinishedSessionsOfThatDayOnly() = runTest {
        val plan = importTwoDays()
        val (dayA, dayB) = plan.days
        val legacy = finished(dayA.id).also(::forgetPlannedSets)
        val recorded = finished(dayA.id)
        db.openHelper.writableDatabase.execSQL("UPDATE workout_session SET plannedSets = 99 WHERE id = $recorded")
        val otherDay = finished(dayB.id).also(::forgetPlannedSets)
        val open = sessions().startSession(dayA.id)

        repo.updateExercise(dayA.exercises[0].id, 10, "8", "1")

        assertEquals(5, plannedSetsOf(legacy))
        assertEquals(99, plannedSetsOf(recorded))
        assertNull(plannedSetsOf(otherDay))
        assertNull(plannedSetsOf(open))
    }

    @Test
    fun secondEditKeepsTheFirstFrozenTotal() = runTest {
        val day = importTwoDays().days[0]
        val legacy = finished(day.id).also(::forgetPlannedSets)

        repo.updateExercise(day.exercises[0].id, 6, "8", "1")
        repo.updateExercise(day.exercises[1].id, 7, "8", "1")

        assertEquals(5, plannedSetsOf(legacy))
    }

    @Test
    fun setsCannotGoBelowTheSetsLoggedInTheOpenSession() = runTest {
        val plan = importTwoDays()
        val day = plan.days[0]
        val squat = day.exercises[0]
        val legacy = finished(day.id).also(::forgetPlannedSets)
        val open = sessions().startSession(day.id)
        sessions().logSet(open, squat.id, 2, 50.0, 8, SetOutcome.BUFFER, 1)

        assertEquals(UpdateExerciseResult.BelowLoggedSets(2), repo.updateExercise(squat.id, 1, "9", "0"))
        // Nothing was written.
        assertEquals(plan, repo.getActivePlan())
        assertNull(plannedSetsOf(legacy))

        assertEquals(UpdateExerciseResult.Updated, repo.updateExercise(squat.id, 2, "8", "1"))
        // Exercises without logged sets are not limited.
        assertEquals(UpdateExerciseResult.Updated, repo.updateExercise(day.exercises[1].id, 1, "8", "1"))
    }

    @Test
    fun openSessionOfAnotherDayDoesNotLimit() = runTest {
        val (dayA, dayB) = importTwoDays().days
        val open = sessions().startSession(dayB.id)
        sessions().logSet(open, dayB.exercises[0].id, 3, 50.0, 8, SetOutcome.BUFFER, 1)

        assertEquals(UpdateExerciseResult.Updated, repo.updateExercise(dayA.exercises[0].id, 1, "8", "1"))
    }

    @Test
    fun finishedSessionsDoNotLimit() = runTest {
        val day = importTwoDays().days[0]
        val id = sessions().startSession(day.id)
        sessions().logSet(id, day.exercises[0].id, 3, 50.0, 8, SetOutcome.BUFFER, 1)
        sessions().finishSession(id)

        assertEquals(UpdateExerciseResult.Updated, repo.updateExercise(day.exercises[0].id, 1, "8", "1"))
    }

    @Test
    fun newImportReplacesEditedTargetsAndKeepsCustomNotes() = runTest {
        val squat = importTwoDays().days[0].exercises[0]
        repo.updateExercise(squat.id, 6, "10", "0")
        repo.setExerciseNote("SQUAT", "mine")

        val after = importTwoDays().days[0].exercises[0]

        assertEquals(3, after.sets)
        assertEquals("8", after.targetReps)
        assertEquals("1-2", after.targetRir)
        assertEquals("mine", after.notes)
    }
}
