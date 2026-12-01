package dev.kevin.kevboulon.domain

import dev.kevin.kevboulon.BALANCE
import dev.kevin.kevboulon.DEADLOCK
import dev.kevin.kevboulon.STACK
import dev.kevin.kevboulon.domain.campaign.Campaign
import dev.kevin.kevboulon.domain.model.MoveResult
import dev.kevin.kevboulon.domain.model.Status
import dev.kevin.kevboulon.domain.rules.Rules
import dev.kevin.kevboulon.domain.solver.Solver
import dev.kevin.kevboulon.domain.solver.Verdict
import dev.kevin.kevboulon.domain.solver.key
import dev.kevin.kevboulon.play
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class SolverTest {
    @Test
    fun `le solveur trouve la plus courte victoire et elle se rejoue`() {
        val start = Rules.initial(STACK)
        val solution = Solver.solve(start)
        assertEquals(Verdict.WINNABLE, solution.verdict)
        assertEquals(4, solution.moves.size)
        val end = solution.moves.fold(start) { s, m -> (Rules.move(s, m) as MoveResult.Moved).state }
        assertEquals(Status.WON, end.status)
        assertEquals(3, Solver.solve(Rules.initial(BALANCE)).moves.size)
    }

    @Test
    fun `une position sans issue est reconnue`() {
        val start = Rules.initial(DEADLOCK)
        assertEquals(Status.PLAYING, start.status)
        assertEquals(Verdict.DEAD, Solver.solve(start).verdict)
        val lost = start.play(0 to 3)
        assertEquals(Status.LOST, lost.status)
        assertEquals(Verdict.DEAD, Solver.solve(lost).verdict)
        val won = Rules.initial(BALANCE).play(1 to 3, 0 to 4, 2 to 0)
        assertEquals(Verdict.WINNABLE, Solver.solve(won).verdict)
        assertTrue(Solver.solve(won).moves.isEmpty())
    }

    @Test
    fun `au-dela du budget le verdict reste inconnu`() {
        val solution = Solver.solve(Rules.initial(Campaign.level(60)), budget = 2)
        assertEquals(Verdict.UNKNOWN, solution.verdict)
        assertEquals(3, solution.nodes)
    }

    @Test
    fun `les boulons ranges hors d'atteinte ne comptent que par leur nombre`() {
        val start = Rules.initial(BALANCE)
        // Les trous (3,3) et (0,4) sont hors de portée de la planche : y ranger un boulon revient au même.
        assertEquals(start.play(1 to 3).key(), start.play(1 to 4).key())
        assertNotEquals(start.play(1 to 3).key(), start.play(0 to 3).key())
        assertEquals(6, Rules.moves(start).size)
        assertEquals(3, Rules.searchMoves(start).size)
    }
}
