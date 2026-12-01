package dev.kevin.kevboulon.presentation

import dev.kevin.kevboulon.game.GameMode
import dev.kevin.kevboulon.presentation.navigation.AppNavigator
import dev.kevin.kevboulon.presentation.navigation.Route
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class AppNavigatorTest {
    private val navigator = AppNavigator()

    @Test
    fun `on demarre a l'accueil sans retour possible`() {
        assertEquals(Route.Home, navigator.current)
        assertFalse(navigator.canGoBack)
        assertFalse(navigator.back())
    }

    @Test
    fun `ouvrir empile et retour depile`() {
        navigator.open(Route.Settings)
        assertEquals(Route.Settings, navigator.current)
        assertTrue(navigator.canGoBack)
        assertTrue(navigator.back())
        assertTrue(navigator.lastWasPop)
        assertEquals(Route.Home, navigator.current)
    }

    @Test
    fun `le niveau suivant remplace le niveau gagne avec une nouvelle entree`() {
        navigator.open(Route.Game(GameMode.Route(1)))
        val first = navigator.entries.value.last()
        navigator.replace(Route.Game(GameMode.Route(2)))
        val second = navigator.entries.value.last()
        assertEquals(2, navigator.entries.value.size)
        assertEquals(Route.Game(GameMode.Route(2)), second.route)
        assertNotEquals(first.id, second.id)
    }

    @Test
    fun `accueil vide la pile`() {
        navigator.open(Route.Album)
        navigator.open(Route.Game(GameMode.Daily(7)))
        navigator.home()
        assertEquals(listOf<Route>(Route.Home), navigator.entries.value.map { it.route })
    }
}
