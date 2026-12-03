package com.drivesense.ai.ui.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.drivesense.ai.DriveSenseApp
import com.drivesense.ai.data.preferences.UserPreferences
import kotlinx.coroutines.flow.first

class SplashViewModel(private val preferences: UserPreferences) : ViewModel() {

    suspend fun isOnboardingCompleted(): Boolean = preferences.onboardingCompleted.first()

    companion object {
        val Factory = viewModelFactory {
            initializer { SplashViewModel((this[APPLICATION_KEY] as DriveSenseApp).preferences) }
        }
    }
}
