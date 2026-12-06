package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.TacticalAudioEngine
import com.example.data.SettingsRepository
import com.example.model.CombatScenario
import com.example.model.PlayerSettings
import com.example.model.ScreenRoute
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class StrikeZoneViewModel(application: Application) : AndroidViewModel(application) {
    private val settingsRepo = SettingsRepository(application)
    val audioEngine = TacticalAudioEngine()

    val settings: StateFlow<PlayerSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PlayerSettings())

    private val _currentRoute = MutableStateFlow(ScreenRoute.LOBBY)
    val currentRoute: StateFlow<ScreenRoute> = _currentRoute.asStateFlow()

    private val _selectedScenario = MutableStateFlow(CombatScenario.WAVE_SURVIVAL)
    val selectedScenario: StateFlow<CombatScenario> = _selectedScenario.asStateFlow()

    fun selectScenario(scenario: CombatScenario) {
        _selectedScenario.value = scenario
    }

    fun deploy3dArena() {
        _currentRoute.value = ScreenRoute.ARENA_3D
    }

    fun deployTopDown() {
        _currentRoute.value = ScreenRoute.TOPDOWN_BLITZ
    }

    fun returnToLobby() {
        _currentRoute.value = ScreenRoute.LOBBY
    }

    fun updateSensitivity(value: Float) {
        viewModelScope.launch { settingsRepo.updateSensitivity(value) }
    }

    fun updateShowFps(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateShowFps(enabled) }
    }

    fun updateSoundEnabled(enabled: Boolean) {
        audioEngine.enabled = enabled
        viewModelScope.launch { settingsRepo.updateSoundEnabled(enabled) }
    }

    fun updateAutoSprint(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateAutoSprint(enabled) }
    }

    fun record3dScore(score: Int) {
        viewModelScope.launch { settingsRepo.record3dScore(score) }
    }

    fun recordTopDownScore(score: Int) {
        viewModelScope.launch { settingsRepo.recordTopDownScore(score) }
    }
}
