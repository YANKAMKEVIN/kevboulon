package dev.kevin.kevboulon.domain

import dev.kevin.kevboulon.BALANCE
import dev.kevin.kevboulon.DEADLOCK
import dev.kevin.kevboulon.domain.campaign.Campaign
import dev.kevin.kevboulon.domain.generator.Analysis
import dev.kevin.kevboulon.domain.generator.Analyzer
import dev.kevin.kevboulon.domain.generator.GenParams
import dev.kevin.kevboulon.domain.generator.LevelGenerator
import dev.kevin.kevboulon.domain.rules.Rules
import dev.kevin.kevboulon.domain.solver.Solver
import dev.kevin.kevboulon.domain.solver.Verdict
import dev.kevin.kit.random.Mulberry32
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GeneratorTest {
    private val params = GenParams(5, 6, planks = 3, middle = 0.5, minMoves = 5, maxMoves = 7, minDead = 0.2, jam = 4)

    @Test
    fun `meme graine meme niveau valide et gagnable`() {
        val a = LevelGenerator.generate(params, 7)
        assertEquals(a, LevelGenerator.generate(params, 7))
        assertNotEquals(a, LevelGenerator.generate(params, 8))
        assertNull(Rules.validate(a))
        assertEquals(3, a.planks.size)
        assertEquals(Verdict.WINNABLE, Solver.solve(Rules.initial(a)).verdict)
        val analysis = Analyzer.analyse(a)
        assertEquals(0.0, LevelGenerator.gap(analysis, params))
        assertEquals(analysis.minMoves, Solver.solve(Rules.initial(a)).moves.size)
    }

    @Test
    fun `l'atelier genere est physiquement coherent`() {
        repeat(20) { seed ->
            val level = LevelGenerator.build(params.copy(hidden = 1), Mulberry32(seed.toLong())) ?: return@repeat
            assertNull(Rules.validate(level), "graine $seed")
            assertTrue(level.planks.all { p -> p.holes.all { level.holeAt(p.start.at(it)) != null } })
            assertEquals(
                level.planks.size,
                level.planks
                    .map { it.pattern }
                    .toSet()
                    .size,
            )
        }
    }

    @Test
    fun `l'ecart mesure la distance a la difficulte visee`() {
        val target = GenParams(4, 5, planks = 2, minMoves = 3, maxMoves = 5, minDead = 0.3)
        assertEquals(0.0, LevelGenerator.gap(Analysis(Verdict.WINNABLE, 4, deadShare = 0.5), target))
        assertEquals(2.0, LevelGenerator.gap(Analysis(Verdict.WINNABLE, 1, deadShare = 0.5), target))
        assertEquals(3.0, LevelGenerator.gap(Analysis(Verdict.WINNABLE, 8, deadShare = 0.5), target))
        assertEquals(1.0, LevelGenerator.gap(Analysis(Verdict.WINNABLE, 4, deadShare = 0.2), target), 1e-9)
    }

    @Test
    fun `hors de portee on garde le plus proche essaye`() {
        val far = params.copy(minMoves = 40, maxMoves = 50)
        val level = LevelGenerator.generate(far, 3, tries = 12)
        assertEquals(Verdict.WINNABLE, Solver.solve(Rules.initial(level)).verdict)
    }

    @Test
    fun `des parametres impossibles sont refuses`() {
        assertFailsWith<IllegalArgumentException> { LevelGenerator.generate(params.copy(planks = 0), 1) }
        assertFailsWith<IllegalArgumentException> { LevelGenerator.generate(params.copy(minLen = 3, maxLen = 2), 1) }
        assertFailsWith<IllegalStateException> { LevelGenerator.generate(GenParams(2, 2, planks = 3), 1, tries = 3) }
    }

    @Test
    fun `l'analyse mesure impasses pieges et plus courte victoire`() {
        val balance = Analyzer.analyse(BALANCE)
        assertEquals(Verdict.WINNABLE, balance.verdict)
        assertEquals(3, balance.minMoves)
        assertTrue(balance.deadShare > 0.0 && balance.deadShare < 1.0)
        val trap = Analyzer.analyse(Campaign.level(4))
        assertEquals(4, trap.minMoves)
        assertEquals(2, trap.traps)
        assertEquals(18, trap.states)
        assertEquals(Verdict.DEAD, Analyzer.analyse(DEADLOCK).verdict)
        assertEquals(Verdict.UNKNOWN, Analyzer.analyse(BALANCE, budget = 2).verdict)
        assertEquals(Verdict.WINNABLE, Analyzer.analyse(BALANCE.copy(planks = emptyList(), bolts = emptySet())).verdict)
        assertEquals(Verdict.DEAD, Analyzer.analyse(BALANCE.copy(bolts = setOf(0, 1, 2, 3, 4))).verdict)
    }

    @Test
    fun `le melange est une permutation reproductible`() {
        val items = (0 until 10).toList()
        val a = LevelGenerator.shuffled(items, Mulberry32(5))
        assertEquals(a, LevelGenerator.shuffled(items, Mulberry32(5)))
        assertEquals(items, a.sorted())
    }
}
