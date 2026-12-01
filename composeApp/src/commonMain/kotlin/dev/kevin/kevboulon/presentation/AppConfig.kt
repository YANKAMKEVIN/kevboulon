package dev.kevin.kevboulon.presentation

import kotlin.time.TimeSource

/** Réglages de lancement. Les parcours automatisés lancent le jeu en mode rapide. */
data class AppConfig(
    /** Animations instantanées et aucune attente artificielle. */
    val fast: Boolean = false,
    val version: String = "",
)

/** Horloge monotone en millisecondes, commune au déroulé de la partie et à l'écran qui l'anime. */
class GameClock {
    private val start = TimeSource.Monotonic.markNow()

    fun now(): Long = start.elapsedNow().inWholeMilliseconds
}
