package com.drivesense.ai.data.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** One saved monitoring session. Only statistics are stored, never images or video. */
@Entity(tableName = "trips")
data class TripEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startTimeMillis: Long,
    val durationSec: Long,
    val averageRisk: Int,
    val maxRisk: Int,
    val drowsinessEvents: Int,
    val yawningEvents: Int,
    val distractionEvents: Int,
    val totalAlerts: Int,
)

@Entity(
    tableName = "trip_samples",
    foreignKeys = [
        ForeignKey(
            entity = TripEntity::class,
            parentColumns = ["id"],
            childColumns = ["tripId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("tripId")],
)
data class SampleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tripId: Long,
    val offsetSec: Int,
    val risk: Int,
    val perclos: Float,
    val blinks: Int,
)

@Entity(
    tableName = "label_spans",
    foreignKeys = [
        ForeignKey(
            entity = TripEntity::class,
            parentColumns = ["id"],
            childColumns = ["tripId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("tripId")],
)
data class LabelSpanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tripId: Long,
    val label: String,
    val startMs: Long,
    val endMs: Long,
)

@Entity(
    tableName = "safety_events",
    foreignKeys = [
        ForeignKey(
            entity = TripEntity::class,
            parentColumns = ["id"],
            childColumns = ["tripId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("tripId")],
)
data class EventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tripId: Long,
    val type: String,
    val level: String,
    val timeMillis: Long,
    val detail: String,
    val alerted: Boolean,
)
