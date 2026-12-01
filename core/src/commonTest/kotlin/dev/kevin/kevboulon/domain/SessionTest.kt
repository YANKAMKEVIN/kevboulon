package dev.kevin.kevboulon.domain

import dev.kevin.kevboulon.BALANCE
import dev.kevin.kevboulon.DEADLOCK
import dev.kevin.kevboulon.STACK
import dev.kevin.kevboulon.domain.campaign.Campaign
import dev.kevin.kevboulon.domain.model.Move
import dev.kevin.kevboulon.domain.model.MoveResult
import dev.kevin.kevboulon.domain.model.Status
import dev.kevin.kevboulon.domain.rules.Rules
import dev.kevin.kevboulon.domain.session.GameSession
import dev.kevin.kevboulon.domain.session.Hint
import dev.kevin.kevboulon.domain.session.HintReason
import dev.kevin.kevboulon.domain.session.SavedRun
import dev.kevin.kevboulon.play
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class SessionTest {
    @Test
    fun `annuler revient au coup d'avant et se compte`() {
        val game = GameSession(BALANCE)
        assertFalse(game.canUndo)
        assertFalse(game.undo())
        assertIs<MoveResult.Moved>(game.play(Move(1, 3)))
        assertIs<MoveResult.Refused>(game.play(Move(3, 4)))
        assertEquals(listOf(Move(1, 3)), game.moves)
        assertTrue(game.undo())
        assertEquals(Rules.initial(BALANCE), game.state)
        assertEquals(SavedRun(emptyList(), undos = 1), game.snapshot())
        assertEquals(2, game.stars())
    }

    @Test
    fun `une partie gagnee ne s'annule plus et les etoiles disent l'aide`() {
        val game = GameSession(BALANCE)
        listOf(Move(1, 3), Move(0, 4), Move(2, 0)).forEach { game.play(it) }
        assertEquals(Status.WON, game.state.status)
        assertFalse(game.canUndo)
        assertEquals(3, game.stars())
        game.useHint()
        assertEquals(1, game.stars())
        game.restart()
        assertEquals(SavedRun(), game.snapshot())
        assertEquals(Status.PLAYING, game.state.status)
    }

    @Test
    fun `une sauvegarde se rejoue et s'arrete au premier coup impossible`() {
        val saved = SavedRun(listOf(Move(1, 3), Move(3, 4), Move(0, 4)), undos = 2, hints = 1)
        val game = GameSession(BALANCE, saved)
        assertEquals(listOf(Move(1, 3)), game.moves)
        assertEquals(2, game.undos)
        assertEquals(1, game.hints)
        assertTrue(game.canUndo)
    }

    @Test
    fun `l'indice explique son coup`() {
        val stack = Rules.initial(STACK)
        val first = assertIs<Hint.Play>(GameSession.hintFor(stack))
        assertTrue(first.move in Rules.moves(stack))
        assertEquals(HintReason.SWING, GameSession.explain(stack, Move(1, 4)).let { (it as Hint.Play).reason })
        val hanging = stack.play(1 to 4)
        assertEquals(Hint.Play(Move(3, 1), HintReason.DROP, 1), GameSession.explain(hanging, Move(3, 1)))
        val balance = Rules.initial(BALANCE)
        assertEquals(Hint.Play(Move(1, 3), HintReason.ROOM, null), GameSession.explain(balance, Move(1, 3)))
    }

    @Test
    fun `l'indice dit d'annuler dans une impasse et se tait sinon`() {
        assertEquals(Hint.Undo, GameSession.hintFor(Rules.initial(DEADLOCK)))
        assertEquals(Hint.None, GameSession.hintFor(Rules.initial(DEADLOCK).play(0 to 3)))
        assertEquals(Hint.None, GameSession.hintFor(Rules.initial(Campaign.level(60)), budget = 1))
    }
}
