package com.example.mobile_programming.presentation.settings

import androidx.lifecycle.ViewModel
import com.example.mobile_programming.data.local.GameSettings

class SettingsViewModel(private val settings: GameSettings) : ViewModel() {
    var roundDurationSeconds: Int
        get() = settings.roundDurationSeconds
        set(value) {
            settings.roundDurationSeconds = value
        }
}
