package com.alaka_ala.flora.ui.viewmodel.theme

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.alaka_ala.flora.FloraApplication
import com.alaka_ala.flora.ui.common.theme.ThemeConfig
import com.alaka_ala.flora.ui.common.theme.toProfileAppearance
import com.alaka_ala.flora.ui.common.theme.toThemeConfig
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ThemeViewModel(app: Application) : AndroidViewModel(app) {

    private val appearanceRepository =
        (app as FloraApplication).profileEnvironment.appearanceRepository

    val config: StateFlow<ThemeConfig> = appearanceRepository.observeAppearance()
        .map { it.toThemeConfig() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeConfig())

    fun setConfig(config: ThemeConfig) {
        viewModelScope.launch {
            appearanceRepository.updateAppearance(config.toProfileAppearance())
        }
    }
}
