package com.drivesense.ai.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
abstract class TripDao {

    @Insert
    protected abstract suspend fun insertTrip(trip: TripEntity): Long

    @Insert
    protected abstract suspend fun insertEvents(events: List<EventEntity>)

    @Insert
    protected abstract suspend fun insertSamples(samples: List<SampleEntity>)

    @Insert
    protected abstract suspend fun insertLabels(labels: List<LabelSpanEntity>)

    @Query("DELETE FROM label_spans WHERE tripId = :id")
    protected abstract suspend fun deleteLabelsOf(id: Long)

    @Update
    protected abstract suspend fun updateTrip(trip: TripEntity)

    @Query("DELETE FROM safety_events WHERE tripId = :id")
    protected abstract suspend fun deleteEventsOf(id: Long)

    @Query("DELETE FROM trip_samples WHERE tripId = :id")
    protected abstract suspend fun deleteSamplesOf(id: Long)

    /** Rewrites an existing trip and everything under it atomically. Used by autosave and the final save. */
    @Transaction
    open suspend fun replaceTrip(
        trip: TripEntity,
        events: List<EventEntity>,
        samples: List<SampleEntity>,
        labels: List<LabelSpanEntity>,
    ): Long {
        updateTrip(trip)
        deleteEventsOf(trip.id)
        deleteSamplesOf(trip.id)
        deleteLabelsOf(trip.id)
        insertLabels(labels.map { it.copy(tripId = trip.id) })
        insertEvents(events.map { it.copy(tripId = trip.id) })
        insertSamples(samples.map { it.copy(tripId = trip.id) })
        return trip.id
    }

    /** Trip and its events are written atomically, so a trip never exists half-saved. */
    @Transaction
    open suspend fun insertTripWithEvents(
        trip: TripEntity,
        events: List<EventEntity>,
        samples: List<SampleEntity>,
        labels: List<LabelSpanEntity>,
    ): Long {
        val id = insertTrip(trip)
        insertLabels(labels.map { it.copy(tripId = id) })
        insertEvents(events.map { it.copy(tripId = id) })
        insertSamples(samples.map { it.copy(tripId = id) })
        return id
    }

    @Query("SELECT * FROM trips ORDER BY startTimeMillis DESC")
    abstract fun observeTrips(): Flow<List<TripEntity>>

    @Query("SELECT * FROM trips WHERE id = :id")
    abstract fun observeTrip(id: Long): Flow<TripEntity?>

    @Query("SELECT * FROM safety_events WHERE tripId = :id ORDER BY timeMillis ASC")
    abstract fun observeEvents(id: Long): Flow<List<EventEntity>>

    @Query("SELECT * FROM trips ORDER BY startTimeMillis ASC")
    abstract suspend fun getAllTrips(): List<TripEntity>

    @Query("SELECT * FROM safety_events ORDER BY tripId ASC, timeMillis ASC")
    abstract suspend fun getAllEvents(): List<EventEntity>

    @Query("SELECT * FROM trip_samples WHERE tripId = :id ORDER BY offsetSec ASC")
    abstract fun observeSamples(id: Long): Flow<List<SampleEntity>>

    @Query("SELECT * FROM label_spans WHERE tripId = :id ORDER BY startMs ASC")
    abstract fun observeLabels(id: Long): Flow<List<LabelSpanEntity>>

    @Query("SELECT COALESCE(SUM(durationSec), 0) FROM trips")
    abstract fun observeTotalDurationSec(): Flow<Long>

    @Query("SELECT COALESCE(SUM(totalAlerts), 0) FROM trips")
    abstract fun observeTotalAlerts(): Flow<Int>

    @Query("DELETE FROM trips WHERE id = :id")
    abstract suspend fun deleteTrip(id: Long)

    @Query("DELETE FROM trips")
    abstract suspend fun deleteAllTrips()
}
