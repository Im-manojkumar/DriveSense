package com.drivesense.ai.data.repository

import com.drivesense.ai.data.database.EventEntity
import com.drivesense.ai.data.database.LabelSpanEntity
import com.drivesense.ai.data.database.SampleEntity
import com.drivesense.ai.data.database.TripDao
import com.drivesense.ai.data.database.TripEntity
import com.drivesense.ai.domain.model.FinishedTrip
import com.drivesense.ai.domain.model.LabelSpan
import com.drivesense.ai.domain.model.ValidationLabel
import com.drivesense.ai.domain.model.RiskLevel
import com.drivesense.ai.domain.model.SafetyEvent
import com.drivesense.ai.domain.model.SafetyEventType
import com.drivesense.ai.domain.model.TripDetail
import com.drivesense.ai.domain.model.TripEvent
import com.drivesense.ai.domain.model.TripSample
import com.drivesense.ai.domain.model.TripSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class TripRepository(private val dao: TripDao) {

    val trips: Flow<List<TripSummary>> = dao.observeTrips().map { list -> list.map { it.toDomain() } }
    val totalDurationSec: Flow<Long> = dao.observeTotalDurationSec()
    val totalAlerts: Flow<Int> = dao.observeTotalAlerts()

    fun trip(id: Long): Flow<TripDetail?> =
        combine(dao.observeTrip(id), dao.observeEvents(id), dao.observeSamples(id), dao.observeLabels(id)) { trip, events, samples, labels ->
            trip?.let {
                TripDetail(
                    it.toDomain(),
                    events.map { e -> e.toDomain() },
                    samples.map { s -> TripSample(s.offsetSec, s.risk, s.perclos, s.blinks) },
                    labels.map { l ->
                        LabelSpan(
                            runCatching { ValidationLabel.valueOf(l.label) }.getOrDefault(ValidationLabel.NORMAL),
                            l.startMs,
                            l.endMs,
                        )
                    },
                )
            }
        }

    /** Saves a trip. With [existingId] the stored trip (an autosaved draft) is rewritten instead of added. */
    suspend fun save(trip: FinishedTrip, existingId: Long? = null): Long {
        val entity = TripEntity(
            startTimeMillis = trip.startTimeMillis,
            durationSec = trip.durationSec,
            averageRisk = trip.averageRisk,
            maxRisk = trip.maxRisk,
            drowsinessEvents = trip.events.count { it.event.type == SafetyEventType.DROWSINESS },
            yawningEvents = trip.events.count { it.event.type == SafetyEventType.YAWNING },
            distractionEvents = trip.events.count { it.event.type == SafetyEventType.DISTRACTION },
            totalAlerts = trip.totalAlerts,
        )
        val events = trip.events.map {
            EventEntity(
                tripId = 0, // assigned by the DAO transaction
                type = it.event.type.name,
                level = it.event.level.name,
                timeMillis = it.event.timeMillis,
                detail = it.event.detail,
                alerted = it.alerted,
            )
        }
        val samples = trip.samples.map {
            SampleEntity(tripId = 0, offsetSec = it.offsetSec, risk = it.risk, perclos = it.perclos, blinks = it.blinks)
        }
        val labels = trip.labels.map {
            LabelSpanEntity(tripId = 0, label = it.label.name, startMs = it.startMs, endMs = it.endMs)
        }
        return if (existingId != null) {
            dao.replaceTrip(entity.copy(id = existingId), events, samples, labels)
        } else {
            dao.insertTripWithEvents(entity, events, samples, labels)
        }
    }

    /** Every saved trip with its events, oldest first, for export. */
    suspend fun exportAll(): List<TripDetail> {
        val eventsByTrip = dao.getAllEvents().groupBy { it.tripId }
        return dao.getAllTrips().map { trip ->
            TripDetail(trip.toDomain(), (eventsByTrip[trip.id] ?: emptyList()).map { it.toDomain() })
        }
    }

    suspend fun delete(id: Long) = dao.deleteTrip(id)

    suspend fun clearAll() = dao.deleteAllTrips()

    private fun TripEntity.toDomain() = TripSummary(
        id, startTimeMillis, durationSec, averageRisk, maxRisk,
        drowsinessEvents, yawningEvents, distractionEvents, totalAlerts,
    )

    private fun EventEntity.toDomain() = TripEvent(
        SafetyEvent(
            type = runCatching { SafetyEventType.valueOf(type) }.getOrDefault(SafetyEventType.DISTRACTION),
            level = runCatching { RiskLevel.valueOf(level) }.getOrDefault(RiskLevel.ATTENTION),
            timeMillis = timeMillis,
            detail = detail,
        ),
        alerted,
    )
}
