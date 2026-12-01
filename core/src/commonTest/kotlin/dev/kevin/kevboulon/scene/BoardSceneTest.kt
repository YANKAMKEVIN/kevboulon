package dev.kevin.kevboulon.scene

import dev.kevin.kevboulon.STACK
import dev.kevin.kevboulon.domain.model.Cell
import dev.kevin.kevboulon.domain.model.GameState
import dev.kevin.kevboulon.domain.model.Move
import dev.kevin.kevboulon.domain.model.MoveResult
import dev.kevin.kevboulon.domain.model.Pose
import dev.kevin.kevboulon.domain.rules.Rules
import dev.kevin.kevboulon.play
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BoardSceneTest {
    private val start = Rules.initial(STACK)
    private val hung = Pose(Cell(2, 4), 0, -1)

    private fun events(
        from: Int,
        to: Int,
        state: GameState = start,
    ) = (Rules.move(state, Move(from, to)) as MoveResult.Moved).events

    @Test
    fun `le boulon vole puis la planche pivote au moment ou il quitte son trou`() {
        val scene = BoardScene(STACK).also { it.reset(start) }
        assertFalse(scene.animating(0))
        val cues = scene.apply(events(1, 4), 1_000)
        assertEquals(
            listOf(Cue(1_000, CueKind.UNSCREW), Cue(1_110, CueKind.SWING), Cue(1_360, CueKind.SCREW)),
            cues,
        )
        assertEquals(1_450, scene.settleAt)
        assertTrue(scene.animating(1_449))
        assertFalse(scene.animating(1_450))
        assertEquals(PlankFrame(PlankPhase.STILL, STACK.planks[1].start), scene.plank(1, 1_050))
        val swinging = scene.plank(1, 1_280)
        assertEquals(PlankPhase.SWINGING, swinging.phase)
        assertEquals(hung, swinging.target)
        assertEquals(Cell(2, 2), swinging.pivot)
        assertEquals(0.5f, swinging.progress)
        assertEquals(PlankFrame(PlankPhase.STILL, hung), scene.plank(1, 2_000))
        assertEquals(PlankFrame(PlankPhase.STILL, STACK.planks[0].start), scene.plank(0, 1_200))
        assertEquals(BoltFlight(1, 4, 0.5f), scene.flight(4, 1_180))
        assertNull(scene.flight(4, 1_360))
        assertNull(scene.flight(1, 1_100))
    }

    @Test
    fun `la planche lachee tombe en moins de 400 ms puis disparait`() {
        val scene = BoardScene(STACK).also { it.reset(start.play(1 to 4)) }
        val cues = scene.apply(events(3, 1, start.play(1 to 4)), 0)
        assertEquals(Cue(110, CueKind.FALL, 0), cues.first { it.kind == CueKind.FALL })
        assertEquals(PlankFrame(PlankPhase.STILL, hung), scene.plank(1, 50))
        assertEquals(PlankPhase.FALLING, scene.plank(1, 300).phase)
        assertEquals(hung, scene.plank(1, 300).pose)
        assertEquals(PlankFrame(PlankPhase.GONE, null), scene.plank(1, 490))
        assertTrue(Timing().fallMs < 400)
    }

    @Test
    fun `chaque chute monte d'un cran et la remise a zero efface tout`() {
        val nearly = start.play(1 to 4, 3 to 1, 0 to 3)
        val scene = BoardScene(STACK, Timing.INSTANT).also { it.reset(nearly) }
        val cues = scene.apply(events(2, 0, nearly), 10)
        assertEquals(Cue(10, CueKind.FALL, 1), cues.first { it.kind == CueKind.FALL })
        assertEquals(PlankPhase.GONE, scene.plank(0, 10).phase)
        scene.reset(nearly.play(2 to 0))
        assertEquals(PlankFrame(PlankPhase.GONE, null), scene.plank(1, 0))
        assertFalse(scene.animating(0))
    }

    @Test
    fun `un toucher refuse fait trembler le trou`() {
        val scene = BoardScene(STACK).also { it.reset(start) }
        assertEquals(-1f, scene.shake(2, 0))
        scene.bump(2, 100)
        assertEquals(0.5f, scene.shake(2, 260))
        assertEquals(-1f, scene.shake(2, 420))
        assertEquals(420, scene.settleAt)
    }
}
