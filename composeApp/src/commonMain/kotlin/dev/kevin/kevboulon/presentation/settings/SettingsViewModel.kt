package dev.kevin.kevboulon.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.kevin.kevboulon.domain.model.Progress
import dev.kevin.kevboulon.domain.usecase.ObserveProgressUseCase
import dev.kevin.kevboulon.domain.usecase.ResetProgressUseCase
import dev.kevin.kevboulon.domain.usecase.UpdateSettingsUseCase
import dev.kevin.kevboulon.presentation.AppConfig
import dev.kevin.kevboulon.presentation.navigation.AppNavigator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class SettingsUiState(
    val music: Float = 0f,
    val sfx: Float = 0f,
    val haptics: Boolean = true,
    /** Premier appui sur « Effacer » fait : le second confirme. */
    val isResetArmed: Boolean = false,
    val version: String = "",
)

sealed interface SettingsEvent {
    data class MusicChanged(
        val value: Float,
    ) : SettingsEvent

    data class SfxChanged(
        val value: Float,
    ) : SettingsEvent

    data object HapticsToggled : SettingsEvent

    data object ResetClicked : SettingsEvent

    data object BackClicked : SettingsEvent
}

class SettingsViewModel(
    observeProgress: ObserveProgressUseCase,
    private val updateSettings: UpdateSettingsUseCase,
    private val resetProgress: ResetProgressUseCase,
    private val navigator: AppNavigator,
    private val config: AppConfig,
) : ViewModel() {
    private val armed = MutableStateFlow(false)
    private val progress = observeProgress()

    val state: StateFlow<SettingsUiState> =
        combine(progress, armed, ::toUiState)
            .stateIn(viewModelScope, SharingStarted.Eagerly, toUiState(progress.value, false))

    fun onEvent(event: SettingsEvent) {
        when (event) {
            is SettingsEvent.MusicChanged -> updateSettings { it.copy(music = event.value.toDouble().coerceIn(0.0, 1.0)) }
            is SettingsEvent.SfxChanged -> updateSettings { it.copy(sfx = event.value.toDouble().coerceIn(0.0, 1.0)) }
            SettingsEvent.HapticsToggled -> updateSettings { it.copy(haptics = !it.haptics) }
            SettingsEvent.ResetClicked ->
                if (armed.value) {
                    resetProgress()
                    armed.value = false
                } else {
                    armed.value = true
                }
            SettingsEvent.BackClicked -> navigator.back()
        }
    }

    private fun toUiState(
        p: Progress,
        isArmed: Boolean,
    ) = SettingsUiState(p.settings.music.toFloat(), p.settings.sfx.toFloat(), p.settings.haptics, isArmed, config.version)
}
