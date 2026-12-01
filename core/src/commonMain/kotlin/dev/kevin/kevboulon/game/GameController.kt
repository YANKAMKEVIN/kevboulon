package dev.kevin.kevboulon.game

import dev.kevin.kevboulon.domain.campaign.Campaign
import dev.kevin.kevboulon.domain.campaign.Daily
import dev.kevin.kevboulon.domain.campaign.Feature
import dev.kevin.kevboulon.domain.campaign.Lesson
import dev.kevin.kevboulon.domain.model.Level
import dev.kevin.kevboulon.domain.model.Move
import dev.kevin.kevboulon.domain.model.MoveResult
import dev.kevin.kevboulon.domain.model.Refusal
import dev.kevin.kevboulon.domain.model.Status
import dev.kevin.kevboulon.domain.rules.Rules
import dev.kevin.kevboulon.domain.session.GameSession
import dev.kevin.kevboulon.domain.session.Hint
import dev.kevin.kevboulon.domain.session.SavedRun
import dev.kevin.kevboulon.domain.solver.Solver
import dev.kevin.kevboulon.domain.solver.Verdict
import dev.kevin.kevboulon.scene.BoardScene
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Le déroulé d'une partie, en Kotlin pur : il prépare le niveau hors du fil principal, applique les
 * touchers aux règles, programme la scène animée et les sons, sauvegarde à chaque coup, signale les
 * impasses et présente victoire ou échec une fois les animations finies. [state] vaut `null` tant que
 * le niveau se prépare.
 */
class GameController(
    val mode: GameMode,
    private val deps: GameDeps,
    private val scope: CoroutineScope,
) {
    private val mutable = MutableStateFlow<GameUiState?>(null)
    private var session: GameSession? = null
    private val outcome = Outcome(deps, scope)
    private var blockedStamp = 0
    private var analysis: Job? = null

    /** Premier coup de la solution, montré pendant le tutoriel. */
    private var guide: Move? = null

    /** Coups de la plus courte victoire depuis le départ (0 si la recherche n'a pas abouti). */
    private var par = 0

    val state: StateFlow<GameUiState?> = mutable.asStateFlow()

    var scene: BoardScene? = null
        private set

    init {
        scope.launch {
            val (level, shortest) =
                withContext(deps.worker) {
                    val level = levelFor(mode)
                    level to Solver.solve(Rules.initial(level), ANALYSIS_BUDGET).moves.size
                }
            par = shortest
            start(level)
        }
    }

    private fun start(level: Level) {
        val progress = deps.observeProgress().value
        val saved =
            when (mode) {
                is GameMode.Route -> progress.run.takeIf { mode.number == progress.level }
                is GameMode.Daily -> progress.daily.run.takeIf { progress.daily.runDay == mode.day }
            }
        val game = GameSession(level, saved ?: SavedRun())
        session = game
        scene = BoardScene(level, deps.timing).also { it.reset(game.state) }
        mutable.value = snapshot(GameUiState(mode, game.state))
        if (game.state.status == Status.LOST) update { it.copy(overlay = Overlay.Lost) }
        analyse()
    }

    fun onEvent(event: GameEvent) {
        val ui = mutable.value ?: return
        when (event) {
            is GameEvent.HoleTapped -> if (ui.overlay == Overlay.None) tapHole(event.hole)
            is GameEvent.BoltPicked -> if (ui.overlay == Overlay.None && ui.selected != event.hole) tapHole(event.hole)
            GameEvent.SelectionCleared -> update { snapshot(it.copy(selected = null, targets = emptyList(), preview = null)) }
            GameEvent.UndoClicked -> undo()
            GameEvent.HintClicked -> hint()
            GameEvent.RestartClicked -> restart()
            GameEvent.PauseClicked -> if (ui.overlay == Overlay.None) update { it.copy(overlay = Overlay.Pause) }
            GameEvent.ResumeClicked -> if (ui.overlay == Overlay.Pause) update { it.copy(overlay = Overlay.None) }
            GameEvent.HintDismissed -> update { it.copy(hint = null) }
            GameEvent.NextClicked, GameEvent.HomeClicked -> Unit
        }
    }

    /** Un trou touché : prendre le boulon qui y est, ou y poser celui qu'on tient. */
    private fun tapHole(hole: Int) {
        val game = session ?: return
        val ui = mutable.value ?: return
        val state = game.state
        if (state.status != Status.PLAYING || hole !in state.level.holes.indices) return
        val selected = ui.selected
        when {
            state.hasBolt(hole) && selected == hole -> onEvent(GameEvent.SelectionCleared)
            state.hasBolt(hole) -> pick(hole)
            selected == null -> refuse(hole, Refusal.EMPTY, null)
            else -> play(Move(selected, hole))
        }
    }

    private fun pick(hole: Int) {
        val state = session?.state ?: return
        Rules.hider(state, hole)?.let { return refuse(hole, Refusal.HIDDEN, it) }
        if (!Rules.holds(state, hole)) return refuse(hole, Refusal.PARKED, null)
        deps.feedback.pick()
        update {
            snapshot(
                it.copy(selected = hole, targets = Rules.targets(state, hole), preview = Rules.preview(state, hole), blocked = null),
            )
        }
    }

    private fun refuse(
        hole: Int,
        reason: Refusal,
        plank: Int?,
    ) {
        scene?.bump(hole, deps.clock())
        deps.feedback.blocked()
        update { it.copy(blocked = BlockedTap(hole, reason, plank, ++blockedStamp)) }
    }

    private fun play(move: Move) {
        val game = session ?: return
        when (val result = game.play(move)) {
            is MoveResult.Moved -> {
                outcome.cues(scene?.apply(result.events, deps.clock()).orEmpty())
                save()
                update { snapshot(it.cleared()) }
                when (result.state.status) {
                    Status.WON -> won()
                    Status.LOST -> lost()
                    Status.PLAYING -> analyse()
                }
            }
            is MoveResult.Refused -> refuse(result.hole, result.reason, result.plank)
            MoveResult.Ignored -> Unit
        }
    }

    private fun undo() {
        val game = session ?: return
        if (!game.undo()) return
        outcome.cancel()
        scene?.reset(game.state)
        deps.feedback.undo()
        save()
        update { snapshot(it.cleared()).copy(overlay = Overlay.None) }
        analyse()
    }

    private fun restart() {
        val game = session ?: return
        outcome.cancel()
        game.restart()
        scene?.reset(game.state)
        save()
        update { snapshot(it.cleared()).copy(overlay = Overlay.None) }
        analyse()
    }

    private fun hint() {
        val game = session ?: return
        if (mutable.value?.overlay != Overlay.None || game.state.status != Status.PLAYING) return
        deps.feedback.hint()
        game.useHint()
        save()
        val current = game.state
        scope.launch {
            val hint = withContext(deps.worker) { GameSession.hintFor(current) }
            if (game.state !== current) return@launch
            update { it.copy(hint = hint, deadEnd = it.deadEnd || hint == Hint.Undo) }
        }
    }

    /** Cherche en arrière-plan si la position reste gagnable, et quel coup montrer pendant le tutoriel. */
    private fun analyse() {
        analysis?.cancel()
        val game = session ?: return
        guide = null
        if (game.state.status != Status.PLAYING) return
        val current = game.state
        val teaching = lesson() != null && lesson() != Lesson.UNDO
        analysis =
            scope.launch {
                val solution = withContext(deps.worker) { Solver.solve(current, ANALYSIS_BUDGET) }
                if (game.state !== current) return@launch
                guide = if (teaching) solution.moves.firstOrNull() else null
                update { snapshot(it).copy(deadEnd = solution.verdict == Verdict.DEAD) }
            }
    }

    private fun won() {
        val game = session ?: return
        val stars = game.stars()
        val moves = game.moves.size
        val overlay =
            when (mode) {
                is GameMode.Route -> {
                    deps.recordWin(mode.number, stars)
                    val onRoute = mode.number <= Campaign.LEVELS
                    Overlay.Won(
                        stars = stars,
                        title = (mode.number * TITLE_STEP + stars) % VICTORY_TITLES,
                        moves = moves,
                        par = par,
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
                    Overlay.Won(stars, ((mode.day % VICTORY_TITLES).toInt() + stars) % VICTORY_TITLES, moves, par, 0, -1, null, streak)
                }
            }
        present(overlay) { deps.feedback.win() }
    }

    private fun lost() = present(Overlay.Lost) { deps.feedback.lose() }

    private fun present(
        overlay: Overlay,
        cue: () -> Unit,
    ) = outcome.present(scene?.settleAt ?: 0L) {
        cue()
        update { it.copy(overlay = overlay) }
    }

    private fun save() {
        val game = session ?: return
        val run = game.snapshot().takeIf { game.state.status != Status.WON }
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

    private fun update(transform: (GameUiState) -> GameUiState) = mutable.update { it?.let(transform) }

    /** Après un coup : plus de boulon en main, plus d'indice ni de refus affiché. */
    private fun GameUiState.cleared(): GameUiState =
        copy(hint = null, blocked = null, deadEnd = false, selected = null, targets = emptyList(), preview = null)

    /** Recopie l'état de la partie ; la main du tutoriel montre le boulon à prendre, puis le trou où le poser. */
    private fun snapshot(previous: GameUiState): GameUiState {
        val game = session ?: return previous
        val move = guide
        return previous.copy(
            game = game.state,
            canUndo = game.canUndo,
            moves = game.moves.size,
            lesson = lesson(),
            upcoming = upcoming(),
            pointAt = move?.let { if (previous.selected == it.from) it.to else it.from },
        )
    }

    companion object {
        /** Nombre de titres de victoire différents. */
        const val VICTORY_TITLES = 8
        private const val TITLE_STEP = 3
        private const val ANALYSIS_BUDGET = 20_000

        /** Le niveau d'une partie (généré au-delà de la route et pour l'atelier du jour). */
        fun levelFor(mode: GameMode): Level =
            when (mode) {
                is GameMode.Route -> Campaign.level(mode.number)
                is GameMode.Daily -> Daily.level(mode.day)
            }
    }
}
