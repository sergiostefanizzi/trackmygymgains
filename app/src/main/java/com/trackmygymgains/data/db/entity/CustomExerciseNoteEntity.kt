package com.trackmygymgains.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Note written in the app for an exercise, overriding the sheet NOTE on every day and plan.
 * [exerciseKey] is the trimmed, lowercased exercise name; an empty [note] means "no note".
 */
@Entity(tableName = "custom_exercise_note")
data class CustomExerciseNoteEntity(
    @PrimaryKey val exerciseKey: String,
    val note: String,
)
