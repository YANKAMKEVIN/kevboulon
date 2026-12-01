package dev.kevin.kevboulon.domain.session

import dev.kevin.kevboulon.domain.model.Blocker
import dev.kevin.kevboulon.domain.model.Dest
import dev.kevin.kevboulon.domain.model.GameState
import dev.kevin.kevboulon.domain.model.Level
import dev.kevin.kevboulon.domain.model.MoveResult
import dev.kevin.kevboulon.domain.model.Status
import dev.kevin.kevboulon.domain.rules.Rules
import dev.kevin.kevboulon.domain.solver.Solver
import dev.kevin.kevboulon.domain.solver.Verdict

/** Pourquoi l'indice propose ce minibus. */
enum class HintReason {
    /** Le voyageur en tête de file l'attend. */
    BOARD_NOW,

    /** Il barre la route du minibus que la file attend. */
    FREES,

    /** Il prépare la suite sans encombrer le quai. */
    PREPARE,
}

/** Un indice qui s'explique. */
sealed interface Hint {
    data class Play(
        val busId: Int,
        val reason: HintReason,
        /** Destination attendue par la tête de file. */
        val wanted: Dest,
    ) : Hint

    /** La partie n'est plus gagnable : il faut revenir en arrière. */
    data object Undo : Hint

    /** Recherche trop longue : pas d'indice sûr. */
    data object None : Hint
}

/** Partie en cours, telle qu'on la sauvegarde : les coups joués et l'aide utilisée. */
data class SavedRun(
    val moves: List<Int> = emptyList(),
    val undos: Int = 0,
    val hints: Int = 0,
)

/**
 * Une partie sur un niveau : état courant, historique pour annuler (gratuit et illimité, même après
 * un échec), indices et décompte de l'aide utilisée pour les étoiles.
 */
class GameSession(
    val level: Level,
    saved: SavedRun = SavedRun(),
) {
    private val history = ArrayList<GameState>()
    private val played = ArrayList<Int>()

    var state: GameState = Rules.initial(level)
        private set

    var undos: Int = saved.undos
        private set

    var hints: Int = saved.hints
        private set

    val moves: List<Int> get() = played.toList()

    val canUndo: Boolean get() = history.isNotEmpty() && state.status != Status.WON

    init {
        // Une sauvegarde abîmée s'arrête au premier coup impossible : la partie reste jouable.
        for (id in saved.moves) {
            if (tap(id) !is MoveResult.Moved) break
        }
    }

    fun tap(busId: Int): MoveResult {
        val result = Rules.tap(state, busId)
        if (result is MoveResult.Moved) {
            history += state
            played += busId
            state = result.state
        }
        return result
    }

    fun undo(): Boolean {
        if (!canUndo) return false
        state = history.removeAt(history.lastIndex)
        played.removeAt(played.lastIndex)
        undos++
        return true
    }

    fun restart() {
        history.clear()
        played.clear()
        state = Rules.initial(level)
        undos = 0
        hints = 0
    }

    fun snapshot(): SavedRun = SavedRun(moves, undos, hints)

    /** Vrai si la position actuelle ne peut plus être gagnée (`null` si la recherche n'a pas conclu). */
    fun isDeadEnd(budget: Int = Solver.DEFAULT_BUDGET): Boolean? =
        when (Solver.solve(state, budget).verdict) {
            Verdict.DEAD -> true
            Verdict.WINNABLE -> false
            Verdict.UNKNOWN -> null
        }

    /** Compte un indice demandé (il coûte une étoile). */
    fun useHint() {
        hints++
    }

    /** Demande un indice sur la position actuelle. */
    fun hint(budget: Int = Solver.DEFAULT_BUDGET): Hint {
        if (state.status != Status.PLAYING) return Hint.None
        useHint()
        return hintFor(state, budget)
    }

    /** Étoiles d'une victoire : 3 sans aucune aide, 2 sans indice, 1 sinon. */
    fun stars(): Int =
        when {
            hints == 0 && undos == 0 -> 3
            hints == 0 -> 2
            else -> 1
        }

    companion object {
        /** Indice pour la position [state] : calcul pur, utilisable hors du fil principal. */
        fun hintFor(
            state: GameState,
            budget: Int = Solver.DEFAULT_BUDGET,
        ): Hint {
            val solution = Solver.solve(state, budget)
            return when (solution.verdict) {
                Verdict.DEAD -> Hint.Undo
                Verdict.UNKNOWN -> Hint.None
                Verdict.WINNABLE -> solution.moves.firstOrNull()?.let { explain(state, it) } ?: Hint.None
            }
        }

        private fun explain(
            state: GameState,
            busId: Int,
        ): Hint {
            val level = state.level
            val wanted = level.queue[state.served]
            val frees = level.buses.any { state.inYard(it.id) && it.dest == wanted && Rules.blocker(state, it.id) == Blocker.ByBus(busId) }
            val reason =
                when {
                    level.buses[busId].dest == wanted -> HintReason.BOARD_NOW
                    frees -> HintReason.FREES
                    else -> HintReason.PREPARE
                }
            return Hint.Play(busId, reason, wanted)
        }
    }
}
