package dev.kevin.kevboulon.domain.campaign

import dev.kevin.kevboulon.domain.generator.GenParams
import dev.kevin.kevboulon.domain.generator.LevelGenerator
import dev.kevin.kevboulon.domain.model.Level

/** L'atelier du jour : un niveau par jour, le même pour tout le monde (la graine est le jour). */
object Daily {
    private val PARAMS =
        GenParams(5, 7, planks = 4, maxLen = 3, hidden = 1, middle = 0.6, minMoves = 8, maxMoves = 11, minDead = 0.3, jam = 6)

    /** Généré : à appeler hors du fil principal. */
    fun level(day: Long): Level = LevelGenerator.generate(PARAMS, DAY_SEED + day)

    /** Série après une victoire le jour [day], sachant la dernière victoire [lastDay] et la série [streak]. */
    fun nextStreak(
        day: Long,
        lastDay: Long,
        streak: Int,
    ): Int =
        when (day) {
            lastDay -> streak
            lastDay + 1 -> streak + 1
            else -> 1
        }

    /** Série encore vivante le jour [day] (elle tombe si un jour entier a été sauté). */
    fun liveStreak(
        day: Long,
        lastDay: Long,
        streak: Int,
    ): Int = if (day - lastDay <= 1) streak else 0

    private const val DAY_SEED = 500_000L
}
