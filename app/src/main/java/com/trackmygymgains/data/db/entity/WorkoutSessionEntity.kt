package com.trackmygymgains.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "workout_session",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutPlanEntity::class,
            parentColumns = ["id"],
            childColumns = ["planId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = WorkoutDayEntity::class,
            parentColumns = ["id"],
            childColumns = ["dayId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("planId"), Index("dayId")],
)
data class WorkoutSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planId: Long,
    val dayId: Long,
    /** Epoch millis. */
    val startedAt: Long,
    /** Epoch millis; null while the session is open. */
    val endedAt: Long?,
    /** True for sessions created from the history stored in the imported plan sheet. */
    @ColumnInfo(defaultValue = "0") val imported: Boolean = false,
    /** Total sets planned by the day when the workout was done; null when not recorded. */
    val plannedSets: Int? = null,
)
