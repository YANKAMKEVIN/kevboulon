package dev.kevin.kevboulon.outils

import dev.kevin.kevboulon.domain.campaign.Campaign
import dev.kevin.kevboulon.domain.generator.Difficulty
import dev.kevin.kevboulon.domain.generator.GenParams
import dev.kevin.kevboulon.domain.generator.LevelGenerator
import dev.kevin.kevboulon.domain.rules.Rules
import dev.kevin.kevboulon.domain.solver.Solver
import dev.kevin.kevboulon.domain.solver.Verdict
import kotlin.test.Test

/**
 * Outil de conception : choisit la graine de chaque niveau généré de la route pour suivre la courbe
 * de difficulté (taux de réussite d'un joueur qui joue au hasard). À lancer avec `KEV_GRAINES=1`,
 * puis recopier la table dans `Campaign.SEEDS`.
 */
class ChoisirGraines {
    @Test
    fun `choisit les graines de la route`() {
        if (System.getenv("KEV_GRAINES") == null) return
        val seeds = LongArray(Campaign.LEVELS)
        for (number in FIRST_GENERATED..Campaign.LEVELS) {
            val target = target(number)
            val params = Campaign.params(number)
            val span = number * SEED_SPAN until number * SEED_SPAN + SEED_SPAN
            val chosen = span.firstOrNull { seed -> rate(params, seed)?.let { it >= target * LOW && it <= target * HIGH } == true } ?: -1L
            val rate = if (chosen >= 0) rate(params, chosen) ?: 0.0 else 0.0
            check(chosen >= 0) { "Aucune graine pour le niveau $number (cible $target)" }
            seeds[number - 1] = chosen
            println("niveau $number : graine $chosen, réussite au hasard ${"%.3f".format(rate)} (cible ${"%.3f".format(target)})")
        }
        println(seeds.toList().chunked(PER_LINE).joinToString(",\n") { it.joinToString(", ") })
    }

    /** Taux de réussite au hasard du niveau de graine [seed], ou `null` s'il ne convient pas (trop peu emmêlé, ingagnable). */
    private fun rate(
        params: GenParams,
        seed: Long,
    ): Double? {
        val level = runCatching { LevelGenerator.generate(params, seed) }.getOrNull()
        val fits = level != null && LevelGenerator.layers(level) >= params.minLayers
        return level
            ?.takeIf { fits && Solver.solve(Rules.initial(it)).verdict == Verdict.WINNABLE }
            ?.let { Difficulty.randomWinRate(it, PLAYOUTS, RATE_SEED) }
    }

    private companion object {
        const val FIRST_GENERATED = 5
        const val SEED_SPAN = 1000L
        const val PLAYOUTS = 400
        const val RATE_SEED = 7L
        const val LOW = 0.7
        const val HIGH = 1.3
        const val PER_LINE = 10

        /** Taux de réussite au hasard visé : il baisse de gare en gare, chute sur les niveaux corsés, remonte juste après. */
        val STAGE_RATES = listOf(0.95 to 0.6, 0.6 to 0.35, 0.4 to 0.2, 0.25 to 0.1, 0.15 to 0.05, 0.08 to 0.02)

        fun target(number: Int): Double {
            val (high, low) = STAGE_RATES[Campaign.stage(number)]
            val step = (number - 1) % Campaign.STAGE
            return when {
                Campaign.isHard(number) -> low * 0.6
                step == Campaign.STAGE / 2 -> high
                else -> high + (low - high) * step / (Campaign.STAGE - 1)
            }
        }
    }
}
