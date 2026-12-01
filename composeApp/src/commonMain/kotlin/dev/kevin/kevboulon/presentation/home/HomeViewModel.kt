package dev.kevin.kevboulon.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.kevin.kevboulon.domain.campaign.Campaign
import dev.kevin.kevboulon.domain.campaign.Daily
import dev.kevin.kevboulon.domain.model.Progress
import dev.kevin.kevboulon.domain.usecase.ObserveProgressUseCase
import dev.kevin.kevboulon.domain.usecase.TodayUseCase
import dev.kevin.kevboulon.game.GameMode
import dev.kevin.kevboulon.presentation.AppConfig
import dev.kevin.kevboulon.presentation.navigation.AppNavigator
import dev.kevin.kevboulon.presentation.navigation.Route
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class HomeUiState(
    /** Prochain niveau de la route. */
    val level: Int = 1,
    /** Atelier (0..5) de ce niveau. */
    val stage: Int = 0,
    /** Une partie est en cours sur ce niveau. */
    val inProgress: Boolean = false,
    val stars: Int = 0,
    /** Niveaux restants avant le prochain coffre. */
    val toChest: Int = Campaign.STAGE,
    /** L’atelier du jour s’ouvre une fois les règles apprises. */
    val dailyOpen: Boolean = false,
    val dailyDone: Boolean = false,
    val streak: Int = 0,
    val version: String = "",
)

sealed interface HomeEvent {
    data object PlayClicked : HomeEvent

    data object DailyClicked : HomeEvent

    data object AlbumClicked : HomeEvent

    data object SettingsClicked : HomeEvent
}

class HomeViewModel(
    observeProgress: ObserveProgressUseCase,
    private val today: TodayUseCase,
    private val navigator: AppNavigator,
    private val config: AppConfig,
) : ViewModel() {
    private val progress = observeProgress()

    val state: StateFlow<HomeUiState> =
        progress
            .map(::toUiState)
            .stateIn(viewModelScope, SharingStarted.Eagerly, toUiState(progress.value))

    fun onEvent(event: HomeEvent) {
        when (event) {
            HomeEvent.PlayClicked -> navigator.open(Route.Game(GameMode.Route(progress.value.level)))
            HomeEvent.DailyClicked -> if (state.value.dailyOpen) navigator.open(Route.Game(GameMode.Daily(today())))
            HomeEvent.AlbumClicked -> navigator.open(Route.Album)
            HomeEvent.SettingsClicked -> navigator.open(Route.Settings)
        }
    }

    private fun toUiState(p: Progress): HomeUiState {
        val day = today()
        return HomeUiState(
            level = p.level,
            stage = Campaign.stage(p.level),
            inProgress = p.run != null,
            stars = p.totalStars,
            toChest = Campaign.toNextChest(p.won),
            dailyOpen = p.level > DAILY_FROM,
            dailyDone = p.daily.lastWin == day,
            streak = Daily.liveStreak(day, p.daily.lastWin, p.daily.streak),
            version = config.version,
        )
    }

    companion object {
        /** L’atelier du jour s’ouvre après ce niveau. */
        const val DAILY_FROM = 5
    }
}
