package com.gyan.agentx.features.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gyan.agentx.core.util.EventLogger
import com.gyan.agentx.data.repository.SettingsRepository
import com.gyan.agentx.domain.model.AppSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** App-level state shared by every screen: settings snapshot + logging helpers. */
@HiltViewModel
class MainViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val eventLogger: EventLogger
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    fun setOnboardingDone(done: Boolean) {
        viewModelScope.launch {
            settingsRepository.setOnboardingDone(done)
            eventLogger.log("Onboarding completed")
        }
    }

    fun continueAsGuest(name: String = "") {
        viewModelScope.launch {
            if (name.isNotBlank()) settingsRepository.setUserName(name)
            settingsRepository.setGuestMode(true)
            eventLogger.log("Continued as guest")
        }
    }

    fun setThemeMode(mode: String) {
        viewModelScope.launch {
            settingsRepository.setThemeMode(mode)
            eventLogger.log("Theme changed", mode)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setNotificationsEnabled(enabled)
            eventLogger.log("Notifications toggled", if (enabled) "on" else "off")
        }
    }

    fun logEvent(action: String, detail: String = "") {
        eventLogger.log(action, detail)
    }
}
