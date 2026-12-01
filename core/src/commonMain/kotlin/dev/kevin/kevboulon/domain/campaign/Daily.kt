package dev.kevin.kevboulon.domain.campaign

import dev.kevin.kevboulon.domain.generator.GenParams
import dev.kevin.kevboulon.domain.generator.LevelGenerator
import dev.kevin.kevboulon.domain.model.Level

/** Le départ du jour : un niveau par jour, le même pour tout le monde (la graine est le jour). */
object Daily {
    private val PARAMS =
        GenParams(7, 7, buses = 13, dests = 5, slots = 5, window = 4, longRatio = 0.25, stalls = 2, jam = 4, minLayers = 3)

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
