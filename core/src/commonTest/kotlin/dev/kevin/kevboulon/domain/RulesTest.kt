package dev.kevin.kevboulon.domain

import dev.kevin.kevboulon.BALANCE
import dev.kevin.kevboulon.STACK
import dev.kevin.kevboulon.domain.model.Cell
import dev.kevin.kevboulon.domain.model.Level
import dev.kevin.kevboulon.domain.model.Move
import dev.kevin.kevboulon.domain.model.MoveEvent
import dev.kevin.kevboulon.domain.model.MoveResult
import dev.kevin.kevboulon.domain.model.Pose
import dev.kevin.kevboulon.domain.model.Refusal
import dev.kevin.kevboulon.domain.model.Status
import dev.kevin.kevboulon.domain.rules.Rules
import dev.kevin.kevboulon.plank
import dev.kevin.kevboulon.play
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RulesTest {
    private val balance = Rules.initial(BALANCE)
    private val stack = Rules.initial(STACK)

    @Test
    fun `au depart tout tient et seuls les trous a nu recoivent`() {
        assertEquals(Status.PLAYING, balance.status)
        assertEquals(1, balance.remaining)
        assertEquals(listOf(3, 4), Rules.targets(balance, 0))
        assertTrue(Rules.canReceive(balance, 3))
        assertFalse(Rules.canReceive(balance, 1))
        assertFalse(Rules.canReceive(balance, 99))
        assertEquals(0, Rules.cover(balance, 1))
        assertNull(Rules.cover(balance, 3))
        assertEquals(6, Rules.moves(balance).size)
    }

    @Test
    fun `un boulon cache sous la planche du dessus ne se devisse pas`() {
        assertEquals(1, Rules.hider(stack, 2))
        assertNull(Rules.hider(stack, 0))
        assertFalse(Rules.canLift(stack, 2))
        assertEquals(emptyList(), Rules.targets(stack, 2))
        assertEquals(MoveResult.Refused(2, Refusal.HIDDEN, 1), Rules.move(stack, 2, 4))
    }

    @Test
    fun `tenue par un seul boulon la planche pivote puis tombe au dernier`() {
        val moved = assertIs<MoveResult.Moved>(Rules.move(stack, 1, 4))
        val swung = assertIs<MoveEvent.Swung>(moved.events.last())
        assertEquals(MoveEvent.BoltMoved(1, 4), moved.events.first())
        assertEquals(Pose(Cell(2, 4), 0, -1), swung.to)
        assertEquals(Cell(2, 2), swung.pivot)
        // La planche du dessus s'est écartée : le boulon (1,2) se voit, le trou (0,2) est à nu.
        assertNull(Rules.hider(moved.state, 2))
        assertTrue(Rules.canReceive(moved.state, 1))
        val fell = assertIs<MoveResult.Moved>(Rules.move(moved.state, 3, 1))
        assertEquals(MoveEvent.Fell(1, Pose(Cell(2, 4), 0, -1)), fell.events.last())
        assertNull(fell.state.poses[1])
        val won = moved.state.play(3 to 1, 0 to 3, 2 to 0)
        assertEquals(Status.WON, won.status)
        assertEquals(MoveResult.Ignored, Rules.move(won, 0, 2))
    }

    @Test
    fun `tenue en son milieu la planche reste en equilibre et peut tout bloquer`() {
        val after = balance.play(0 to 3)
        assertEquals(BALANCE.planks[0].start, after.poses[0])
        // Le trou quitté reste couvert : la planche, percée là, n'a pas bougé.
        assertEquals(MoveResult.Refused(0, Refusal.COVERED, 0), Rules.move(after, 1, 0))
        val stuck = after.play(2 to 4)
        assertEquals(BALANCE.planks[0].start, stuck.poses[0])
        assertEquals(Status.LOST, stuck.status)
        assertTrue(Rules.moves(stuck).isEmpty())
        assertEquals(Status.WON, balance.play(1 to 3, 0 to 4, 2 to 0).status)
    }

    @Test
    fun `un boulon range ne tient rien et ne bouge plus`() {
        val after = balance.play(1 to 3)
        assertFalse(Rules.holds(after, 3))
        assertEquals(MoveResult.Refused(3, Refusal.PARKED, null), Rules.move(after, 3, 4))
        assertEquals(MoveResult.Refused(4, Refusal.EMPTY, null), Rules.move(after, 4, 3))
        assertEquals(MoveResult.Ignored, Rules.move(after, 0, 2))
        assertEquals(MoveResult.Ignored, Rules.move(after, 0, 0))
        assertEquals(MoveResult.Ignored, Rules.move(after, 0, 42))
    }

    @Test
    fun `une planche qui pivote s'accroche au boulon sous son trou`() {
        val level =
            Level(
                4,
                4,
                listOf(Cell(0, 0), Cell(2, 0), Cell(2, 2), Cell(3, 3)),
                listOf(plank(0, Cell(0, 0), Cell(2, 0), listOf(0, 2))),
                setOf(0, 1, 2),
            )
        val start = Rules.initial(level)
        assertFalse(Rules.holds(start, 2))
        val caught = start.play(0 to 3)
        assertEquals(Pose(Cell(2, 2), 0, -1), caught.poses[0])
        assertTrue(Rules.holds(caught, 2))
        assertEquals(Status.PLAYING, caught.status)
    }

    @Test
    fun `l'apercu dit ce que fera le retrait d'un boulon`() {
        assertEquals(emptyList(), Rules.preview(balance, 1).falls)
        assertEquals(emptyMap(), Rules.preview(balance, 1).swings)
        assertEquals(emptyMap(), Rules.preview(balance, 3).swings)
        assertEquals(mapOf(0 to Pose(Cell(2, 3), 0, -1)), Rules.preview(balance.play(1 to 3), 0).swings)
        val hanging = balance.play(1 to 3, 0 to 4)
        assertEquals(listOf(0), Rules.preview(hanging, 2).falls)
        assertEquals(emptyList(), Rules.preview(hanging, 4).falls)
    }

    @Test
    fun `la pose pendue met le plus long cote en bas`() {
        val p = plank(0, Cell(0, 0), Cell(3, 0), listOf(0, 1, 3))
        assertEquals(Pose(Cell(0, 0), 0, 1), Rules.hang(p, p.start, 0))
        assertEquals(Pose(Cell(1, -1), 0, 1), Rules.hang(p, p.start, 1))
        assertEquals(Pose(Cell(3, 3), 0, -1), Rules.hang(p, p.start, 3))
        val even = plank(1, Cell(0, 0), Cell(2, 0), listOf(0, 1, 2))
        assertEquals(even.start, Rules.hang(even, even.start, 1))
    }

    @Test
    fun `les poses se lisent case par case`() {
        val pose = Pose(Cell(2, 4), 0, -1)
        assertEquals(Cell(2, 2), pose.at(2))
        assertEquals(1, pose.rankOf(Cell(2, 3), 2))
        assertNull(pose.rankOf(Cell(2, 1), 2))
        assertNull(pose.rankOf(Cell(1, 3), 2))
        assertTrue(pose.hanging)
        assertEquals(1, Pose(Cell(0, 0), 1, 0).rankOf(Cell(1, 0), 2))
        assertFalse(Pose(Cell(0, 0), 1, 0).hanging)
        assertEquals(Move(3, 17), Move.ofCode(Move(3, 17).code))
    }

    @Test
    fun `un niveau incoherent est refuse`() {
        assertNull(Rules.validate(BALANCE))
        assertNull(Rules.validate(STACK))
        val p = BALANCE.planks[0]
        val cases =
            listOf(
                BALANCE.copy(holes = BALANCE.holes + BALANCE.holes[0]),
                BALANCE.copy(holes = BALANCE.holes + Cell(9, 9)),
                BALANCE.copy(bolts = setOf(0, 1, 2, 12)),
                BALANCE.copy(planks = listOf(p.copy(id = 3))),
                BALANCE.copy(planks = listOf(p.copy(to = Cell(2, 2)))),
                BALANCE.copy(planks = listOf(p.copy(to = Cell(7, 1)))),
                BALANCE.copy(planks = listOf(p.copy(holes = listOf(0, 5)))),
                BALANCE.copy(bolts = setOf(0)),
                BALANCE.copy(holes = List(70) { Cell(it % 10, it / 10) }),
            )
        cases.forEach { assertTrue(Rules.validate(it) != null, "$it") }
    }
}
