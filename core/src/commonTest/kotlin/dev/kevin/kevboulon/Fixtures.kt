package dev.kevin.kevboulon

import dev.kevin.kevboulon.domain.model.Cell
import dev.kevin.kevboulon.domain.model.GameState
import dev.kevin.kevboulon.domain.model.Level
import dev.kevin.kevboulon.domain.model.Move
import dev.kevin.kevboulon.domain.model.MoveResult
import dev.kevin.kevboulon.domain.model.Pattern
import dev.kevin.kevboulon.domain.model.Plank
import dev.kevin.kevboulon.domain.model.Progress
import dev.kevin.kevboulon.domain.model.Status
import dev.kevin.kevboulon.domain.repository.ProgressRepository
import dev.kevin.kevboulon.domain.rules.Rules
import dev.kevin.kevboulon.domain.solver.Solver
import dev.kevin.kevboulon.domain.solver.Verdict
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Progression en mémoire pour les tests ; [fail] simule un stockage plein. */
class FakeProgressRepository(
    start: Progress = Progress(),
    var fail: Boolean = false,
) : ProgressRepository {
    private val state = MutableStateFlow(start)
    override val progress: StateFlow<Progress> = state

    override fun update(transform: (Progress) -> Progress): Boolean {
        state.value = transform(state.value).let { it.copy(writes = it.writes + 1) }
        return !fail
    }

    override fun reset() {
        state.value = Progress()
    }
}

fun plank(
    id: Int,
    from: Cell,
    to: Cell,
    holes: List<Int>,
    pattern: Pattern = Pattern.entries[id % Pattern.entries.size],
) = Plank(id, from, to, holes, pattern)

/**
 * Une planche horizontale percée aux deux bouts et au milieu, tenue par trois boulons ; deux trous libres.
 * Trous : 0 (0,1) 1 (1,1) 2 (2,1) 3 (3,3) 4 (0,4).
 */
val BALANCE =
    Level(
        4,
        5,
        listOf(Cell(0, 1), Cell(1, 1), Cell(2, 1), Cell(3, 3), Cell(0, 4)),
        listOf(plank(0, Cell(0, 1), Cell(2, 1), listOf(0, 1, 2))),
        setOf(0, 1, 2),
    )

/**
 * Deux planches : la 0 (verticale) tenue en (1,0) et (1,2), la 1 (horizontale, au-dessus) en (0,2) et (2,2),
 * qui cache le boulon (1,2). Un trou libre en (3,4).
 * Trous : 0 (1,0) 1 (0,2) 2 (1,2) 3 (2,2) 4 (3,4).
 */
val STACK =
    Level(
        4,
        5,
        listOf(Cell(1, 0), Cell(0, 2), Cell(1, 2), Cell(2, 2), Cell(3, 4)),
        listOf(plank(0, Cell(1, 0), Cell(1, 2), listOf(0, 2)), plank(1, Cell(0, 2), Cell(2, 2), listOf(0, 2))),
        setOf(0, 1, 2, 3),
    )

fun GameState.play(vararg moves: Pair<Int, Int>): GameState =
    moves.fold(this) { s, (from, to) -> (Rules.move(s, Move(from, to)) as MoveResult.Moved).state }

/** La planche en équilibre avec un seul trou libre : chaque coup la laisse coincée, le niveau est perdu d'avance. */
val DEADLOCK = BALANCE.copy(holes = BALANCE.holes.take(4))

/** Suite de coups (au plus [depth]) dont le dernier laisse la partie en cours mais ingagnable. */
fun deadPath(
    state: GameState,
    depth: Int,
): List<Move>? {
    if (depth == 0) return null
    for (move in Rules.moves(state)) {
        val next = (Rules.move(state, move) as MoveResult.Moved).state
        if (next.status != Status.PLAYING) continue
        if (Solver.solve(next).verdict == Verdict.DEAD) return listOf(move)
        deadPath(next, depth - 1)?.let { return listOf(move) + it }
    }
    return null
}
