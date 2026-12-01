package dev.kevin.kevboulon.outils

import dev.kevin.kevboulon.domain.campaign.Campaign
import dev.kevin.kevboulon.domain.campaign.LevelCode
import dev.kevin.kevboulon.domain.generator.Analyzer
import dev.kevin.kevboulon.domain.generator.LevelGenerator
import kotlin.test.Test

/**
 * Outil de conception : génère les niveaux 4 à 60 de la route avec leurs paramètres et leurs graines,
 * affiche leur mesure (coups, part d'impasses, pièges du premier coup) et leur code, à recopier dans
 * `CampaignLevels.FROZEN`. À lancer avec `KEV_FIGER=1`.
 */
class FigerNiveaux {
    @Test
    fun `fige les niveaux de la route`() {
        if (System.getenv("KEV_FIGER") == null) return
        val codes = ArrayList<String>()
        val first = System.getenv("KEV_FIGER_DE")?.toInt() ?: FIRST
        val last = System.getenv("KEV_FIGER_A")?.toInt() ?: Campaign.LEVELS
        for (number in first..last) {
            val level = LevelGenerator.generate(Campaign.params(number), Campaign.seed(number))
            val a = Analyzer.analyse(level, LevelGenerator.MAX_STATES)
            println(
                "niveau $number : ${a.minMoves} coups, impasses ${"%.2f".format(a.deadShare)}, " +
                    "pièges ${a.traps}, positions ${a.states}",
            )
            codes += LevelCode.encode(level)
        }
        println(codes.joinToString(",\n") { "            \"$it\"" })
    }

    private companion object {
        const val FIRST = 4
    }
}
