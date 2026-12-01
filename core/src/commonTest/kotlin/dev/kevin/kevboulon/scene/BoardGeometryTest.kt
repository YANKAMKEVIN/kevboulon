package dev.kevin.kevboulon.scene

import dev.kevin.kevboulon.BLOCKED_PAIR
import dev.kevin.kevboulon.domain.campaign.Campaign
import dev.kevin.kevboulon.domain.model.Dir
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BoardGeometryTest {
    /** Surface de jeu d'un téléphone de 360 x 780 dp une fois retirés la barre du haut et les outils. */
    private val w = 360f
    private val h = 600f

    private fun near(
        expected: Float,
        actual: Float,
    ) = assertTrue(abs(expected - actual) < 0.01f, "attendu $expected, obtenu $actual")

    @Test
    fun `les cases de tous les niveaux font au moins 44 dp sur un petit telephone`() {
        for (number in 1..Campaign.LEVELS) {
            val g = BoardGeometry(w, h, Campaign.level(number))
            assertTrue(g.cell >= 44f, "niveau $number : ${g.cell}")
            assertTrue(g.yardLeft >= 0f && g.yardLeft + g.yardWidth <= w)
            assertTrue(g.yardTop >= g.yardTopLimit && g.yardTop + g.yardHeight <= h, "niveau $number")
            // Le quai tient dans la largeur, et un car de trois cases dans sa hauteur.
            assertTrue(g.slotX(0) - g.quayCell / 2 >= 0f)
            assertTrue(3 * g.quayCell <= g.quayHeight)
            assertTrue(g.token >= 30f)
        }
    }

    @Test
    fun `un minibus gare est centre sur ses cases et tourne dans son sens`() {
        val g = BoardGeometry(w, h, BLOCKED_PAIR)
        val east = g.placement(BLOCKED_PAIR.buses[0], BusPose(BusPhase.YARD, 0f, -1, -1f, 0))
        near(g.yardLeft + g.cell, east.x)
        near(g.yardTop + 2.5f * g.cell, east.y)
        assertEquals(90f, east.angle)
        assertEquals(g.cell, east.cell)
        val north = g.placement(BLOCKED_PAIR.buses[1], BusPose(BusPhase.YARD, 0f, -1, -1f, 0))
        near(g.yardLeft + 3.5f * g.cell, north.x)
        near(g.yardTop + 2f * g.cell, north.y)
        assertEquals(0f, north.angle)
        assertEquals(listOf(0f, 90f, 180f, 270f), Dir.entries.map(BoardGeometry::angleOf))
    }

    @Test
    fun `le sursaut avance puis revient`() {
        val g = BoardGeometry(w, h, BLOCKED_PAIR)
        val bus = BLOCKED_PAIR.buses[0]
        val rest = g.placement(bus, BusPose(BusPhase.YARD, 0f, -1, -1f, 0))
        val mid = g.placement(bus, BusPose(BusPhase.YARD, 0f, -1, 0.5f, 0))
        val end = g.placement(bus, BusPose(BusPhase.YARD, 0f, -1, 1f, 0))
        assertTrue(mid.x > rest.x + 0.1f * g.cell)
        near(rest.x, end.x)
        near(rest.y, mid.y)
    }

    @Test
    fun `la sortie roule hors de la cour puis le minibus entre a quai par le haut`() {
        val g = BoardGeometry(w, h, BLOCKED_PAIR)
        val bus = BLOCKED_PAIR.buses[1]
        val start = g.placement(bus, BusPose(BusPhase.EXITING, 0f, 1, -1f, 0))
        val out = g.placement(bus, BusPose(BusPhase.EXITING, 0.499f, 1, -1f, 0))
        assertEquals(1f, start.alpha)
        assertTrue(out.y < g.yardTop - 0.9f * g.cell)
        assertTrue(out.alpha < 0.05f)
        val entering = g.placement(bus, BusPose(BusPhase.EXITING, 0.5f, 1, -1f, 0))
        assertEquals(BoardGeometry.NOSE_DOWN, entering.angle)
        assertTrue(entering.y < 0f)
        val docked = g.placement(bus, BusPose(BusPhase.DOCKED, 1f, 1, -1f, 0))
        near(docked.y, g.placement(bus, BusPose(BusPhase.EXITING, 1f, 1, -1f, 0)).y)
        near(g.slotX(1), docked.x)
        assertEquals(g.quayCell, docked.cell)
        assertTrue(docked.y + g.quayCell <= g.quayHeight)
        val leaving = g.placement(bus, BusPose(BusPhase.LEAVING, 0.5f, 1, -1f, 0))
        assertTrue(leaving.y < docked.y)
        assertEquals(0f, g.placement(bus, BusPose(BusPhase.GONE, 1f, 1, -1f, 0)).alpha)
    }

    @Test
    fun `chaque sens sort par son bord`() {
        val level = Campaign.level(30)
        val g = BoardGeometry(w, h, level)
        for (bus in level.buses) {
            val p = g.placement(bus, BusPose(BusPhase.EXITING, 0.4999f, 0, -1f, 0))
            val half = bus.len * g.cell / 2
            when (bus.dir) {
                Dir.N -> assertTrue(p.y + half <= g.yardTop + 1f)
                Dir.S -> assertTrue(p.y - half >= g.yardTop + g.yardHeight - 1f)
                Dir.W -> assertTrue(p.x + half <= g.yardLeft + 1f)
                Dir.E -> assertTrue(p.x - half >= g.yardLeft + g.yardWidth - 1f)
            }
        }
    }

    @Test
    fun `la file serpente sur deux rangs entre le quai et la cour`() {
        val g = BoardGeometry(w, h, BLOCKED_PAIR)
        val head = g.queuePoint(0f)
        val second = g.queuePoint(1f)
        assertTrue(second.x > head.x)
        near(head.y, second.y)
        near((head.x + second.x) / 2, g.queuePoint(0.5f).x)
        val turn = g.queuePoint(g.perRow.toFloat())
        near(g.queuePoint(g.perRow - 1f).x, turn.x)
        assertTrue(turn.y > head.y)
        assertTrue(g.queuePoint(g.perRow + 1f).x < turn.x)
        assertEquals(g.perRow * 2, g.visible)
        assertTrue(head.y - g.token / 2 >= g.quayHeight)
        assertTrue(turn.y + g.token / 2 <= g.yardTopLimit)
        assertEquals(head, g.queuePoint(-3f))
    }

    @Test
    fun `les sieges se remplissent deux par deux depuis l'arriere`() {
        val g = BoardGeometry(w, h, BLOCKED_PAIR)
        val bus = BLOCKED_PAIR.buses[0]
        val s0 = g.seat(bus, 0, 0)
        val s1 = g.seat(bus, 0, 1)
        val s2 = g.seat(bus, 0, 2)
        assertTrue(s0.x < g.slotX(0) && s1.x > g.slotX(0))
        near(s0.y, s1.y)
        assertTrue(s2.y > s0.y)
        near(s0.x, s2.x)
        assertTrue(g.seat(bus, 0, 3).y < g.quayHeight)
        assertEquals(1f, BoardGeometry.easeIn(1f))
        assertEquals(0.75f, BoardGeometry.easeOut(0.5f))
    }
}
