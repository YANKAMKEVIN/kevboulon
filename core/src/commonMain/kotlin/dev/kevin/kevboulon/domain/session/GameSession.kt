package dev.kevin.kevboulon.domain.session

import dev.kevin.kevboulon.domain.model.GameState
import dev.kevin.kevboulon.domain.model.Level
import dev.kevin.kevboulon.domain.model.Move
import dev.kevin.kevboulon.domain.model.MoveEvent
import dev.kevin.kevboulon.domain.model.MoveResult
import dev.kevin.kevboulon.domain.model.Status
import dev.kevin.kevboulon.domain.rules.Rules
import dev.kevin.kevboulon.domain.solver.Solver
import dev.kevin.kevboulon.domain.solver.Verdict

/** Pourquoi l'indice propose ce coup. */
enum class HintReason {
    /** C'est le dernier boulon de la planche : elle tombe. */
    DROP,

    /** La planche ne tiendra plus qu'à un boulon : elle pivote et dégage la place. */
    SWING,

    /** Le coup range le boulon là où il ne gêne pas la suite. */
    ROOM,
}

/** Un indice qui s'explique. */
sealed interface Hint {
    data class Play(
        val move: Move,
        val reason: HintReason,
        /** Planche concernée (qui tombe ou qui pivote), s'il y en a une. */
        val plank: Int?,
    ) : Hint

    /** La partie n'est plus gagnable : il faut revenir en arrière. */
    data object Undo : Hint

    /** Recherche trop longue : pas d'indice sûr. */
    data object None : Hint
}

/** Partie en cours, telle qu'on la sauvegarde : les coups joués et l'aide utilisée. */
data class SavedRun(
    val moves: List<Move> = emptyList(),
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
    private val played = ArrayList<Move>()

    var state: GameState = Rules.initial(level)
        private set

    var undos: Int = saved.undos
        private set

    var hints: Int = saved.hints
        private set

    val moves: List<Move> get() = played.toList()

    val canUndo: Boolean get() = history.isNotEmpty() && state.status != Status.WON

    init {
        // Une sauvegarde abîmée s'arrête au premier coup impossible : la partie reste jouable.
        for (move in saved.moves) {
            if (play(move) !is MoveResult.Moved) break
        }
    }

    fun play(move: Move): MoveResult {
        val result = Rules.move(state, move)
        if (result is MoveResult.Moved) {
            history += state
            played += move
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

    /** Compte un indice demandé (il coûte une étoile). */
    fun useHint() {
        hints++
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
            if (state.status != Status.PLAYING) return Hint.None
            val solution = Solver.solve(state, budget)
            return when (solution.verdict) {
                Verdict.DEAD -> Hint.Undo
                Verdict.UNKNOWN -> Hint.None
                Verdict.WINNABLE -> solution.moves.firstOrNull()?.let { explain(state, it) } ?: Hint.None
            }
        }

        /** Dit ce que fait le coup : la raison est lue dans ses conséquences. */
        fun explain(
            state: GameState,
            move: Move,
        ): Hint {
            val events = (Rules.move(state, move) as? MoveResult.Moved)?.events.orEmpty()
            val fell = events.filterIsInstance<MoveEvent.Fell>().firstOrNull()
            val swung = events.filterIsInstance<MoveEvent.Swung>().firstOrNull()
            return when {
                fell != null -> Hint.Play(move, HintReason.DROP, fell.plank)
                swung != null -> Hint.Play(move, HintReason.SWING, swung.plank)
                else -> Hint.Play(move, HintReason.ROOM, null)
            }
        }
    }
}
