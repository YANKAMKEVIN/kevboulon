package dev.kevin.kevboulon.scene

import dev.kevin.kevboulon.STACK
import dev.kevin.kevboulon.domain.model.Cell
import dev.kevin.kevboulon.domain.model.Pose
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BoardGeometryTest {
    private val geo = BoardGeometry(1000f, 2000f, STACK)

    private fun near(
        expected: Float,
        actual: Float,
    ) = assertTrue(abs(expected - actual) < 0.01f, "attendu $expected, obtenu $actual")

    @Test
    fun `le panneau est centre avec de la place pour les planches qui pendent`() {
        near(232.5f, geo.cell)
        near(930f, geo.boardWidth)
        near(1162.5f, geo.boardHeight)
        near(35f, geo.boardLeft)
        near(279.25f, geo.boardTop)
        val c = geo.center(Cell(1, 0))
        near(35f + 1.5f * 232.5f, c.x)
        near(279.25f + 116.25f, c.y)
        assertEquals(c, geo.hole(0))
        // Sur un écran large, la case reste bornée.
        assertTrue(BoardGeometry(1000f, 9000f, STACK).cell <= 240f)
    }

    @Test
    fun `un toucher trouve le trou le plus proche a moins d'une demi-case`() {
        val p = geo.hole(3)
        assertEquals(3, geo.holeAt(p.x + 50f, p.y - 50f))
        assertNull(geo.holeAt(p.x, p.y + 200f))
        assertNull(geo.holeAt(-10f, -10f))
    }

    @Test
    fun `une planche se place immobile qui pivote ou qui tombe`() {
        val plank = STACK.planks[1]
        val still = geo.placement(plank, PlankFrame(PlankPhase.STILL, plank.start))!!
        assertEquals(0f, still.angle)
        assertEquals(geo.center(Cell(0, 2)).x, still.x)
        val (a, b) = geo.ends(plank, still)
        near(a.x + 2 * geo.cell, b.x)
        assertNull(geo.placement(plank, PlankFrame(PlankPhase.GONE, null)))
        assertNull(geo.placement(plank, PlankFrame(PlankPhase.GONE, plank.start)))
        val hung = Pose(Cell(2, 4), 0, -1)
        val done = geo.placement(plank, PlankFrame(PlankPhase.SWINGING, plank.start, hung, Cell(2, 2), 1f))!!
        assertEquals(2, done.anchor)
        near(-90f, done.angle)
        val (s, e) = geo.ends(plank, done)
        near(geo.center(Cell(2, 4)).y, s.y)
        near(geo.center(Cell(2, 2)).y, e.y)
        assertEquals(geo.still(plank.start), geo.placement(plank, PlankFrame(PlankPhase.SWINGING, plank.start)))
        assertEquals(geo.still(hung), geo.placement(plank, PlankFrame(PlankPhase.SWINGING, plank.start, hung)))
        assertEquals(geo.still(hung), geo.placement(plank, PlankFrame(PlankPhase.SWINGING, plank.start, hung, Cell(5, 5))))
        val start = geo.placement(plank, PlankFrame(PlankPhase.FALLING, plank.start, progress = 0f))!!
        assertEquals(still, start)
        val end = geo.placement(plank, PlankFrame(PlankPhase.FALLING, plank.start, progress = 1f))!!
        assertEquals(0f, end.alpha)
        assertTrue(end.y > still.y)
        assertTrue(geo.placement(STACK.planks[0], PlankFrame(PlankPhase.FALLING, STACK.planks[0].start, progress = 1f))!!.angle > 90f)
    }

    @Test
    fun `le boulon se devisse vole en arc et se revisse`() {
        val from = geo.hole(1)
        val to = geo.hole(4)
        assertEquals(BoltPlacement(to.x, to.y, 0f, 0f), geo.bolt(4, null, -1f))
        assertTrue(geo.bolt(4, null, 0.25f).x != to.x)
        val lifting = geo.bolt(4, BoltFlight(1, 4, 0.15f), -1f)
        assertEquals(from.x, lifting.x)
        near(0.5f, lifting.lift)
        val flying = geo.bolt(4, BoltFlight(1, 4, 0.51f), -1f)
        assertEquals(1f, flying.lift)
        assertTrue(flying.x > from.x && flying.x < to.x)
        val sinking = geo.bolt(4, BoltFlight(1, 4, 1f), -1f)
        assertEquals(BoltPlacement(to.x, to.y, 0f, 360f), sinking)
    }

    @Test
    fun `angles et courbes`() {
        assertEquals(0f, BoardGeometry.angleOf(Pose(Cell(0, 0), 1, 0)))
        assertEquals(90f, BoardGeometry.angleOf(Pose(Cell(0, 0), 0, 1)))
        assertEquals(180f, BoardGeometry.angleOf(Pose(Cell(0, 0), -1, 0)))
        assertEquals(270f, BoardGeometry.angleOf(Pose(Cell(0, 0), 0, -1)))
        assertEquals(-90f, BoardGeometry.turn(0f, 270f))
        assertEquals(180f, BoardGeometry.turn(270f, 90f))
        assertEquals(90f, BoardGeometry.turn(270f, 0f))
        assertEquals(0f, BoardGeometry.easeInOut(0f))
        assertEquals(0.5f, BoardGeometry.easeInOut(0.5f))
        assertEquals(1f, BoardGeometry.easeInOut(1f))
        near(0f, BoardGeometry.easeOutBack(0f))
        assertEquals(1f, BoardGeometry.easeOutBack(1f))
        assertTrue(BoardGeometry.easeOutBack(0.8f) > 1f)
    }
}
