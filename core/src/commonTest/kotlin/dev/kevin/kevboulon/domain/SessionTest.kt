package dev.kevin.kevboulon.domain

import dev.kevin.kevboulon.BLOCKED_PAIR
import dev.kevin.kevboulon.THREE_FREE
import dev.kevin.kevboulon.bus
import dev.kevin.kevboulon.domain.campaign.Campaign
import dev.kevin.kevboulon.domain.model.Dest
import dev.kevin.kevboulon.domain.model.Dir
import dev.kevin.kevboulon.domain.model.Level
import dev.kevin.kevboulon.domain.model.MoveResult
import dev.kevin.kevboulon.domain.model.Status
import dev.kevin.kevboulon.domain.session.GameSession
import dev.kevin.kevboulon.domain.session.Hint
import dev.kevin.kevboulon.domain.session.HintReason
import dev.kevin.kevboulon.domain.session.SavedRun
import dev.kevin.kevboulon.travelers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SessionTest {
    @Test
    fun `annuler revient au coup precedent et se compte`() {
        val s = GameSession(THREE_FREE)
        assertFalse(s.canUndo)
        assertFalse(s.undo())
        assertIs<MoveResult.Moved>(s.tap(0))
        assertEquals(listOf(0), s.moves)
        assertTrue(s.undo())
        assertEquals(emptyList(), s.moves)
        assertTrue(s.state.inYard(0))
        assertEquals(1, s.undos)
    }

    @Test
    fun `un toucher bloque ne change rien`() {
        val s = GameSession(BLOCKED_PAIR)
        assertIs<MoveResult.Blocked>(s.tap(0))
        assertEquals(emptyList(), s.moves)
        assertFalse(s.canUndo)
    }

    @Test
    fun `on peut annuler apres un echec mais pas apres une victoire`() {
        val lost =
            GameSession(THREE_FREE).apply {
                tap(0)
                tap(1)
            }
        assertEquals(Status.LOST, lost.state.status)
        assertTrue(lost.undo())
        assertEquals(Status.PLAYING, lost.state.status)
        val won =
            GameSession(BLOCKED_PAIR).apply {
                tap(1)
                tap(0)
            }
        assertEquals(Status.WON, won.state.status)
        assertFalse(won.canUndo)
    }

    @Test
    fun `les etoiles recompensent le jeu sans aide`() {
        val clean = GameSession(BLOCKED_PAIR)
        assertEquals(3, clean.stars())
        val undone =
            GameSession(BLOCKED_PAIR).apply {
                tap(1)
                undo()
            }
        assertEquals(2, undone.stars())
        val hinted = GameSession(BLOCKED_PAIR).apply { hint() }
        assertEquals(1, hinted.stars())
    }

    @Test
    fun `l'indice explique pourquoi`() {
        val direct = assertIs<Hint.Play>(GameSession(BLOCKED_PAIR).hint())
        assertEquals(Hint.Play(1, HintReason.BOARD_NOW, Dest.MARCHE), direct)

        // La file attend Plage, barré par le minibus Marché : il faut d'abord le dégager.
        val frees = GameSession(BLOCKED_PAIR.copy(queue = travelers(Dest.PLAGE to 4, Dest.MARCHE to 4)))
        assertEquals(Hint.Play(1, HintReason.FREES, Dest.PLAGE), frees.hint())

        // Le minibus Village barre le Marché, qui barre lui-même la Plage attendue : il prépare la suite.
        val chain =
            Level(
                5,
                3,
                listOf(bus(0, 0, 1, Dir.E, Dest.PLAGE), bus(1, 2, 0, Dir.S, Dest.MARCHE), bus(2, 1, 2, Dir.W, Dest.VILLAGE)),
                travelers(Dest.PLAGE to 4, Dest.MARCHE to 4, Dest.VILLAGE to 4),
                slots = 3,
            )
        assertEquals(Hint.Play(2, HintReason.PREPARE, Dest.PLAGE), GameSession(chain).hint())
    }

    @Test
    fun `dans une impasse l'indice conseille d'annuler`() {
        val s = GameSession(THREE_FREE.copy(slots = 1))
        s.tap(0)
        // Une place, occupée par un minibus que personne n'attend encore : perdu d'office.
        assertEquals(Status.LOST, s.state.status)
        assertEquals(Hint.None, s.hint())
        val dead = GameSession(DEAD_END).apply { tap(0) }
        assertEquals(Status.PLAYING, dead.state.status)
        assertEquals(true, dead.isDeadEnd())
        assertEquals(Hint.Undo, dead.hint())
        assertEquals(false, GameSession(DEAD_END).isDeadEnd())
        assertNull(GameSession(Campaign.level(45)).isDeadEnd(budget = 1))
        assertEquals(Hint.None, GameSession(Campaign.level(45)).hint(budget = 1))
    }

    @Test
    fun `une victoire ne donne plus d'indice`() {
        val s =
            GameSession(BLOCKED_PAIR).apply {
                tap(1)
                tap(0)
            }
        assertEquals(Hint.None, s.hint())
        assertEquals(0, s.hints)
    }

    @Test
    fun `recommencer remet tout a zero`() {
        val s =
            GameSession(THREE_FREE).apply {
                tap(0)
                undo()
                hint()
                tap(2)
                restart()
            }
        assertEquals(SavedRun(), s.snapshot())
        assertEquals(12, s.state.remaining)
    }

    @Test
    fun `une partie sauvegardee reprend la ou elle en etait`() {
        val s = GameSession(THREE_FREE, SavedRun(listOf(2, 1), undos = 2, hints = 1))
        assertEquals(8, s.state.served)
        assertEquals(SavedRun(listOf(2, 1), 2, 1), s.snapshot())
        assertTrue(s.canUndo)
        assertEquals(1, s.stars())
    }

    @Test
    fun `une sauvegarde abimee s'arrete au premier coup impossible`() {
        val s = GameSession(BLOCKED_PAIR, SavedRun(listOf(1, 1, 0)))
        assertEquals(listOf(1), s.moves)
        assertEquals(Status.PLAYING, s.state.status)
    }

    private companion object {
        /** Deux places : la Ville attendue est barrée par le Stade, il faut les deux places. Sortir la Plage d'abord condamne la partie. */
        val DEAD_END =
            Level(
                5,
                4,
                listOf(
                    bus(0, 0, 0, Dir.W, Dest.PLAGE),
                    bus(1, 0, 1, Dir.W, Dest.VILLAGE),
                    bus(2, 0, 2, Dir.W, Dest.MARCHE),
                    bus(3, 3, 3, Dir.W, Dest.VILLE),
                    bus(4, 1, 3, Dir.W, Dest.STADE),
                ),
                travelers(Dest.VILLE to 4, Dest.STADE to 4, Dest.MARCHE to 4, Dest.VILLAGE to 4, Dest.PLAGE to 4),
                slots = 2,
            )
    }
}
