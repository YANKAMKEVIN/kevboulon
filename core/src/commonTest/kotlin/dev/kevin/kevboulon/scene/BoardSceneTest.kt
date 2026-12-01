package dev.kevin.kevboulon.scene

import dev.kevin.kevboulon.BLOCKED_PAIR
import dev.kevin.kevboulon.THREE_FREE
import dev.kevin.kevboulon.domain.model.Level
import dev.kevin.kevboulon.domain.model.MoveResult
import dev.kevin.kevboulon.domain.rules.Rules
import dev.kevin.kevboulon.play
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BoardSceneTest {
    private val timing = Timing(exitMs = 400, hopMs = 200, hopGapMs = 100, leavePauseMs = 100, leaveMs = 300, bumpMs = 300)

    private fun moved(
        scene: BoardScene,
        level: Level,
        now: Long,
        vararg before: Int,
        tap: Int,
    ): List<Cue> {
        val state = Rules.initial(level).play(*before)
        return scene.apply((Rules.tap(state, tap) as MoveResult.Moved).events, now)
    }

    @Test
    fun `au repos tout le monde est a sa place`() {
        val scene = BoardScene(BLOCKED_PAIR, timing).also { it.reset(Rules.initial(BLOCKED_PAIR)) }
        assertEquals(BusPose(BusPhase.YARD, 0f, -1, -1f, 0), scene.busPose(0, 0))
        assertEquals(0f, scene.queueOffset(0))
        assertTrue(scene.hops(0).isEmpty())
        assertFalse(scene.animating(0))
    }

    @Test
    fun `le minibus sort puis les voyageurs montent un par un puis il part`() {
        val scene = BoardScene(BLOCKED_PAIR, timing).also { it.reset(Rules.initial(BLOCKED_PAIR)) }
        val cues = moved(scene, BLOCKED_PAIR, 1_000, tap = 1)
        // Sortie à 1000, arrivée à 1400 ; sauts à 1400, 1500, 1600, 1700 ; départ 100 ms après le dernier saut.
        assertEquals(
            listOf(
                Cue(1_000, CueKind.EXIT),
                Cue(1_600, CueKind.HOP, 0),
                Cue(1_700, CueKind.HOP, 1),
                Cue(1_800, CueKind.HOP, 2),
                Cue(1_900, CueKind.HOP, 3),
                Cue(2_000, CueKind.DEPART),
            ),
            cues,
        )
        assertEquals(BusPhase.EXITING, scene.busPose(1, 1_200).phase)
        assertEquals(0.5f, scene.busPose(1, 1_200).progress)
        assertEquals(0, scene.busPose(1, 1_200).slot)
        assertEquals(BusPhase.DOCKED, scene.busPose(1, 1_450).phase)
        assertEquals(0.25f, scene.queueOffset(1_450))
        assertEquals(listOf(Hop(0, 1, 0, 0.5f)), scene.hops(1_500).take(1))
        assertEquals(2, scene.hops(1_550).size)
        assertEquals(1, scene.boarded(1, 1_650))
        assertEquals(4, scene.busPose(1, 1_950).boarded)
        assertEquals(BusPhase.LEAVING, scene.busPose(1, 2_150).phase)
        assertEquals(0.5f, scene.busPose(1, 2_150).progress)
        assertEquals(BusPhase.GONE, scene.busPose(1, 2_300).phase)
        assertEquals(4f, scene.queueOffset(2_300))
        assertEquals(2_300, scene.settleAt)
        assertTrue(scene.animating(2_299))
        assertFalse(scene.animating(2_300))
        assertEquals(BusPhase.YARD, scene.busPose(0, 2_300).phase)
    }

    @Test
    fun `un coup joue pendant une animation attend son tour dans la file`() {
        val scene = BoardScene(BLOCKED_PAIR, timing).also { it.reset(Rules.initial(BLOCKED_PAIR)) }
        moved(scene, BLOCKED_PAIR, 0, tap = 1)
        val cues = moved(scene, BLOCKED_PAIR, 100, 1, tap = 0)
        // Dernier saut du premier minibus à 700 : le suivant ne saute pas avant 800.
        assertEquals(Cue(100, CueKind.EXIT), cues.first())
        assertEquals(1_000L, cues[1].at)
        assertEquals(BusPhase.DOCKED, scene.busPose(0, 600).phase)
        assertEquals(0, scene.busPose(0, 600).boarded)
        assertEquals(8f, scene.queueOffset(5_000))
    }

    @Test
    fun `le minibus bloque sursaute sans quitter la cour`() {
        val scene = BoardScene(BLOCKED_PAIR, timing).also { it.reset(Rules.initial(BLOCKED_PAIR)) }
        scene.bump(0, 50)
        assertEquals(BusPose(BusPhase.YARD, 0f, -1, 0.5f, 0), scene.busPose(0, 200))
        assertEquals(-1f, scene.busPose(0, 400).bump)
        assertEquals(350, scene.settleAt)
    }

    @Test
    fun `la reprise d'une partie place chacun sans animation`() {
        val state = Rules.initial(THREE_FREE).play(0, 2)
        val scene = BoardScene(THREE_FREE, timing).also { it.reset(state) }
        // Plage attend à quai (place 0), Marché est déjà reparti plein, Village est dans la cour.
        assertEquals(BusPose(BusPhase.DOCKED, 1f, 0, -1f, 0), scene.busPose(0, 0))
        assertEquals(BusPhase.GONE, scene.busPose(2, 0).phase)
        assertEquals(BusPhase.YARD, scene.busPose(1, 0).phase)
        assertEquals(4f, scene.queueOffset(0))
        assertFalse(scene.animating(0))
        val cues = scene.apply((Rules.tap(state, 1) as MoveResult.Moved).events, 10)
        assertEquals(410L + 200, cues[1].at)
    }

    @Test
    fun `la reprise retrouve les voyageurs deja assis`() {
        val level = THREE_FREE.copy(queue = THREE_FREE.queue.take(2) + THREE_FREE.queue.drop(4) + THREE_FREE.queue.subList(2, 4))
        val state = Rules.initial(level).play(2)
        val scene = BoardScene(level, timing).also { it.reset(state) }
        assertEquals(2, scene.busPose(2, 0).boarded)
        assertEquals(2f, scene.queueOffset(0))
    }

    @Test
    fun `en mode rapide tout est instantane`() {
        val scene = BoardScene(BLOCKED_PAIR, Timing.INSTANT).also { it.reset(Rules.initial(BLOCKED_PAIR)) }
        val cues = moved(scene, BLOCKED_PAIR, 7, tap = 1)
        assertTrue(cues.all { it.at == 7L })
        assertEquals(BusPhase.GONE, scene.busPose(1, 7).phase)
        assertEquals(4f, scene.queueOffset(7))
        assertFalse(scene.animating(7))
        scene.bump(0, 7)
        assertEquals(-1f, scene.busPose(0, 7).bump)
    }
}
