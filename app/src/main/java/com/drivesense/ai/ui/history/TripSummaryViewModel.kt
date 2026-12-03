package com.drivesense.ai.ui.history

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.drivesense.ai.DriveSenseApp
import com.drivesense.ai.domain.model.TripDetail
import com.drivesense.ai.navigation.Routes
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TripSummaryViewModel(app: Application, handle: SavedStateHandle) : AndroidViewModel(app) {
    private val repository = (app as DriveSenseApp).tripRepository
    private val tripId: Long = handle.get<Long>(Routes.TRIP_ARG) ?: -1L

    val trip: StateFlow<TripDetail?> = (if (tripId >= 0) repository.trip(tripId) else flowOf(null))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun delete(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.delete(tripId)
            onDone()
        }
    }
}
