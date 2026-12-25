package com.trackmygymgains.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.trackmygymgains.data.db.entity.ExerciseNoteEntity
import com.trackmygymgains.data.db.entity.SetLogEntity
import com.trackmygymgains.data.db.entity.WorkoutSessionEntity
import com.trackmygymgains.data.db.relation.SessionWithSets
import kotlinx.coroutines.flow.Flow

data class FinishedSessionKey(val dayName: String, val startedAt: Long)

@Dao
interface SessionDao {
    @Query("SELECT planId FROM workout_day WHERE id = :dayId")
    suspend fun planIdForDay(dayId: Long): Long?

    @Insert
    suspend fun insertSession(session: WorkoutSessionEntity): Long

    @Query("SELECT * FROM workout_session WHERE id = :id")
    suspend fun findSession(id: Long): WorkoutSessionEntity?

    @Query("SELECT COUNT(*) FROM workout_session WHERE endedAt IS NULL")
    suspend fun countOpenSessions(): Int

    /** Ends the session, storing the current total of planned sets of its day. */
    @Query(
        """
        UPDATE workout_session SET endedAt = :endedAt,
            plannedSets = (SELECT SUM(pe.sets) FROM planned_exercise pe WHERE pe.dayId = workout_session.dayId)
        WHERE id = :id
        """,
    )
    suspend fun markEnded(id: Long, endedAt: Long)

    /** Stores the current total of planned sets of [dayId] in its finished sessions that have none. */
    @Query(
        """
        UPDATE workout_session
        SET plannedSets = (SELECT SUM(sets) FROM planned_exercise WHERE dayId = :dayId)
        WHERE dayId = :dayId AND endedAt IS NOT NULL AND plannedSets IS NULL
        """,
    )
    suspend fun freezePlannedSets(dayId: Long)

    /** Highest set number logged for the exercise in the open session, 0 if none. */
    @Query(
        """
        SELECT COALESCE(MAX(sl.setNumber), 0) FROM set_log sl
        JOIN workout_session ws ON ws.id = sl.sessionId
        WHERE ws.endedAt IS NULL AND sl.plannedExerciseId = :plannedExerciseId
        """,
    )
    suspend fun loggedSetFloor(plannedExerciseId: Long): Int

    /** Like [loggedSetFloor], emitting again on every change. */
    @Query(
        """
        SELECT COALESCE(MAX(sl.setNumber), 0) FROM set_log sl
        JOIN workout_session ws ON ws.id = sl.sessionId
        WHERE ws.endedAt IS NULL AND sl.plannedExerciseId = :plannedExerciseId
        """,
    )
    fun observeLoggedSetFloor(plannedExerciseId: Long): Flow<Int>

    @Query("DELETE FROM workout_session WHERE id = :id")
    suspend fun deleteSession(id: Long)

    @Transaction
    @Query("SELECT * FROM workout_session WHERE endedAt IS NULL LIMIT 1")
    fun observeOpenSession(): Flow<SessionWithSets?>

    @Transaction
    @Query("SELECT * FROM workout_session WHERE endedAt IS NULL LIMIT 1")
    suspend fun getOpenSession(): SessionWithSets?

    /** Finished sessions, newest first. Room does not order @Relation lists, so callers sort the sets. */
    @Transaction
    @Query("SELECT * FROM workout_session WHERE endedAt IS NOT NULL ORDER BY startedAt DESC, id DESC")
    fun observeFinishedSessions(): Flow<List<SessionWithSets>>

    @Transaction
    @Query("SELECT * FROM workout_session WHERE id = :id")
    fun observeSession(id: Long): Flow<SessionWithSets?>

    @Transaction
    @Query("SELECT * FROM workout_session WHERE id = :id")
    suspend fun getSession(id: Long): SessionWithSets?

    @Query("SELECT * FROM set_log WHERE sessionId = :sessionId AND plannedExerciseId = :plannedExerciseId AND setNumber = :setNumber")
    suspend fun findSet(sessionId: Long, plannedExerciseId: Long, setNumber: Int): SetLogEntity?

    @Insert
    suspend fun insertSets(sets: List<SetLogEntity>)

    @Insert
    suspend fun insertNote(note: ExerciseNoteEntity): Long

    /** (day name, startedAt) of every finished session, used to detect duplicates on history import. */
    @Query(
        """
        SELECT wd.name AS dayName, ws.startedAt AS startedAt FROM workout_session ws
        JOIN workout_day wd ON wd.id = ws.dayId
        WHERE ws.endedAt IS NOT NULL
        """,
    )
    suspend fun finishedSessionKeys(): List<FinishedSessionKey>

    /** Like [finishedSessionKeys], emitting again on every change. */
    @Query(
        """
        SELECT wd.name AS dayName, ws.startedAt AS startedAt FROM workout_session ws
        JOIN workout_day wd ON wd.id = ws.dayId
        WHERE ws.endedAt IS NOT NULL
        """,
    )
    fun observeFinishedSessionKeys(): Flow<List<FinishedSessionKey>>

    @Insert
    suspend fun insertSet(set: SetLogEntity): Long

    @Update
    suspend fun updateSet(set: SetLogEntity): Int

    @Query("DELETE FROM set_log WHERE id = :id")
    suspend fun deleteSet(id: Long)

    @Query("DELETE FROM set_log WHERE sessionId = :sessionId")
    suspend fun deleteSetsOfSession(sessionId: Long)

    /**
     * Sets of the most recent finished session that logged an exercise with [name] (case-insensitive, trimmed),
     * restricted to exercises with that name. Matching is by name so history survives a plan re-import.
     */
    @Query(
        """
        SELECT * FROM set_log
        WHERE sessionId = (
            SELECT ws.id FROM workout_session ws
            JOIN set_log sl ON sl.sessionId = ws.id
            JOIN planned_exercise pe ON pe.id = sl.plannedExerciseId
            WHERE ws.endedAt IS NOT NULL
              AND LOWER(TRIM(pe.name)) = LOWER(TRIM(:name))
              AND (:excludeSessionId IS NULL OR ws.id <> :excludeSessionId)
            ORDER BY ws.startedAt DESC, ws.id DESC
            LIMIT 1
        )
        AND plannedExerciseId IN (
            SELECT pe2.id FROM planned_exercise pe2 WHERE LOWER(TRIM(pe2.name)) = LOWER(TRIM(:name))
        )
        ORDER BY setNumber
        """,
    )
    suspend fun lastPerformance(name: String, excludeSessionId: Long?): List<SetLogEntity>
}
