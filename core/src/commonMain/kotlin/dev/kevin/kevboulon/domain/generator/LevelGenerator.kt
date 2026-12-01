package dev.kevin.kevboulon.domain.generator

import dev.kevin.kevboulon.domain.model.Cell
import dev.kevin.kevboulon.domain.model.Level
import dev.kevin.kevboulon.domain.model.Pattern
import dev.kevin.kevboulon.domain.model.Plank
import dev.kevin.kevboulon.domain.rules.Rules
import dev.kevin.kevboulon.domain.solver.Solver
import dev.kevin.kevboulon.domain.solver.Verdict
import dev.kevin.kit.random.Mulberry32

/**
 * Paramètres d'un niveau généré. La difficulté se règle par la longueur de la plus courte victoire
 * ([minMoves]..[maxMoves]) et par la part de positions sans issue ([minDead]).
 */
data class GenParams(
    val width: Int,
    val height: Int,
    val planks: Int,
    val minLen: Int = 2,
    val maxLen: Int = 2,
    /** Trous vides et visibles au départ. */
    val free: Int = 1,
    /** Trous vides cachés sous les planches. */
    val hidden: Int = 0,
    /** Chance qu'une planche de longueur paire ait aussi un trou au milieu (elle tient alors en équilibre). */
    val middle: Double = 0.0,
    val minMoves: Int = 2,
    val maxMoves: Int = 99,
    val minDead: Double = 0.0,
    /** Positions comparées pour chaque planche : plus il y en a, plus elles se chevauchent. */
    val jam: Int = 3,
)

/**
 * Générateur reproductible (même graine, même niveau) : il empile des planches au hasard en gardant
 * l'atelier physiquement cohérent, puis ne retient qu'un niveau que l'analyse complète déclare gagnable
 * et dont la difficulté tombe dans la fourchette demandée (sinon le plus proche essayé).
 */
object LevelGenerator {
    const val TRIES = 160
    private const val PLACE_TRIES = 40
    private const val BOLT_CHANCE = 0.8

    /** Au-delà, le niveau est trop ouvert : on le jette (et le solveur garde toujours un verdict sûr). */
    const val MAX_STATES = 20_000

    fun generate(
        params: GenParams,
        seed: Long,
        tries: Int = TRIES,
    ): Level {
        require(params.planks in 1..Pattern.entries.size) { "Nombre de planches invalide" }
        require(params.minLen in 1..params.maxLen) { "Longueurs invalides" }
        val rng = Mulberry32(seed)
        var best: Level? = null
        var bestGap = Double.MAX_VALUE
        repeat(tries) {
            val level = build(params, rng) ?: return@repeat
            if (Rules.validate(level) != null) return@repeat
            // Tri rapide : la plus courte victoire d'abord, l'analyse complète seulement si elle peut servir.
            val quick = Solver.solve(Rules.initial(level), MAX_STATES)
            if (quick.verdict != Verdict.WINNABLE) return@repeat
            if (gap(Analysis(Verdict.WINNABLE, quick.moves.size, deadShare = 1.0), params) >= bestGap) return@repeat
            val analysis = Analyzer.analyse(level, MAX_STATES)
            if (analysis.verdict != Verdict.WINNABLE) return@repeat
            val gap = gap(analysis, params)
            if (gap == 0.0) return level
            if (gap < bestGap) {
                best = level
                bestGap = gap
            }
        }
        return best ?: error("Aucun niveau pour $params (graine $seed)")
    }

    /** Écart à la difficulté visée (0 : dans la cible). */
    fun gap(
        analysis: Analysis,
        params: GenParams,
    ): Double {
        val moves =
            when {
                analysis.minMoves < params.minMoves -> params.minMoves - analysis.minMoves
                analysis.minMoves > params.maxMoves -> analysis.minMoves - params.maxMoves
                else -> 0
            }
        return moves + (params.minDead - analysis.deadShare).coerceAtLeast(0.0) * DEAD_WEIGHT
    }

    private const val DEAD_WEIGHT = 10.0

    /** Un atelier au hasard : planches empilées, boulons, trous libres et trous cachés. */
    internal fun build(
        params: GenParams,
        rng: Mulberry32,
    ): Level? {
        val patterns = shuffled(Pattern.entries, rng)
        val planks = ArrayList<Plank>()
        val bolts = HashSet<Cell>()
        val holes = HashSet<Cell>()
        repeat(params.planks) { k ->
            val plank = place(k, patterns[k], params, planks, bolts, rng) ?: return null
            planks += plank
            val cells = plank.holes.map { plank.start.at(it) }
            holes += cells
            cells.forEach { if (rng.next() < BOLT_CHANCE) bolts += it }
            if (cells.count { it in bolts } < 2) bolts += cells
        }
        val spanned = planks.flatMap { p -> (0..p.length).map { p.start.at(it) } }.toSet()
        val grid = (0 until params.height).flatMap { y -> (0 until params.width).map { x -> Cell(x, y) } }
        val open = shuffled(grid.filter { it !in spanned && it !in holes }, rng)
        if (open.size < params.free) return null
        holes += open.take(params.free)
        holes += shuffled(spanned.filter { it !in holes }, rng).take(params.hidden)
        val ordered = holes.sortedWith(compareBy({ it.y }, { it.x }))
        return Level(params.width, params.height, ordered, planks, ordered.indices.filter { ordered[it] in bolts }.toSet())
    }

    /** Pose la planche [id] par-dessus les autres ; parmi [GenParams.jam] positions, celle qui cache le plus. */
    @Suppress("LongParameterList")
    private fun place(
        id: Int,
        pattern: Pattern,
        params: GenParams,
        below: List<Plank>,
        bolts: Set<Cell>,
        rng: Mulberry32,
    ): Plank? {
        var best: Plank? = null
        var bestScore = -1
        var found = 0
        var tries = 0
        while (found < params.jam && tries++ < PLACE_TRIES) {
            val plank = candidate(id, pattern, params, rng) ?: continue
            if (!fits(plank, below)) continue
            found++
            val cells = (0..plank.length).map { plank.start.at(it) }
            val score = cells.count { it in bolts } * 2 + below.count { other -> cells.any { crosses(other, it) } }
            if (score > bestScore) {
                best = plank
                bestScore = score
            }
        }
        return best
    }

    private fun candidate(
        id: Int,
        pattern: Pattern,
        params: GenParams,
        rng: Mulberry32,
    ): Plank? {
        val len = params.minLen + rng.nextInt(params.maxLen - params.minLen + 1)
        val horizontal = rng.next() < HORIZONTAL_CHANCE
        val maxX = params.width - 1 - if (horizontal) len else 0
        val maxY = params.height - 1 - if (horizontal) 0 else len
        if (maxX < 0 || maxY < 0) return null
        val from = Cell(rng.nextInt(maxX + 1), rng.nextInt(maxY + 1))
        val to = if (horizontal) Cell(from.x + len, from.y) else Cell(from.x, from.y + len)
        val middle = len % 2 == 0 && rng.next() < params.middle
        val holes = if (middle) listOf(0, len / 2, len) else listOf(0, len)
        return Plank(id, from, to, holes, pattern)
    }

    private const val HORIZONTAL_CHANCE = 0.6

    private fun crosses(
        plank: Plank,
        cell: Cell,
    ): Boolean = Rules.rankAt(plank, plank.start, cell) != null

    /**
     * Cohérence physique : les trous de la nouvelle planche ne tombent pas sur une planche du dessous
     * (sans trou à cet endroit), et deux planches ne se superposent jamais sur leur longueur.
     */
    private fun fits(
        plank: Plank,
        below: List<Plank>,
    ): Boolean {
        val holes = plank.holes.map { plank.start.at(it) }
        val cells = (0..plank.length).map { plank.start.at(it) }
        return below.none { other ->
            val blocked = holes.any { c -> Rules.rankAt(other, other.start, c)?.let { it !in other.holes } == true }
            val parallel = (other.start.dx == plank.start.dx) && cells.count { crosses(other, it) } >= 2
            blocked || parallel
        }
    }

    fun <T> shuffled(
        items: List<T>,
        rng: Mulberry32,
    ): List<T> {
        val list = items.toMutableList()
        for (i in list.lastIndex downTo 1) {
            val j = rng.nextInt(i + 1)
            val t = list[i]
            list[i] = list[j]
            list[j] = t
        }
        return list
    }
}
