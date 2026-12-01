package dev.kevin.kevboulon.presentation.navigation

import dev.kevin.kevboulon.game.GameMode

/** Les écrans du jeu. */
sealed interface Route {
    data object Home : Route

    data class Game(
        val mode: GameMode,
    ) : Route

    data object Settings : Route

    data object Album : Route
}

/** Une entrée de la pile : un écran et son identifiant unique (durée de vie de ses ViewModels). */
data class Entry(
    val id: Long,
    val route: Route,
)
