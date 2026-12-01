package dev.kevin.kevboulon.domain.campaign

import dev.kevin.kevboulon.domain.generator.GenParams
import dev.kevin.kevboulon.domain.generator.LevelGenerator
import dev.kevin.kevboulon.domain.model.Level

/** Une nouveauté de l'atelier, annoncée à l'avance puis débloquée à son niveau. */
enum class Feature(
    val level: Int,
) {
    MIDDLE_HOLES(12),
    LONG_PLANKS(21),
    HIDDEN_HOLES(31),
}

/** Ce que le premier passage d'un niveau apprend au joueur (une règle à la fois, par l'action). */
enum class Lesson { MOVE, SWING, HIDDEN, UNDO }

/**
 * La route : 60 niveaux en 6 ateliers de 10. Les trois premiers sont faits main ; les suivants sont sortis
 * du générateur puis figés ([CampaignLevels]) pour suivre la courbe de difficulté : plus de planches, plus
 * de chevauchements, plus de trous au milieu, et une part croissante de positions sans issue. Après le niveau 60, la
 * route continue sans fin avec des niveaux générés : pas de mur.
 */
object Campaign {
    const val LEVELS = 60
    const val STAGE = 10
    const val STAGES = LEVELS / STAGE

    /** Niveau [number]. Au-delà de la route, il est généré : à appeler hors du fil principal. */
    fun level(number: Int): Level {
        require(number >= 1) { "Les niveaux commencent à 1" }
        if (number <= LEVELS) CampaignLevels.frozen(number)?.let { return it }
        return LevelGenerator.generate(params(number), seed(number), if (number > LEVELS) ENDLESS_TRIES else LevelGenerator.TRIES)
    }

    fun lesson(number: Int): Lesson? = Lesson.entries.getOrNull(number - 1)

    /** Atelier (0..5) du niveau ; au-delà de la route, le dernier. */
    fun stage(number: Int): Int = ((number - 1) / STAGE).coerceIn(0, STAGES - 1)

    /** Niveaux corsés : le 5e et le 10e de chaque atelier (sauf le 5e du tout premier, trop tôt). */
    fun isHard(number: Int): Boolean = number > STAGE / 2 && number % (STAGE / 2) == 0

    /** Nouveauté qui apparaît exactement à ce niveau. */
    fun unlockedAt(number: Int): Feature? = Feature.entries.firstOrNull { it.level == number }

    /** Niveaux qu'il reste à gagner avant le prochain coffre, une fois [won] niveaux gagnés (1..10). */
    fun toNextChest(won: Int): Int = STAGE - won % STAGE

    /** Coffres ouverts après [won] niveaux gagnés. */
    fun chests(won: Int): Int = (won / STAGE).coerceAtMost(STAGES)

    fun seed(number: Int): Long = SEED_BASE * number

    /** Paramètres du générateur : l'atelier grandit d'étape en étape, avec un répit après chaque niveau corsé. */
    fun params(number: Int): GenParams {
        if (number == TRAP_LEVEL) return TRAP
        // Au-delà de la route : les deux derniers ateliers en alternance, sans montée, pour générer vite.
        if (number > LEVELS) return STAGE_PARAMS[STAGES - 2 + number % 2]
        val stage = stage(number)
        val step = (number - 1) % STAGE
        val hard = isHard(number)
        val base = STAGE_PARAMS[stage]
        val grow = step / GROWTH
        return base.copy(
            planks = (base.planks + if (hard) 1 else 0).coerceAtMost(MAX_PLANKS),
            minMoves = base.minMoves + grow + if (hard) 2 else 0,
            maxMoves = base.maxMoves + grow + if (hard) 3 else 0,
            minDead = if (hard) base.minDead + HARD_DEAD else base.minDead,
            middle = if (hard && base.middle > 0) (base.middle + HARD_MIDDLE).coerceAtMost(1.0) else base.middle,
            jam = base.jam + if (hard) 2 else 0,
        )
    }

    private const val GROWTH = 3
    private const val TRAP_LEVEL = 4
    private const val ENDLESS_TRIES = 50
    private const val SEED_BASE = 1_000L
    private const val HARD_DEAD = 0.15
    private const val HARD_MIDDLE = 0.2
    private const val MAX_PLANKS = 8

    /** Le niveau 4 apprend qu'un faux pas s'annule : petit, mais avec des pièges dès le premier coup. */
    private val TRAP = GenParams(4, 5, planks = 2, minMoves = 3, maxMoves = 5, minDead = 0.3, jam = 4)

    private val STAGE_PARAMS =
        listOf(
            GenParams(4, 5, planks = 2, minMoves = 3, maxMoves = 5, minDead = 0.1, jam = 4),
            GenParams(5, 6, planks = 3, middle = 0.5, minMoves = 5, maxMoves = 7, minDead = 0.2, jam = 4),
            GenParams(5, 6, planks = 4, maxLen = 3, middle = 0.5, minMoves = 7, maxMoves = 9, minDead = 0.25, jam = 5),
            GenParams(5, 7, planks = 4, maxLen = 3, hidden = 1, middle = 0.6, minMoves = 7, maxMoves = 10, minDead = 0.3, jam = 6),
            GenParams(6, 7, planks = 5, maxLen = 3, hidden = 1, middle = 0.6, minMoves = 9, maxMoves = 12, minDead = 0.35, jam = 6),
            GenParams(6, 7, planks = 6, maxLen = 4, hidden = 1, middle = 0.7, minMoves = 11, maxMoves = 14, minDead = 0.4, jam = 8),
        )
}
