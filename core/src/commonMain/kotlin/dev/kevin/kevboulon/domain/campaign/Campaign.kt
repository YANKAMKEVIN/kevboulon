package dev.kevin.kevboulon.domain.campaign

import dev.kevin.kevboulon.domain.generator.GenParams
import dev.kevin.kevboulon.domain.generator.LevelGenerator
import dev.kevin.kevboulon.domain.model.Bus
import dev.kevin.kevboulon.domain.model.Dest
import dev.kevin.kevboulon.domain.model.Dir
import dev.kevin.kevboulon.domain.model.Level

/** Une nouveauté de la route, annoncée à l'avance puis débloquée à son niveau. */
enum class Feature(
    val level: Int,
) {
    LONG_BUS(11),
    STALLS(21),
    MYSTERY(31),
}

/** Ce que le premier passage d'un niveau apprend au joueur (une règle à la fois, par l'action). */
enum class Lesson { TAP, BLOCKED, QUEUE, UNDO }

/**
 * La route : 60 niveaux en 6 gares de 10. Les quatre premiers sont faits main (ils apprennent les
 * règles), les autres sortent du générateur avec une graine choisie pour suivre la courbe de difficulté.
 * Après le niveau 60, la route continue sans fin avec des niveaux générés : pas de mur.
 */
object Campaign {
    const val LEVELS = 60
    const val STAGE = 10
    const val STAGES = LEVELS / STAGE

    fun level(number: Int): Level {
        require(number >= 1) { "Les niveaux commencent à 1" }
        HANDMADE.getOrNull(number - 1)?.let { return it }
        return LevelGenerator.generate(params(number), seed(number))
    }

    fun lesson(number: Int): Lesson? = Lesson.entries.getOrNull(number - 1)

    /** Gare (0..5) du niveau ; au-delà de la route, la dernière. */
    fun stage(number: Int): Int = ((number - 1) / STAGE).coerceIn(0, STAGES - 1)

    /** Niveaux corsés : le 5e et le 10e de chaque gare. */
    fun isHard(number: Int): Boolean = number > STAGE / 2 && number % (STAGE / 2) == 0

    /** Nouveauté qui apparaît exactement à ce niveau. */
    fun unlockedAt(number: Int): Feature? = Feature.entries.firstOrNull { it.level == number }

    /** Niveaux qu'il reste à gagner avant le prochain coffre, une fois [won] niveaux gagnés (1..10). */
    fun toNextChest(won: Int): Int = STAGE - won % STAGE

    /** Coffres ouverts après [won] niveaux gagnés. */
    fun chests(won: Int): Int = (won / STAGE).coerceAtMost(STAGES)

    fun seed(number: Int): Long = if (number <= LEVELS) SEEDS[number - 1] else ENDLESS_SEED + number

    /** Paramètres du générateur : la cour grandit de gare en gare, avec un répit après chaque niveau corsé. */
    fun params(number: Int): GenParams {
        val stage = stage(number)
        val step = if (number > LEVELS) STAGE - 1 else (number - 1) % STAGE
        val hard = isHard(number) || number > LEVELS
        val base = STAGE_PARAMS[stage]
        val extra = (step / GROWTH) + if (hard) 1 else 0
        return base.copy(
            buses = base.buses + extra,
            window = if (hard) base.slots else base.window,
            jam = base.jam + if (hard) 2 else 0,
            minLayers = base.minLayers + if (hard) 1 else 0,
        )
    }

    private const val GROWTH = 4
    private const val ENDLESS_SEED = 7_000L

    private val STAGE_PARAMS =
        listOf(
            GenParams(5, 5, buses = 4, dests = 3, slots = 3, window = 2, jam = 2),
            GenParams(6, 6, buses = 7, dests = 3, slots = 4, window = 3, longRatio = 0.25, jam = 3, minLayers = 2),
            GenParams(6, 7, buses = 9, dests = 4, slots = 4, window = 3, longRatio = 0.25, stalls = 2, jam = 3, minLayers = 3),
            GenParams(7, 7, buses = 11, dests = 5, slots = 5, window = 4, longRatio = 0.25, stalls = 2, mystery = true, minLayers = 3),
            GenParams(
                7,
                7,
                buses = 13,
                dests = 5,
                slots = 5,
                window = 4,
                longRatio = 0.3,
                stalls = 3,
                mystery = true,
                jam = 4,
                minLayers = 4,
            ),
            GenParams(
                7,
                8,
                buses = 15,
                dests = 6,
                slots = 5,
                window = 4,
                longRatio = 0.3,
                stalls = 3,
                mystery = true,
                jam = 4,
                minLayers = 4,
            ),
        )

    private fun bus(
        id: Int,
        x: Int,
        y: Int,
        dir: Dir,
        dest: Dest,
    ) = Bus(id, x, y, 2, dir, dest)

    /** Niveaux faits main : un geste, un blocage, la file, puis le retour en arrière. */
    private val HANDMADE: List<Level> =
        listOf(
            Level(4, 4, listOf(bus(0, 1, 1, Dir.E, Dest.MARCHE)), List(4) { Dest.MARCHE }, slots = 3),
            Level(
                4,
                4,
                listOf(bus(0, 0, 2, Dir.E, Dest.PLAGE), bus(1, 3, 1, Dir.N, Dest.PLAGE)),
                List(8) { Dest.PLAGE },
                slots = 3,
            ),
            Level(
                4,
                4,
                listOf(bus(0, 0, 0, Dir.W, Dest.PLAGE), bus(1, 1, 2, Dir.E, Dest.VILLAGE), bus(2, 3, 0, Dir.N, Dest.MARCHE)),
                List(4) { Dest.MARCHE } + List(4) { Dest.VILLAGE } + List(4) { Dest.PLAGE },
                slots = 2,
            ),
            Level(
                5,
                4,
                listOf(
                    bus(0, 0, 0, Dir.E, Dest.MARCHE),
                    bus(1, 3, 0, Dir.S, Dest.PLAGE),
                    bus(2, 0, 2, Dir.N, Dest.VILLAGE),
                    bus(3, 1, 3, Dir.E, Dest.PLAGE),
                ),
                List(4) { Dest.PLAGE } + List(4) { Dest.MARCHE } + List(4) { Dest.PLAGE } + List(4) { Dest.VILLAGE },
                slots = 2,
            ),
        )

    /** Graines retenues par `outils/ChoisirGraines` (une par niveau, les quatre premières inutilisées). */
    private val SEEDS: LongArray =
        longArrayOf(
            0,
            0,
            0,
            0,
            5000,
            6000,
            7001,
            8002,
            9000,
            10008,
            11000,
            12004,
            13011,
            14002,
            15005,
            16003,
            17006,
            18000,
            19001,
            20004,
            21001,
            22001,
            23006,
            24001,
            25001,
            26000,
            27004,
            28000,
            29000,
            30004,
            31002,
            32001,
            33003,
            34000,
            35000,
            36002,
            37004,
            38004,
            39001,
            40000,
            41000,
            42001,
            43002,
            44006,
            45001,
            46001,
            47009,
            48004,
            49006,
            50008,
            51000,
            52000,
            53010,
            54005,
            55002,
            56009,
            57000,
            58014,
            59001,
            60003,
        )
}
