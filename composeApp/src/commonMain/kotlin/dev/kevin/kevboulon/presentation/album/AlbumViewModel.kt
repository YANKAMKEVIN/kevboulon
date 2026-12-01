package dev.kevin.kevboulon.presentation.album

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.kevin.kevboulon.domain.campaign.Campaign
import dev.kevin.kevboulon.domain.model.Progress
import dev.kevin.kevboulon.domain.usecase.ObserveProgressUseCase
import dev.kevin.kevboulon.presentation.navigation.AppNavigator
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Un atelier du carnet de route. */
data class StageCard(
    val index: Int,
    /** Niveaux gagnés dans cet atelier (0..10). */
    val won: Int,
    val stars: Int,
    /** Tampon obtenu : les dix niveaux sont gagnés. */
    val stamped: Boolean,
    /** Atelier en cours. */
    val current: Boolean,
)

data class AlbumUiState(
    val stages: List<StageCard> = emptyList(),
    val stars: Int = 0,
    val bestStreak: Int = 0,
    /** Niveaux gagnés au-delà de la route. */
    val beyond: Int = 0,
)

class AlbumViewModel(
    observeProgress: ObserveProgressUseCase,
    private val navigator: AppNavigator,
) : ViewModel() {
    private val progress = observeProgress()

    val state: StateFlow<AlbumUiState> =
        progress
            .map(::toUiState)
            .stateIn(viewModelScope, SharingStarted.Eagerly, toUiState(progress.value))

    fun onBack() = navigator.back()

    private fun toUiState(p: Progress): AlbumUiState {
        val stages =
            (0 until Campaign.STAGES).map { i ->
                val from = i * Campaign.STAGE
                val won = (p.won - from).coerceIn(0, Campaign.STAGE)
                StageCard(
                    index = i,
                    won = won,
                    stars =
                        p.stars
                            .drop(from)
                            .take(Campaign.STAGE)
                            .sum(),
                    stamped = won == Campaign.STAGE,
                    current = Campaign.stage(p.level) == i && p.level <= Campaign.LEVELS,
                )
            }
        return AlbumUiState(stages, p.totalStars, p.daily.bestStreak, (p.won - Campaign.LEVELS).coerceAtLeast(0))
    }
}
