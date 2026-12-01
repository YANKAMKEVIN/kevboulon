package dev.kevin.kevboulon.domain

import dev.kevin.kevboulon.BLOCKED_PAIR
import dev.kevin.kevboulon.THREE_FREE
import dev.kevin.kevboulon.bus
import dev.kevin.kevboulon.domain.model.Blocker
import dev.kevin.kevboulon.domain.model.Cell
import dev.kevin.kevboulon.domain.model.Dest
import dev.kevin.kevboulon.domain.model.Dir
import dev.kevin.kevboulon.domain.model.Docked
import dev.kevin.kevboulon.domain.model.Level
import dev.kevin.kevboulon.domain.model.LossReason
import dev.kevin.kevboulon.domain.model.MoveEvent
import dev.kevin.kevboulon.domain.model.MoveResult
import dev.kevin.kevboulon.domain.model.Status
import dev.kevin.kevboulon.domain.rules.Rules
import dev.kevin.kevboulon.play
import dev.kevin.kevboulon.travelers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RulesTest {
    @Test
    fun `au depart tous les minibus sont dans la cour et le quai est vide`() {
        val s = Rules.initial(BLOCKED_PAIR)
        assertTrue(s.inYard(0) && s.inYard(1))
        assertEquals(listOf(null, null), s.quay)
        assertEquals(8, s.remaining)
        assertEquals(Status.PLAYING, s.status)
    }

    @Test
    fun `un niveau sans voyageur est deja gagne`() {
        assertEquals(Status.WON, Rules.initial(Level(3, 3, emptyList(), emptyList(), 2)).status)
    }

    @Test
    fun `un minibus occupe ses cases et son avant suit son sens de marche`() {
        assertEquals(listOf(Cell(1, 0), Cell(2, 0), Cell(3, 0)), bus(0, 1, 0, Dir.E, Dest.PLAGE, len = 3).cells())
        assertEquals(Cell(3, 0), bus(0, 1, 0, Dir.E, Dest.PLAGE, len = 3).front())
        assertEquals(Cell(1, 0), bus(0, 1, 0, Dir.W, Dest.PLAGE, len = 3).front())
        assertEquals(Cell(2, 3), bus(0, 2, 2, Dir.S, Dest.PLAGE).front())
        assertEquals(Cell(2, 2), bus(0, 2, 2, Dir.N, Dest.PLAGE).front())
        assertEquals(6, bus(0, 0, 0, Dir.E, Dest.PLAGE, len = 3).seats)
    }

    @Test
    fun `un minibus barre par un autre ne sort pas et on sait par qui`() {
        val s = Rules.initial(BLOCKED_PAIR)
        assertEquals(Blocker.ByBus(1), Rules.blocker(s, 0))
        assertNull(Rules.blocker(s, 1))
        assertEquals(MoveResult.Blocked(0, Blocker.ByBus(1)), Rules.tap(s, 0))
        assertEquals(listOf(1), Rules.exitable(s))
    }

    @Test
    fun `un etal bloque comme un minibus`() {
        val level = BLOCKED_PAIR.copy(blocks = setOf(Cell(3, 0)))
        assertEquals(Blocker.ByStall(Cell(3, 0)), Rules.blocker(Rules.initial(level), 1))
    }

    @Test
    fun `le minibus sorti se range a la premiere place et les voyageurs montent`() {
        val moved = assertIs<MoveResult.Moved>(Rules.tap(Rules.initial(BLOCKED_PAIR), 1))
        assertEquals(MoveEvent.Exited(1, 0), moved.events.first())
        assertEquals(4, moved.events.count { it is MoveEvent.Boarded })
        assertEquals(MoveEvent.Departed(1, 0), moved.events.last())
        assertEquals(4, moved.state.served)
        assertFalse(moved.state.inYard(1))
        assertEquals(listOf(null, null), moved.state.quay)
        assertNull(Rules.blocker(moved.state, 0))
    }

    @Test
    fun `la partie est gagnee quand la file est vide`() {
        val end = Rules.initial(BLOCKED_PAIR).play(1, 0)
        assertEquals(Status.WON, end.status)
        assertEquals(0, end.remaining)
        assertEquals(MoveResult.Ignored, Rules.tap(end, 0))
    }

    @Test
    fun `quai plein sans personne qui monte la partie est perdue`() {
        val end = Rules.initial(THREE_FREE).play(0, 1)
        assertEquals(Status.LOST, end.status)
        assertEquals(LossReason.QUAY_FULL, end.loss)
        assertEquals(listOf(Docked(0, 0), Docked(1, 0)), end.quay)
    }

    @Test
    fun `suivre la file gagne avec deux places`() {
        assertEquals(Status.WON, Rules.initial(THREE_FREE).play(2, 1, 0).status)
    }

    @Test
    fun `le voyageur monte dans le minibus le plus rempli de sa destination`() {
        val level =
            Level(
                4,
                4,
                listOf(bus(0, 0, 0, Dir.W, Dest.PLAGE), bus(1, 0, 1, Dir.W, Dest.MARCHE), bus(2, 0, 2, Dir.W, Dest.PLAGE)),
                travelers(Dest.PLAGE to 2, Dest.MARCHE to 4, Dest.PLAGE to 6),
                slots = 3,
            )
        val s = Rules.initial(level).play(0, 2)
        assertEquals(listOf(Docked(0, 2), Docked(2, 0), null), s.quay)
        val moved = assertIs<MoveResult.Moved>(Rules.tap(s, 1))
        // Les Plage suivants finissent d'abord le minibus 0 (déjà à moitié plein), puis remplissent le 2.
        val boarded = moved.events.filterIsInstance<MoveEvent.Boarded>().map { it.busId }
        assertEquals(listOf(1, 1, 1, 1, 0, 0, 2, 2, 2, 2), boarded)
        assertEquals(Status.WON, moved.state.status)
    }

    @Test
    fun `toucher un minibus deja sorti ou inconnu est ignore`() {
        val s = Rules.initial(BLOCKED_PAIR).play(1)
        assertEquals(MoveResult.Ignored, Rules.tap(s, 1))
        assertEquals(MoveResult.Ignored, Rules.tap(s, 9))
        assertEquals(MoveResult.Ignored, Rules.tap(s, -1))
    }

    @Test
    fun `une cour ou plus rien ne peut sortir est perdue`() {
        // Deux minibus face à face, un troisième libre qui ne sert pas la tête de file.
        val level =
            Level(
                4,
                3,
                listOf(bus(0, 0, 0, Dir.E, Dest.PLAGE), bus(1, 2, 0, Dir.W, Dest.PLAGE), bus(2, 0, 2, Dir.W, Dest.MARCHE)),
                travelers(Dest.PLAGE to 8, Dest.MARCHE to 4),
                slots = 3,
            )
        val end = Rules.initial(level).play(2)
        assertEquals(Status.LOST, end.status)
        assertEquals(LossReason.STUCK, end.loss)
    }

    @Test
    fun `la validation refuse les niveaux incoherents`() {
        assertNull(Rules.validate(BLOCKED_PAIR))
        assertNotNull(Rules.validate(BLOCKED_PAIR.copy(queue = travelers(Dest.PLAGE to 4))))
        assertNotNull(Rules.validate(BLOCKED_PAIR.copy(slots = 0)))
        assertNotNull(Rules.validate(BLOCKED_PAIR.copy(width = 3)))
        assertNotNull(Rules.validate(BLOCKED_PAIR.copy(blocks = setOf(Cell(0, 2)))))
        assertNotNull(Rules.validate(BLOCKED_PAIR.copy(buses = BLOCKED_PAIR.buses.reversed())))
        val overlap = BLOCKED_PAIR.copy(buses = listOf(BLOCKED_PAIR.buses[0], bus(1, 1, 2, Dir.N, Dest.MARCHE)))
        assertNotNull(Rules.validate(overlap))
    }

    @Test
    fun `busAt retrouve le minibus d'une case tant qu'il est dans la cour`() {
        val s = Rules.initial(BLOCKED_PAIR)
        assertEquals(0, Rules.busAt(s, Cell(1, 2)))
        assertEquals(1, Rules.busAt(s, Cell(3, 2)))
        assertNull(Rules.busAt(s, Cell(2, 2)))
        assertNull(Rules.busAt(s.play(1), Cell(3, 2)))
    }
}
