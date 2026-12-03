package com.drivesense.ai.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.drivesense.ai.DriveSenseApp
import com.drivesense.ai.data.preferences.UserPreferences
import kotlinx.coroutines.launch

class OnboardingViewModel(private val preferences: UserPreferences) : ViewModel() {

    /** Persists completion, then invokes [onDone] so navigation happens only after the write. */
    fun complete(onDone: () -> Unit) {
        viewModelScope.launch {
            preferences.setOnboardingCompleted(true)
            onDone()
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { OnboardingViewModel((this[APPLICATION_KEY] as DriveSenseApp).preferences) }
        }
    }
}
