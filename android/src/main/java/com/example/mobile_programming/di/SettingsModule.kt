package com.example.mobile_programming.di

import com.example.mobile_programming.data.local.GameSettings
import com.example.mobile_programming.presentation.settings.SettingsViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val settingsModule = module {
    single { GameSettings(androidContext()) }
    viewModel { SettingsViewModel(get()) }
}
