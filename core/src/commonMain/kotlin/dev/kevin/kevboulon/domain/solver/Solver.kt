package dev.kevin.kevboulon.domain.solver

import dev.kevin.kevboulon.domain.model.GameState
import dev.kevin.kevboulon.domain.model.MoveResult
import dev.kevin.kevboulon.domain.model.Status
import dev.kevin.kevboulon.domain.rules.Rules

enum class Verdict { WINNABLE, DEAD, UNKNOWN }

/** Résultat d'une recherche : verdict, et la suite de minibus à sortir si la partie est gagnable. */
data class Solution(
    val verdict: Verdict,
    val moves: List<Int> = emptyList(),
    val nodes: Int = 0,
)

/**
 * Solveur : recherche en profondeur avec mémoire des impasses. Sert à vérifier les niveaux,
 * à signaler une impasse au joueur dès qu'elle se crée et à donner un indice qui s'explique.
 */
object Solver {
    const val DEFAULT_BUDGET = 60_000

    fun solve(
        state: GameState,
        budget: Int = DEFAULT_BUDGET,
    ): Solution {
        if (state.status == Status.WON) return Solution(Verdict.WINNABLE)
        if (state.status == Status.LOST) return Solution(Verdict.DEAD)
        val search = Search(budget)
        val path = ArrayList<Int>()
        val verdict = search.run(state, path)
        return Solution(verdict, if (verdict == Verdict.WINNABLE) path.reversed() else emptyList(), search.nodes)
    }

    private class Search(
        private val budget: Int,
    ) {
        private val dead = HashSet<Key>()
        var nodes = 0

        /** [path] reçoit les coups gagnants, du dernier au premier. */
        fun run(
            state: GameState,
            path: MutableList<Int>,
        ): Verdict {
            val key = keyOf(state)
            if (key in dead) return Verdict.DEAD
            if (++nodes > budget) return Verdict.UNKNOWN
            var unknown = false
            for (busId in ordered(state)) {
                val next = (Rules.tap(state, busId) as? MoveResult.Moved)?.state ?: continue
                val verdict =
                    when (next.status) {
                        Status.WON -> Verdict.WINNABLE
                        Status.LOST -> Verdict.DEAD
                        Status.PLAYING -> run(next, path)
                    }
                if (verdict == Verdict.WINNABLE) {
                    path += busId
                    return verdict
                }
                if (verdict == Verdict.UNKNOWN) unknown = true
            }
            if (unknown) return Verdict.UNKNOWN
            dead += key
            return Verdict.DEAD
        }

        /** Les minibus attendus par les prochains voyageurs d'abord : la recherche trouve vite. */
        private fun ordered(state: GameState): List<Int> {
            val level = state.level
            val soon = level.queue.subList(state.served, minOf(level.queue.size, state.served + LOOKAHEAD))
            return Rules.exitable(state).sortedBy { id ->
                val i = soon.indexOf(level.buses[id].dest)
                if (i < 0) LOOKAHEAD else i
            }
        }
    }

    private data class Key(
        val yard: Long,
        val quay: Long,
    )

    /** La position des minibus à quai ne change rien à l'issue : clé triée. */
    private fun keyOf(state: GameState): Key {
        var packed = 0L
        state.quay
            .filterNotNull()
            .map { (it.busId shl BOARD_BITS) or it.boarded }
            .sorted()
            .forEach { packed = packed * PACK_BASE + it + 1 }
        return Key(state.yard, packed)
    }

    private const val LOOKAHEAD = 8
    private const val BOARD_BITS = 3
    private const val PACK_BASE = 513L
}
