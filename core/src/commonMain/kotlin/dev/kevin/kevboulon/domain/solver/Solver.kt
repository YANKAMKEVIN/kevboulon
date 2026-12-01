package dev.kevin.kevboulon.domain.solver

import dev.kevin.kevboulon.domain.model.GameState
import dev.kevin.kevboulon.domain.model.Move
import dev.kevin.kevboulon.domain.model.Pose
import dev.kevin.kevboulon.domain.model.Status
import dev.kevin.kevboulon.domain.rules.Rules

enum class Verdict { WINNABLE, DEAD, UNKNOWN }

/** Résultat d'une recherche : verdict, et le plus court chemin vers la victoire s'il existe. */
data class Solution(
    val verdict: Verdict,
    val moves: List<Move> = emptyList(),
    val nodes: Int = 0,
)

/** Clé d'une position : les boulons et la pose des planches suffisent (tassées si possible). */
internal data class Key(
    val bolts: Long,
    val packed: Long,
    val poses: List<Pose?>?,
)

internal fun GameState.key(): Key {
    val packed = level.index.pack(infos)
    val bolts = canonicalBolts()
    return if (packed != null) Key(bolts, packed, null) else Key(bolts, 0L, poses)
}

/** Les boulons rangés hors d'atteinte des planches ne comptent que par leur nombre. */
private fun GameState.canonicalBolts(): Long {
    val relevant = Rules.relevant(this)
    val idle = level.index.all and relevant.inv()
    var count = (bolts and idle).countOneBits()
    var canonical = bolts and relevant
    var rest = idle
    while (count > 0) {
        val low = rest and -rest
        canonical = canonical or low
        rest = rest xor low
        count--
    }
    return canonical
}

/**
 * Solveur en largeur : il trouve le plus court chemin vers la victoire (les boulons se déplacent dans
 * les deux sens, une recherche en profondeur tournerait en rond). Sert à vérifier les niveaux, à
 * signaler une impasse dès qu'elle se crée et à donner un indice qui s'explique.
 */
object Solver {
    const val DEFAULT_BUDGET = 40_000

    fun solve(
        state: GameState,
        budget: Int = DEFAULT_BUDGET,
    ): Solution {
        if (state.status == Status.WON) return Solution(Verdict.WINNABLE)
        if (state.status == Status.LOST) return Solution(Verdict.DEAD)
        val parents = HashMap<Key, Pair<Key, Move>?>()
        parents[state.key()] = null
        var frontier = listOf(state)
        var nodes = 0
        while (frontier.isNotEmpty()) {
            val next = ArrayList<GameState>()
            for (current in frontier) {
                if (++nodes > budget) return Solution(Verdict.UNKNOWN, nodes = nodes)
                val from = current.key()
                for (move in Rules.searchMoves(current)) {
                    val child = Rules.advance(current, move)
                    val key = child.key()
                    if (key in parents) continue
                    parents[key] = from to move
                    if (child.status == Status.WON) return Solution(Verdict.WINNABLE, path(parents, key), nodes)
                    if (child.status == Status.PLAYING) next += child
                }
            }
            frontier = next
        }
        return Solution(Verdict.DEAD, nodes = nodes)
    }

    private fun path(
        parents: Map<Key, Pair<Key, Move>?>,
        end: Key,
    ): List<Move> {
        val moves = ArrayList<Move>()
        var key = end
        while (true) {
            val (parent, move) = parents[key] ?: break
            moves += move
            key = parent
        }
        return moves.reversed()
    }
}
