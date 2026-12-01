package dev.kevin.kevboulon.domain

import dev.kevin.kevboulon.domain.campaign.Campaign
import dev.kevin.kevboulon.domain.campaign.Daily
import dev.kevin.kevboulon.domain.campaign.Feature
import dev.kevin.kevboulon.domain.campaign.Lesson
import dev.kevin.kevboulon.domain.campaign.LevelCode
import dev.kevin.kevboulon.domain.generator.LevelGenerator
import dev.kevin.kevboulon.domain.model.Status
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

class CampaignTest {
    private val lengths: List<Int> by lazy {
        (1..Campaign.LEVELS).map { n ->
            val level = Campaign.level(n)
            assertNull(Rules.validate(level), "niveau $n")
            val solution = Solver.solve(Rules.initial(level), LevelGenerator.MAX_STATES)
            assertEquals(Verdict.WINNABLE, solution.verdict, "niveau $n")
            solution.moves.size
        }
    }

    @Test
    fun `les 60 niveaux de la route sont coherents et gagnables`() {
        assertEquals(Campaign.LEVELS, lengths.size)
        assertEquals(listOf(1, 2, 4), lengths.take(3))
        assertTrue(lengths.all { it >= 1 })
    }

    @Test
    fun `la difficulte monte d'atelier en atelier`() {
        val means = lengths.chunked(Campaign.STAGE).map { it.average() }
        assertEquals(Campaign.STAGES, means.size)
        means.zipWithNext().forEach { (a, b) -> assertTrue(b > a, "$means") }
        assertTrue(lengths.last() >= 12)
    }

    @Test
    fun `les nouveautes arrivent a leur niveau et pas avant`() {
        val levels = (1..Campaign.LEVELS).map { Campaign.level(it) }
        val middle = levels.indexOfFirst { l -> l.planks.any { it.holes.size > 2 } } + 1
        val long = levels.indexOfFirst { l -> l.planks.any { it.length > 2 } } + 1
        assertEquals(Feature.MIDDLE_HOLES.level, middle)
        val hidden =
            levels.indexOfFirst { l ->
                l.holes.withIndex().any { (i, c) ->
                    i !in l.bolts &&
                        l.planks.none { p -> p.start.rankOf(c, p.length)?.let { it in p.holes } == true } &&
                        l.planks.any { p -> p.start.rankOf(c, p.length) != null }
                }
            } + 1
        assertEquals(Feature.LONG_PLANKS.level, long)
        assertEquals(Feature.HIDDEN_HOLES.level, hidden)
        assertTrue(levels.all { it.planks.size <= 8 && it.width <= 7 })
        assertEquals(Feature.MIDDLE_HOLES, Campaign.unlockedAt(12))
        assertNull(Campaign.unlockedAt(11))
    }

    @Test
    fun `une regle par niveau au debut`() {
        assertEquals(Lesson.MOVE, Campaign.lesson(1))
        assertEquals(Lesson.SWING, Campaign.lesson(2))
        assertEquals(Lesson.HIDDEN, Campaign.lesson(3))
        assertEquals(Lesson.UNDO, Campaign.lesson(4))
        assertNull(Campaign.lesson(5))
        val first = Rules.initial(Campaign.level(1))
        assertEquals(1, first.remaining)
        assertEquals(1, Rules.moves(first).size)
        val third = Rules.initial(Campaign.level(3))
        assertTrue(Rules.hider(third, 2) != null)
    }

    @Test
    fun `ateliers coffres et niveaux corses`() {
        assertEquals(0, Campaign.stage(1))
        assertEquals(5, Campaign.stage(60))
        assertEquals(5, Campaign.stage(200))
        assertFalse(Campaign.isHard(5))
        assertTrue(Campaign.isHard(10))
        assertTrue(Campaign.isHard(15))
        assertFalse(Campaign.isHard(3))
        assertEquals(9, Campaign.toNextChest(1))
        assertEquals(10, Campaign.toNextChest(10))
        assertEquals(2, Campaign.chests(25))
        assertEquals(6, Campaign.chests(400))
        assertEquals(3_000L, Campaign.seed(3))
        assertFailsWith<IllegalArgumentException> { Campaign.level(0) }
    }

    @Test
    fun `les parametres suivent la courbe`() {
        assertEquals(0.0, Campaign.params(4).middle)
        assertEquals(0.0, Campaign.params(5).middle)
        assertEquals(Campaign.params(14).planks + 1, Campaign.params(15).planks)
        assertTrue(Campaign.params(15).minDead > Campaign.params(14).minDead)
        assertTrue(Campaign.params(9).minMoves > Campaign.params(1).minMoves)
        assertNotEquals(Campaign.params(61), Campaign.params(62))
        assertEquals(Campaign.params(61), Campaign.params(63))
    }

    @Test
    fun `apres la route les niveaux sont generes sans fin`() {
        val level = Campaign.level(61)
        assertEquals(level, Campaign.level(61))
        assertNull(Rules.validate(level))
        assertEquals(Verdict.WINNABLE, Solver.solve(Rules.initial(level)).verdict)
    }

    @Test
    fun `le code d'un niveau se relit a l'identique`() {
        (1..Campaign.LEVELS step 7).forEach { n ->
            val level = Campaign.level(n)
            assertEquals(level, LevelCode.decode(LevelCode.encode(level)))
        }
        val empty = Campaign.level(1).copy(bolts = emptySet())
        assertEquals(empty, LevelCode.decode(LevelCode.encode(empty)))
    }

    @Test
    fun `l'atelier du jour est le meme pour tous et gagnable`() {
        val level = Daily.level(20_800)
        assertEquals(level, Daily.level(20_800))
        assertNotEquals(level, Daily.level(20_801))
        val start = Rules.initial(level)
        assertEquals(Status.PLAYING, start.status)
        assertEquals(Verdict.WINNABLE, Solver.solve(start).verdict)
    }

    @Test
    fun `la serie du jour avance tient ou retombe`() {
        assertEquals(3, Daily.nextStreak(10, 9, 2))
        assertEquals(2, Daily.nextStreak(10, 10, 2))
        assertEquals(1, Daily.nextStreak(10, 5, 2))
        assertEquals(2, Daily.liveStreak(10, 9, 2))
        assertEquals(0, Daily.liveStreak(10, 7, 2))
    }
}
