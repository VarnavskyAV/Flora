package com.alaka_ala.flora.ui.theme

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ThemeViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = ThemePrefs(app)

    val config: StateFlow<ThemeConfig> = prefs.config
        .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeConfig())

    fun setConfig(config: ThemeConfig) {
        viewModelScope.launch { prefs.setConfig(config) }
    }
}