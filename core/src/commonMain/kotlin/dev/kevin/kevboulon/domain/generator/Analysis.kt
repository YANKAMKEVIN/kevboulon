package dev.kevin.kevboulon.domain.generator

import dev.kevin.kevboulon.domain.model.GameState
import dev.kevin.kevboulon.domain.model.Level
import dev.kevin.kevboulon.domain.model.Status
import dev.kevin.kevboulon.domain.rules.Rules
import dev.kevin.kevboulon.domain.solver.Key
import dev.kevin.kevboulon.domain.solver.Verdict
import dev.kevin.kevboulon.domain.solver.key

/**
 * Mesure d'un niveau, sur toutes les positions qu'on peut atteindre : coups de la plus courte victoire,
 * part des positions sans issue (plus elle est forte, plus une erreur coûte) et pièges du premier coup.
 */
data class Analysis(
    val verdict: Verdict,
    val minMoves: Int = 0,
    val states: Int = 0,
    /** Part des positions atteignables d'où l'on ne peut plus gagner. */
    val deadShare: Double = 0.0,
    /** Premiers coups qui mènent droit à une impasse. */
    val traps: Int = 0,
)

object Analyzer {
    const val DEFAULT_BUDGET = 30_000

    fun analyse(
        level: Level,
        budget: Int = DEFAULT_BUDGET,
    ): Analysis {
        val start = Rules.initial(level)
        if (start.status != Status.PLAYING) return Analysis(if (start.status == Status.WON) Verdict.WINNABLE else Verdict.DEAD)
        val graph = explore(start, budget) ?: return Analysis(Verdict.UNKNOWN, states = budget)
        val alive = graph.alive()
        val wins = graph.depth.indices.filter { graph.won[it] }
        if (wins.isEmpty()) return Analysis(Verdict.DEAD, states = graph.size)
        val playing = graph.depth.indices.count { !graph.won[it] }
        val dead = graph.depth.indices.count { !alive[it] }
        return Analysis(
            verdict = Verdict.WINNABLE,
            minMoves = wins.minOf { graph.depth[it] },
            states = graph.size,
            deadShare = dead.toDouble() / playing,
            traps = graph.children[0].count { !alive[it] },
        )
    }

    private class Graph {
        val ids = HashMap<Key, Int>()
        val depth = ArrayList<Int>()
        val won = ArrayList<Boolean>()
        val children = ArrayList<IntArray>()
        val size: Int get() = depth.size

        fun add(
            state: GameState,
            d: Int,
        ): Int {
            val id = depth.size
            ids[state.key()] = id
            depth += d
            won += state.status == Status.WON
            children += IntArray(0)
            return id
        }

        /** Positions d'où une victoire reste atteignable (remontée depuis les victoires). */
        fun alive(): BooleanArray {
            val parents = Array(size) { ArrayList<Int>() }
            children.forEachIndexed { from, list -> list.forEach { parents[it] += from } }
            val alive = BooleanArray(size) { won[it] }
            val queue = ArrayDeque(won.indices.filter { won[it] })
            while (queue.isNotEmpty()) {
                val id = queue.removeFirst()
                parents[id].forEach { p ->
                    if (!alive[p]) {
                        alive[p] = true
                        queue += p
                    }
                }
            }
            return alive
        }
    }

    private fun explore(
        start: GameState,
        budget: Int,
    ): Graph? {
        val graph = Graph()
        val states = ArrayList<GameState>()
        graph.add(start, 0)
        states += start
        var i = 0
        while (i < states.size) {
            val state = states[i]
            if (state.status == Status.PLAYING) {
                val kids =
                    Rules.searchMoves(state).map { move ->
                        val child = Rules.advance(state, move)
                        graph.ids[child.key()] ?: run {
                            if (graph.size >= budget) return null
                            states += child
                            graph.add(child, graph.depth[i] + 1)
                        }
                    }
                graph.children[i] = kids.distinct().toIntArray()
            }
            i++
        }
        return graph
    }
}
