package dev.kevin.kevboulon.game

import dev.kevin.kevboulon.domain.usecase.ObserveProgressUseCase
import dev.kevin.kevboulon.domain.usecase.RecordDailyWinUseCase
import dev.kevin.kevboulon.domain.usecase.RecordWinUseCase
import dev.kevin.kevboulon.domain.usecase.SaveDailyRunUseCase
import dev.kevin.kevboulon.domain.usecase.SaveRunUseCase
import dev.kevin.kevboulon.scene.Cue
import dev.kevin.kevboulon.scene.CueKind
import dev.kevin.kevboulon.scene.Timing
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Ce dont une partie a besoin, fourni par l'appli. */
class GameDeps(
    val observeProgress: ObserveProgressUseCase,
    val saveRun: SaveRunUseCase,
    val saveDailyRun: SaveDailyRunUseCase,
    val recordWin: RecordWinUseCase,
    val recordDailyWin: RecordDailyWinUseCase,
    val feedback: BoardFeedback,
    val timing: Timing,
    /** Horloge monotone en millisecondes, partagée avec l'écran qui dessine la scène. */
    val clock: () -> Long,
    /** Fil de calcul : génération des niveaux, solveur (indices, impasses). Jamais le fil principal. */
    val worker: CoroutineDispatcher,
)

/** Les sons au rythme de la scène, et l'issue (victoire, échec) présentée une fois les animations finies. */
internal class Outcome(
    private val deps: GameDeps,
    private val scope: CoroutineScope,
) {
    private var pending: Job? = null
    private val sounds = ArrayList<Job>()

    fun cues(cues: List<Cue>) {
        if (cues.isEmpty()) return
        sounds.removeAll { !it.isActive }
        sounds +=
            scope.launch {
                for (cue in cues) {
                    delay((cue.at - deps.clock()).coerceIn(0, MAX_CUE_DELAY))
                    when (cue.kind) {
                        CueKind.UNSCREW -> deps.feedback.unscrew()
                        CueKind.SCREW -> deps.feedback.screw()
                        CueKind.SWING -> deps.feedback.swing()
                        CueKind.FALL -> deps.feedback.fall(cue.step)
                    }
                }
            }
    }

    /** Lance [show] à l'instant [at] (fin des animations du dernier coup). */
    fun present(
        at: Long,
        show: () -> Unit,
    ) {
        pending?.cancel()
        pending =
            scope.launch {
                delay((at - deps.clock()).coerceAtLeast(0))
                show()
            }
    }

    /** Annulation ou reprise : l'issue prévue et les sons encore à venir sont oubliés. */
    fun cancel() {
        pending?.cancel()
        sounds.forEach { it.cancel() }
        sounds.clear()
    }

    private companion object {
        const val MAX_CUE_DELAY = 5_000L
    }
}
