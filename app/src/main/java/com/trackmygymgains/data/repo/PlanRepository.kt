package com.trackmygymgains.data.repo

import androidx.room.withTransaction
import com.trackmygymgains.data.db.AppDatabase
import com.trackmygymgains.data.db.entity.CustomExerciseNoteEntity
import com.trackmygymgains.data.db.entity.ExerciseNoteEntity
import com.trackmygymgains.data.db.entity.PlannedExerciseEntity
import com.trackmygymgains.data.db.entity.SetLogEntity
import com.trackmygymgains.data.db.entity.WorkoutSessionEntity
import com.trackmygymgains.data.db.entity.WorkoutDayEntity
import com.trackmygymgains.data.db.entity.WorkoutPlanEntity
import com.trackmygymgains.data.db.relation.DayWithExercises
import com.trackmygymgains.data.db.relation.PlanWithDays
import com.trackmygymgains.data.plan.ParsedPlan
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/** Outcome of [PlanRepository.importPlan]. */
data class ImportResult(val planId: Long, val importedSessions: Int, val skippedDuplicates: Int)

/** Outcome of [PlanRepository.updateExercise]. */
sealed interface UpdateExerciseResult {
    data object Updated : UpdateExerciseResult

    /** Nothing changed: the open session already logged set [minSets] of the exercise. */
    data class BelowLoggedSets(val minSets: Int) : UpdateExerciseResult

    data object NotFound : UpdateExerciseResult
}

class PlanRepository(
    private val db: AppDatabase,
    private val clock: Clock = Clock.systemUTC(),
    private val zone: ZoneId = ZoneId.systemDefault(),
) {
    private val dao get() = db.planDao()
    private val sessionDao get() = db.sessionDao()

    /**
     * Imports [parsed] as the only active plan, in one transaction. Previous plans are kept but deactivated.
     * The history in [ParsedPlan.history] is imported in the same transaction, skipping
     * sessions already present (same day name and local date as a finished session).
     */
    suspend fun importPlan(parsed: ParsedPlan, sourceFileName: String?, planName: String = parsed.sheetName): ImportResult =
        db.withTransaction {
            dao.deactivateAll()
            val planId = dao.insertPlan(
                WorkoutPlanEntity(
                    name = planName,
                    sourceFileName = sourceFileName,
                    sheetName = parsed.sheetName,
                    importedAt = clock.millis(),
                    isActive = true,
                ),
            )
            val dayIds = ArrayList<Long>()
            val exerciseIds = ArrayList<List<Long>>()
            parsed.days.forEachIndexed { dayIndex, day ->
                val dayId = dao.insertDay(
                    WorkoutDayEntity(planId = planId, name = day.name, position = dayIndex),
                )
                dayIds += dayId
                exerciseIds += dao.insertExercises(
                    day.exercises.mapIndexed { index, ex ->
                        PlannedExerciseEntity(
                            dayId = dayId,
                            position = index,
                            name = ex.name,
                            sets = ex.sets,
                            targetReps = ex.targetReps,
                            targetRir = ex.targetRir,
                            restSeconds = ex.restSeconds,
                            notes = ex.notes,
                        )
                    },
                )
            }
            importHistory(parsed, planId, dayIds, exerciseIds)
        }

    private suspend fun importHistory(
        parsed: ParsedPlan,
        planId: Long,
        dayIds: List<Long>,
        exerciseIds: List<List<Long>>,
    ): ImportResult {
        if (parsed.history.isEmpty()) return ImportResult(planId, 0, 0)
        val seen = sessionDao.finishedSessionKeys()
            .mapTo(HashSet()) { it.dayName.trim().lowercase() to Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() }
        var imported = 0
        var skipped = 0
        for (h in parsed.history) {
            val key = parsed.days[h.dayIndex].name.trim().lowercase() to h.date
            if (!seen.add(key)) {
                skipped++
                continue
            }
            val startedAt = h.date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
            val sessionId = sessionDao.insertSession(
                WorkoutSessionEntity(
                    planId = planId,
                    dayId = dayIds[h.dayIndex],
                    startedAt = startedAt,
                    endedAt = startedAt,
                    imported = true,
                    plannedSets = parsed.days[h.dayIndex].exercises.sumOf { it.sets },
                ),
            )
            for (ex in h.exercises) {
                val exerciseId = exerciseIds[h.dayIndex][ex.exerciseIndex]
                if (ex.sets.isNotEmpty()) {
                    sessionDao.insertSets(
                        ex.sets.mapIndexed { i, s ->
                            SetLogEntity(
                                sessionId = sessionId,
                                plannedExerciseId = exerciseId,
                                setNumber = i + 1,
                                loadKg = s.loadKg,
                                reps = s.reps,
                                outcome = s.outcome,
                                rir = s.rir,
                                completedAt = startedAt,
                            )
                        },
                    )
                }
                ex.feedback?.let {
                    sessionDao.insertNote(ExerciseNoteEntity(sessionId = sessionId, plannedExerciseId = exerciseId, note = it))
                }
            }
            imported++
        }
        return ImportResult(planId, imported, skipped)
    }

    /**
     * Changes the targets of one planned exercise, in one transaction. Blank targets become null.
     * Before the change, finished sessions of its day without a recorded planned total get the current one,
     * so past workouts keep it. Exercises with the same name on other days are not touched.
     *
     * Throws [IllegalArgumentException] when [sets] is outside [MIN_SETS]..[MAX_SETS] or a trimmed target is
     * longer than [MAX_TARGET_LENGTH].
     */
    suspend fun updateExercise(
        exerciseId: Long,
        sets: Int,
        targetReps: String?,
        targetRir: String?,
    ): UpdateExerciseResult {
        require(sets in MIN_SETS..MAX_SETS) { "sets must be in $MIN_SETS..$MAX_SETS, was $sets" }
        val reps = cleanTarget(targetReps)
        val rir = cleanTarget(targetRir)
        return db.withTransaction {
            val exercise = dao.findExercise(exerciseId) ?: return@withTransaction UpdateExerciseResult.NotFound
            val floor = sessionDao.loggedSetFloor(exerciseId)
            if (sets < floor) return@withTransaction UpdateExerciseResult.BelowLoggedSets(floor)
            sessionDao.freezePlannedSets(exercise.dayId)
            dao.updateExerciseTargets(exerciseId, sets, reps, rir)
            UpdateExerciseResult.Updated
        }
    }

    private fun cleanTarget(value: String?): String? {
        val text = value?.trim().orEmpty()
        require(text.length <= MAX_TARGET_LENGTH) { "target must be at most $MAX_TARGET_LENGTH characters" }
        return text.ifEmpty { null }
    }

    /**
     * Sets the note of every exercise named [exerciseName] (ignoring case and surrounding spaces),
     * in this and future plans. A blank [note] leaves the exercise without a note.
     */
    suspend fun setExerciseNote(exerciseName: String, note: String) {
        dao.upsertCustomNote(CustomExerciseNoteEntity(exerciseKey(exerciseName), note.trim()))
    }

    fun observeActivePlan(): Flow<WorkoutPlan?> =
        combine(dao.observeActivePlan(), dao.observeCustomNotes()) { plan, notes -> plan?.toDomain(notes.byKey()) }

    suspend fun getActivePlan(): WorkoutPlan? = dao.getActivePlan()?.toDomain(dao.getCustomNotes().byKey())

    fun observeHasActivePlan(): Flow<Boolean> = observeActivePlan().map { it != null }

    /** A day of any plan (active or not), e.g. the day of an open session after a re-import. */
    suspend fun getDay(dayId: Long): WorkoutDay? = dao.getDay(dayId)?.toDomain(dao.getCustomNotes().byKey())

    fun observeDay(dayId: Long): Flow<WorkoutDay?> =
        combine(dao.observeDay(dayId), dao.observeCustomNotes()) { day, notes -> day?.toDomain(notes.byKey()) }

    private fun exerciseKey(name: String): String = name.trim().lowercase()

    private fun List<CustomExerciseNoteEntity>.byKey(): Map<String, String> = associate { it.exerciseKey to it.note }

    private fun PlanWithDays.toDomain(customNotes: Map<String, String>): WorkoutPlan = WorkoutPlan(
        id = plan.id,
        name = plan.name,
        sheetName = plan.sheetName,
        sourceFileName = plan.sourceFileName,
        importedAt = plan.importedAt,
        days = days.sortedBy { it.day.position }.map { it.toDomain(customNotes) },
    )

    private fun DayWithExercises.toDomain(customNotes: Map<String, String>): WorkoutDay = WorkoutDay(
        id = day.id,
        name = day.name,
        position = day.position,
        exercises = exercises.sortedBy { it.position }.map { e ->
            val custom = customNotes[exerciseKey(e.name)]
            PlannedExercise(
                id = e.id,
                position = e.position,
                name = e.name,
                sets = e.sets,
                targetReps = e.targetReps,
                targetRir = e.targetRir,
                restSeconds = e.restSeconds,
                notes = if (custom == null) e.notes else custom.ifEmpty { null },
            )
        },
    )

    companion object {
        const val MIN_SETS = 1
        const val MAX_SETS = 20

        /** Maximum length of a rep or RIR target. */
        const val MAX_TARGET_LENGTH = 30
    }
}
