package dev.kevin.kevboulon.domain.usecase

import dev.kevin.kevboulon.domain.campaign.Daily
import dev.kevin.kevboulon.domain.model.GameSettings
import dev.kevin.kevboulon.domain.model.Progress
import dev.kevin.kevboulon.domain.repository.Calendar
import dev.kevin.kevboulon.domain.repository.ProgressRepository
import dev.kevin.kevboulon.domain.session.SavedRun
import kotlinx.coroutines.flow.StateFlow

class ObserveProgressUseCase(
    private val repository: ProgressRepository,
) {
    operator fun invoke(): StateFlow<Progress> = repository.progress
}

/** Garde la partie en cours du niveau de la route (`null` pour l'effacer). */
class SaveRunUseCase(
    private val repository: ProgressRepository,
) {
    operator fun invoke(run: SavedRun?): Boolean = repository.update { it.copy(run = run?.takeIf { r -> r.moves.isNotEmpty() }) }
}

/** Garde la partie en cours du départ du jour. */
class SaveDailyRunUseCase(
    private val repository: ProgressRepository,
) {
    operator fun invoke(
        day: Long,
        run: SavedRun?,
    ): Boolean =
        repository.update {
            it.copy(daily = it.daily.copy(runDay = day, run = run?.takeIf { r -> r.moves.isNotEmpty() }))
        }
}

/** Victoire sur le niveau [level] de la route : étoiles enregistrées, niveau suivant ouvert. */
class RecordWinUseCase(
    private val repository: ProgressRepository,
) {
    operator fun invoke(
        level: Int,
        stars: Int,
    ): Boolean =
        repository.update { p ->
            if (level != p.level) p else p.copy(level = p.level + 1, stars = p.stars + stars.coerceIn(1, MAX_STARS), run = null)
        }

    private companion object {
        const val MAX_STARS = 3
    }
}

/** Victoire sur le départ du jour : la série avance (une fois par jour). */
class RecordDailyWinUseCase(
    private val repository: ProgressRepository,
) {
    operator fun invoke(day: Long): Boolean =
        repository.update { p ->
            val d = p.daily
            val streak = Daily.nextStreak(day, d.lastWin, d.streak)
            p.copy(daily = d.copy(run = null, runDay = day, lastWin = day, streak = streak, bestStreak = maxOf(d.bestStreak, streak)))
        }
}

class UpdateSettingsUseCase(
    private val repository: ProgressRepository,
) {
    operator fun invoke(transform: (GameSettings) -> GameSettings): Boolean =
        repository.update { it.copy(settings = transform(it.settings)) }
}

class ResetProgressUseCase(
    private val repository: ProgressRepository,
) {
    /** Efface la progression mais garde les réglages. */
    operator fun invoke() {
        val settings = repository.progress.value.settings
        repository.reset()
        repository.update { it.copy(settings = settings) }
    }
}

class TodayUseCase(
    private val calendar: Calendar,
) {
    operator fun invoke(): Long = calendar.today()
}
