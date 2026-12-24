package com.example.mindfulguard

import android.app.Application
import com.example.mindfulguard.data.SettingsRepository

class MindfulGuardApplication : Application() {
    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(this)
    }
}
