package com.drivesense.ai

import android.app.Application
import com.drivesense.ai.data.database.DriveSenseDatabase
import com.drivesense.ai.data.preferences.UserPreferences
import com.drivesense.ai.data.repository.TripRepository

class DriveSenseApp : Application() {
    val preferences: UserPreferences by lazy { UserPreferences(this) }
    private val database: DriveSenseDatabase by lazy { DriveSenseDatabase.create(this) }
    val tripRepository: TripRepository by lazy { TripRepository(database.tripDao()) }
}
