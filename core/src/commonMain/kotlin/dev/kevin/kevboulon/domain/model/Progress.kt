package dev.kevin.kevboulon.domain.model

import dev.kevin.kevboulon.domain.session.SavedRun

/** Réglages du joueur. Volumes dans 0..1. */
data class GameSettings(
    val music: Double = 0.45,
    val sfx: Double = 0.8,
    val haptics: Boolean = true,
)

/** Le départ du jour : partie en cours et série de jours gagnés d'affilée. */
data class DailyProgress(
    /** Jour (depuis 1970) de la partie en cours, si [run] existe. */
    val runDay: Long = 0,
    val run: SavedRun? = null,
    /** Dernier jour gagné, ou -1. */
    val lastWin: Long = -1,
    val streak: Int = 0,
    val bestStreak: Int = 0,
)

/**
 * Progression du joueur. [level] est le prochain niveau à jouer (1 au départ), [stars] les étoiles
 * des niveaux gagnés dans l'ordre, [run] la partie en cours sur [level].
 */
data class Progress(
    val level: Int = 1,
    val stars: List<Int> = emptyList(),
    val run: SavedRun? = null,
    val daily: DailyProgress = DailyProgress(),
    val settings: GameSettings = GameSettings(),
    /** Nombre d'écritures : sert à vérifier qu'une sauvegarde plus récente n'est pas écrasée. */
    val writes: Long = 0,
) {
    val won: Int get() = level - 1

    val totalStars: Int get() = stars.sum()
}
