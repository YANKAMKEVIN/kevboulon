package dev.kevin.kevboulon.domain

import dev.kevin.kevboulon.BLOCKED_PAIR
import dev.kevin.kevboulon.THREE_FREE
import dev.kevin.kevboulon.domain.campaign.Campaign
import dev.kevin.kevboulon.domain.generator.LevelGenerator
import dev.kevin.kevboulon.domain.rules.Rules
import dev.kevin.kevboulon.domain.solver.Solver
import dev.kevin.kevboulon.domain.solver.Verdict
import dev.kevin.kevboulon.play
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SolverTest {
    @Test
    fun `trouve une solution qui suit la file`() {
        val solution = Solver.solve(Rules.initial(THREE_FREE))
        assertEquals(Verdict.WINNABLE, solution.verdict)
        assertEquals(listOf(2, 1, 0), solution.moves)
    }

    @Test
    fun `une partie gagnee ou perdue est jugee sans recherche`() {
        assertEquals(Verdict.WINNABLE, Solver.solve(Rules.initial(BLOCKED_PAIR).play(1, 0)).verdict)
        assertEquals(Verdict.DEAD, Solver.solve(Rules.initial(THREE_FREE).play(0, 1)).verdict)
    }

    @Test
    fun `reconnait une impasse avant la defaite`() {
        // Plage d'abord : il attend à quai, il ne reste qu'une place pour faire passer Marché puis Village.
        val state = Rules.initial(THREE_FREE).play(0)
        val solution = Solver.solve(state)
        assertEquals(Verdict.WINNABLE, solution.verdict)
        assertEquals(listOf(2, 1), solution.moves)
        val slots1 = THREE_FREE.copy(slots = 1)
        assertEquals(Verdict.DEAD, Solver.solve(Rules.initial(slots1).play(0)).verdict)
    }

    @Test
    fun `sans budget la recherche ne conclut pas`() {
        assertEquals(Verdict.UNKNOWN, Solver.solve(Rules.initial(Campaign.level(40)), budget = 1).verdict)
    }

    @Test
    fun `la solution trouvee gagne vraiment`() {
        for (number in listOf(5, 17, 33, 48, 60)) {
            val level = Campaign.level(number)
            val solution = Solver.solve(Rules.initial(level))
            assertEquals(Verdict.WINNABLE, solution.verdict, "niveau $number")
            assertTrue(LevelGenerator.replays(level, solution.moves), "niveau $number")
        }
    }
}
