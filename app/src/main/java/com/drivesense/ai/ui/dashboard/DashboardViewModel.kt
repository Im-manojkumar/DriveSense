package com.drivesense.ai.ui.dashboard

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.drivesense.ai.DriveSenseApp
import com.drivesense.ai.utils.formatDateTime
import com.drivesense.ai.utils.formatDuration
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** Most recent saved trip, shown on the dashboard. */
data class TripSnapshot(val id: Long, val dateLabel: String, val durationLabel: String, val warnings: Int, val avgRisk: Int)

data class DashboardUiState(
    val totalMonitoringSeconds: Long = 0,
    val totalWarnings: Int = 0,
    val lastTrip: TripSnapshot? = null,
)

/** Totals and the latest trip come straight from the local database. */
class DashboardViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = (app as DriveSenseApp).tripRepository

    val state: StateFlow<DashboardUiState> = combine(
        repository.totalDurationSec,
        repository.totalAlerts,
        repository.trips,
    ) { duration, alerts, trips ->
        DashboardUiState(
            totalMonitoringSeconds = duration,
            totalWarnings = alerts,
            lastTrip = trips.firstOrNull()?.let {
                TripSnapshot(it.id, formatDateTime(it.startTimeMillis), formatDuration(it.durationSec), it.totalAlerts, it.averageRisk)
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardUiState())
}
