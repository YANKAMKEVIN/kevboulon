package dev.kevin.kevboulon.domain

import dev.kevin.kevboulon.BLOCKED_PAIR
import dev.kevin.kevboulon.THREE_FREE
import dev.kevin.kevboulon.domain.generator.Difficulty
import dev.kevin.kevboulon.domain.generator.GenParams
import dev.kevin.kevboulon.domain.generator.LevelGenerator
import dev.kevin.kevboulon.domain.model.Dir
import dev.kevin.kevboulon.domain.model.Level
import dev.kevin.kevboulon.domain.rules.Rules
import dev.kevin.kevboulon.domain.solver.Solver
import dev.kevin.kevboulon.domain.solver.Verdict
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GeneratorTest {
    private val params = GenParams(6, 6, buses = 9, dests = 4, slots = 4, window = 3, longRatio = 0.3, stalls = 2, minLayers = 2)

    @Test
    fun `meme graine meme niveau`() {
        assertEquals(LevelGenerator.generate(params, 42), LevelGenerator.generate(params, 42))
        assertNotEquals(LevelGenerator.generate(params, 42), LevelGenerator.generate(params, 43))
    }

    @Test
    fun `les niveaux generes sont coherents et gagnables`() {
        for (seed in 1L..60L) {
            val level = LevelGenerator.generate(params, seed)
            assertNull(Rules.validate(level), "graine $seed")
            assertEquals(params.buses, level.buses.size)
            assertEquals(params.stalls, level.blocks.size)
            assertEquals(params.dests, level.dests.size)
            assertTrue(LevelGenerator.layers(level) >= 1)
            assertEquals(Verdict.WINNABLE, Solver.solve(Rules.initial(level)).verdict, "graine $seed")
        }
    }

    @Test
    fun `le mystere et le nombre de places suivent les parametres`() {
        val level = LevelGenerator.generate(params.copy(mystery = true, slots = 5, window = 5), 3)
        assertTrue(level.mystery)
        assertEquals(5, level.slots)
    }

    @Test
    fun `les parametres impossibles sont refuses`() {
        assertFailsWith<IllegalArgumentException> { LevelGenerator.generate(params.copy(window = 9), 1) }
        assertFailsWith<IllegalArgumentException> { LevelGenerator.generate(params.copy(dests = 0), 1) }
        assertFailsWith<IllegalStateException> { LevelGenerator.generate(params.copy(width = 3, height = 3, buses = 12), 1) }
    }

    @Test
    fun `les couches comptent les vagues de sortie`() {
        assertEquals(2, LevelGenerator.layers(BLOCKED_PAIR))
        assertEquals(1, LevelGenerator.layers(THREE_FREE))
        assertEquals(0, LevelGenerator.layers(Level(3, 3, emptyList(), emptyList(), 2)))
        val faceToFace =
            BLOCKED_PAIR.copy(buses = listOf(BLOCKED_PAIR.buses[0], BLOCKED_PAIR.buses[1].copy(x = 2, y = 2, dir = Dir.W)))
        assertEquals(0, LevelGenerator.layers(faceToFace))
    }

    @Test
    fun `rejouer une suite de coups dit si elle gagne`() {
        assertTrue(LevelGenerator.replays(THREE_FREE, listOf(2, 1, 0)))
        assertFalse(LevelGenerator.replays(THREE_FREE, listOf(0, 1, 2)))
        assertFalse(LevelGenerator.replays(BLOCKED_PAIR, listOf(0)))
    }

    @Test
    fun `le taux de reussite au hasard distingue facile et difficile`() {
        assertEquals(1.0, Difficulty.randomWinRate(BLOCKED_PAIR, 50, 1))
        val rate = Difficulty.randomWinRate(THREE_FREE, 600, 1)
        // Quatre des six ordres gagnent ; les deux autres remplissent le quai avant le Marché.
        assertTrue(rate in 0.58..0.75, "taux $rate")
    }
}
