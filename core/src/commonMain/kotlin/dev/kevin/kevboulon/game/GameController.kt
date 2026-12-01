package dev.kevin.kevboulon.game

import dev.kevin.kevboulon.domain.campaign.Campaign
import dev.kevin.kevboulon.domain.campaign.Daily
import dev.kevin.kevboulon.domain.campaign.Feature
import dev.kevin.kevboulon.domain.campaign.Lesson
import dev.kevin.kevboulon.domain.model.Level
import dev.kevin.kevboulon.domain.model.LossReason
import dev.kevin.kevboulon.domain.model.MoveResult
import dev.kevin.kevboulon.domain.model.Status
import dev.kevin.kevboulon.domain.session.GameSession
import dev.kevin.kevboulon.domain.session.Hint
import dev.kevin.kevboulon.domain.session.SavedRun
import dev.kevin.kevboulon.domain.solver.Solver
import dev.kevin.kevboulon.domain.solver.Verdict
import dev.kevin.kevboulon.domain.usecase.ObserveProgressUseCase
import dev.kevin.kevboulon.domain.usecase.RecordDailyWinUseCase
import dev.kevin.kevboulon.domain.usecase.RecordWinUseCase
import dev.kevin.kevboulon.domain.usecase.SaveDailyRunUseCase
import dev.kevin.kevboulon.domain.usecase.SaveRunUseCase
import dev.kevin.kevboulon.scene.BoardScene
import dev.kevin.kevboulon.scene.Cue
import dev.kevin.kevboulon.scene.CueKind
import dev.kevin.kevboulon.scene.Timing
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    /** Fil de calcul du solveur (indices, impasses). */
    val solver: CoroutineDispatcher,
)

/**
 * Le déroulé d'une partie, en Kotlin pur : il applique les touchers aux règles, programme la scène
 * animée et les sons, sauvegarde à chaque coup, signale les impasses et présente victoire ou échec
 * une fois les animations finies.
 */
class GameController(
    val mode: GameMode,
    private val deps: GameDeps,
    private val scope: CoroutineScope,
) {
    val level: Level
    private val session: GameSession
    val scene: BoardScene
    private val mutable: MutableStateFlow<GameUiState>
    private var blockedStamp = 0
    private var outcome: Job? = null
    private var analysis: Job? = null

    val state: StateFlow<GameUiState>

    init {
        val progress = deps.observeProgress().value
        val saved: SavedRun?
        when (mode) {
            is GameMode.Route -> {
                level = Campaign.level(mode.number)
                saved = progress.run.takeIf { mode.number == progress.level }
            }
            is GameMode.Daily -> {
                level = Daily.level(mode.day)
                saved = progress.daily.run.takeIf { progress.daily.runDay == mode.day }
            }
        }
        session = GameSession(level, saved ?: SavedRun())
        scene = BoardScene(level, deps.timing).also { it.reset(session.state) }
        mutable = MutableStateFlow(snapshot(GameUiState(mode, session.state)))
        state = mutable.asStateFlow()
        if (session.state.status == Status.LOST) mutable.update { it.copy(overlay = lostOverlay()) }
        analyse()
    }

    fun onEvent(event: GameEvent) {
        when (event) {
            is GameEvent.BusTapped -> tap(event.busId)
            GameEvent.UndoClicked -> undo()
            GameEvent.HintClicked -> hint()
            GameEvent.RestartClicked -> restart()
            GameEvent.PauseClicked -> if (state.value.overlay == Overlay.None) mutable.update { it.copy(overlay = Overlay.Pause) }
            GameEvent.ResumeClicked -> if (state.value.overlay == Overlay.Pause) mutable.update { it.copy(overlay = Overlay.None) }
            GameEvent.HintDismissed -> mutable.update { it.copy(hint = null) }
            GameEvent.NextClicked, GameEvent.HomeClicked -> Unit
        }
    }

    private fun tap(busId: Int) {
        if (state.value.overlay != Overlay.None) return
        when (val result = session.tap(busId)) {
            is MoveResult.Moved -> {
                play(scene.apply(result.events, deps.clock()))
                save()
                mutable.update { snapshot(it).copy(hint = null, blocked = null, deadEnd = false) }
                when (result.state.status) {
                    Status.WON -> won()
                    Status.LOST -> lost()
                    Status.PLAYING -> analyse()
                }
            }
            is MoveResult.Blocked -> {
                scene.bump(busId, deps.clock())
                deps.feedback.blocked()
                mutable.update { it.copy(blocked = BlockedTap(busId, result.by, ++blockedStamp)) }
            }
            MoveResult.Ignored -> Unit
        }
    }

    private fun undo() {
        if (!session.undo()) return
        outcome?.cancel()
        scene.reset(session.state)
        deps.feedback.undo()
        save()
        mutable.update { snapshot(it).copy(overlay = Overlay.None, hint = null, blocked = null, deadEnd = false) }
        analyse()
    }

    private fun restart() {
        outcome?.cancel()
        session.restart()
        scene.reset(session.state)
        save()
        mutable.update { snapshot(it).copy(overlay = Overlay.None, hint = null, blocked = null, deadEnd = false) }
        analyse()
    }

    private fun hint() {
        if (state.value.overlay != Overlay.None || session.state.status != Status.PLAYING) return
        deps.feedback.hint()
        session.useHint()
        save()
        val current = session.state
        scope.launch {
            val hint = withContext(deps.solver) { GameSession.hintFor(current) }
            if (session.state !== current) return@launch
            mutable.update { it.copy(hint = hint, deadEnd = it.deadEnd || hint == Hint.Undo) }
        }
    }

    /** Cherche en arrière-plan si la position reste gagnable, et quel minibus montrer pendant le tutoriel. */
    private fun analyse() {
        analysis?.cancel()
        if (session.state.status != Status.PLAYING) return
        val current = session.state
        val teaching = lesson() != null && lesson() != Lesson.UNDO
        analysis =
            scope.launch {
                val solution = withContext(deps.solver) { Solver.solve(current, ANALYSIS_BUDGET) }
                if (session.state !== current) return@launch
                mutable.update {
                    it.copy(
                        deadEnd = solution.verdict == Verdict.DEAD,
                        pointAt = if (teaching) solution.moves.firstOrNull() else null,
                    )
                }
            }
    }

    private fun won() {
        val stars = session.stars()
        val overlay =
            when (mode) {
                is GameMode.Route -> {
                    deps.recordWin(mode.number, stars)
                    val onRoute = mode.number <= Campaign.LEVELS
                    Overlay.Won(
                        stars = stars,
                        title = (mode.number * TITLE_STEP + stars) % VICTORY_TITLES,
                        toChest = if (onRoute) Campaign.toNextChest(mode.number) % Campaign.STAGE else 0,
                        chest = if (onRoute && mode.number % Campaign.STAGE == 0) mode.number / Campaign.STAGE - 1 else -1,
                        unlocks = Campaign.unlockedAt(mode.number + 1),
                        streak = 0,
                    )
                }
                is GameMode.Daily -> {
                    deps.recordDailyWin(mode.day)
                    val streak =
                        deps
                            .observeProgress()
                            .value.daily.streak
                    Overlay.Won(stars, ((mode.day % VICTORY_TITLES).toInt() + stars) % VICTORY_TITLES, 0, -1, null, streak)
                }
            }
        conclude(overlay) { deps.feedback.win() }
    }

    private fun lost() = conclude(lostOverlay()) { deps.feedback.lose() }

    private fun lostOverlay(): Overlay = Overlay.Lost(session.state.loss ?: LossReason.QUAY_FULL)

    /** Présente l'issue une fois les animations du dernier coup terminées. */
    private fun conclude(
        overlay: Overlay,
        cue: () -> Unit,
    ) {
        outcome?.cancel()
        outcome =
            scope.launch {
                delay((scene.settleAt - deps.clock()).coerceAtLeast(0))
                cue()
                mutable.update { it.copy(overlay = overlay) }
            }
    }

    private fun play(cues: List<Cue>) {
        if (cues.isEmpty()) return
        scope.launch {
            for (cue in cues) {
                delay((cue.at - deps.clock()).coerceAtLeast(0).coerceAtMost(MAX_CUE_DELAY))
                when (cue.kind) {
                    CueKind.EXIT -> deps.feedback.exit()
                    CueKind.HOP -> deps.feedback.hop(cue.step)
                    CueKind.DEPART -> deps.feedback.depart()
                }
            }
        }
    }

    private fun save() {
        val run = session.snapshot().takeIf { session.state.status != Status.WON }
        when (mode) {
            is GameMode.Route -> deps.saveRun(run)
            is GameMode.Daily -> deps.saveDailyRun(mode.day, run)
        }
    }

    private fun lesson(): Lesson? = (mode as? GameMode.Route)?.let { Campaign.lesson(it.number) }

    private fun upcoming(): Feature? {
        val number = (mode as? GameMode.Route)?.number ?: return null
        return Feature.entries.firstOrNull { it.level > number }
    }

    private fun snapshot(previous: GameUiState): GameUiState =
        previous.copy(
            game = session.state,
            canUndo = session.canUndo,
            lesson = lesson(),
            upcoming = upcoming(),
            pointAt = null,
        )

    companion object {
        /** Nombre de titres de victoire différents. */
        const val VICTORY_TITLES = 8
        private const val TITLE_STEP = 3
        private const val ANALYSIS_BUDGET = 20_000
        private const val MAX_CUE_DELAY = 5_000L
    }
}
