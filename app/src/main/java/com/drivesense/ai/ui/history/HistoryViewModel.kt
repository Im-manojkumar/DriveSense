package com.drivesense.ai.ui.history

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.drivesense.ai.DriveSenseApp
import com.drivesense.ai.data.export.CsvExporter
import com.drivesense.ai.domain.model.TripSummary
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HistoryViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = (app as DriveSenseApp).tripRepository

    /** Null while the first database read is in flight, so the screen can avoid flashing "no trips". */
    val trips: StateFlow<List<TripSummary>?> = repository.trips
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** All saved trips and events as CSV text. */
    suspend fun exportCsv(): String = CsvExporter.build(repository.exportAll())

    fun delete(id: Long) {
        viewModelScope.launch { repository.delete(id) }
    }

    fun clearAll() {
        viewModelScope.launch { repository.clearAll() }
    }
}
