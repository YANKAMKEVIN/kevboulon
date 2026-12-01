package dev.kevin.kevboulon.presentation.navigation

import dev.kevin.kit.navigation.BackStack
import kotlinx.coroutines.flow.StateFlow

/**
 * Navigation du jeu, en Kotlin pur. En partie, le retour ouvre la pause (géré par l'écran de jeu) ;
 * ailleurs il revient à l'écran précédent ; à l'accueil, il laisse le système fermer l'appli.
 */
class AppNavigator {
    private var nextId = 0L
    private val stack = BackStack(entry(Route.Home))

    val entries: StateFlow<List<Entry>> = stack.stack

    val current: Route get() = stack.current.route

    val lastWasPop: Boolean get() = stack.lastWasPop

    val canGoBack: Boolean get() = stack.canPop

    fun open(route: Route) = stack.push(entry(route))

    /** Remplace l'écran courant (le niveau suivant remplace le niveau gagné). */
    fun replace(route: Route) = stack.replaceTop(entry(route))

    /** Revient à l'accueil. */
    fun home() = stack.resetTo()

    fun back(): Boolean = stack.pop()

    private fun entry(route: Route) = Entry(nextId++, route)
}
