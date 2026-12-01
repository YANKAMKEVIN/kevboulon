package dev.kevin.kevboulon.domain

import dev.kevin.kevboulon.domain.campaign.Campaign
import dev.kevin.kevboulon.domain.campaign.Daily
import dev.kevin.kevboulon.domain.campaign.Feature
import dev.kevin.kevboulon.domain.campaign.Lesson
import dev.kevin.kevboulon.domain.generator.Difficulty
import dev.kevin.kevboulon.domain.rules.Rules
import dev.kevin.kevboulon.domain.solver.Solver
import dev.kevin.kevboulon.domain.solver.Verdict
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CampaignTest {
    @Test
    fun `les soixante niveaux sont coherents et gagnables`() {
        for (number in 1..Campaign.LEVELS) {
            val level = Campaign.level(number)
            assertNull(Rules.validate(level), "niveau $number")
            assertEquals(Verdict.WINNABLE, Solver.solve(Rules.initial(level)).verdict, "niveau $number")
            // Cibles de jeu d'au moins 44 dp sur un écran de 360 dp : sept colonnes au plus.
            assertTrue(level.width <= 7 && level.height <= 8, "niveau $number")
            assertTrue(level.slots in 2..6, "niveau $number")
        }
    }

    @Test
    fun `le premier niveau se gagne en un geste`() {
        val level = Campaign.level(1)
        assertEquals(1, level.buses.size)
        assertEquals(Lesson.TAP, Campaign.lesson(1))
        assertEquals(listOf(0), Solver.solve(Rules.initial(level)).moves)
    }

    @Test
    fun `chaque lecon arrive une fois dans l'ordre`() {
        assertEquals(listOf(Lesson.TAP, Lesson.BLOCKED, Lesson.QUEUE, Lesson.UNDO, null), (1..5).map(Campaign::lesson))
    }

    @Test
    fun `la difficulte monte de gare en gare`() {
        val byStage =
            (0 until Campaign.STAGES).map { stage ->
                (1..Campaign.STAGE)
                    .map { Difficulty.randomWinRate(Campaign.level(stage * Campaign.STAGE + it), 200, 11) }
                    .average()
            }
        for (i in 1 until byStage.size) assertTrue(byStage[i] < byStage[i - 1], "gares ${i - 1} et $i : $byStage")
        assertTrue(byStage.first() > 0.7 && byStage.last() < 0.1, "$byStage")
    }

    @Test
    fun `les niveaux corses sont plus durs que leur voisin`() {
        var harder = 0
        val hard = (1..Campaign.LEVELS).filter(Campaign::isHard)
        for (number in hard) {
            val rate = Difficulty.randomWinRate(Campaign.level(number), 300, 5)
            val before = Difficulty.randomWinRate(Campaign.level(number - 1), 300, 5)
            if (rate < before) harder++
        }
        assertEquals(11, hard.size)
        assertTrue(harder >= hard.size - 2, "$harder sur ${hard.size}")
    }

    @Test
    fun `les nouveautes apparaissent au niveau annonce`() {
        assertTrue((1 until Feature.LONG_BUS.level).all { n -> Campaign.level(n).buses.all { it.len == 2 } })
        assertTrue((1 until Feature.STALLS.level).all { Campaign.level(it).blocks.isEmpty() })
        assertTrue((1 until Feature.MYSTERY.level).none { Campaign.level(it).mystery })
        assertTrue(Campaign.level(Feature.LONG_BUS.level).buses.any { it.len == 3 })
        assertTrue(Campaign.level(Feature.STALLS.level).blocks.isNotEmpty())
        assertTrue(Campaign.level(Feature.MYSTERY.level).mystery)
        assertEquals(Feature.STALLS, Campaign.unlockedAt(21))
        assertNull(Campaign.unlockedAt(22))
    }

    @Test
    fun `gares coffres et niveaux corses`() {
        assertEquals(0, Campaign.stage(1))
        assertEquals(0, Campaign.stage(10))
        assertEquals(1, Campaign.stage(11))
        assertEquals(5, Campaign.stage(60))
        assertEquals(5, Campaign.stage(75))
        assertFalse(Campaign.isHard(5))
        assertTrue(Campaign.isHard(10))
        assertTrue(Campaign.isHard(15))
        assertFalse(Campaign.isHard(16))
        assertEquals(9, Campaign.toNextChest(1))
        assertEquals(1, Campaign.toNextChest(9))
        assertEquals(10, Campaign.toNextChest(10))
        assertEquals(0, Campaign.chests(9))
        assertEquals(1, Campaign.chests(10))
        assertEquals(6, Campaign.chests(200))
    }

    @Test
    fun `la route continue apres le dernier niveau`() {
        for (number in listOf(61, 62, 100, 365)) {
            val level = Campaign.level(number)
            assertNull(Rules.validate(level))
            assertEquals(Verdict.WINNABLE, Solver.solve(Rules.initial(level)).verdict, "niveau $number")
        }
        assertFailsWith<IllegalArgumentException> { Campaign.level(0) }
    }

    @Test
    fun `le depart du jour est le meme pour tous et gagnable chaque jour`() {
        assertEquals(Daily.level(20_800), Daily.level(20_800))
        for (day in 20_800L until 20_860L) {
            val level = Daily.level(day)
            assertNull(Rules.validate(level), "jour $day")
            assertEquals(Verdict.WINNABLE, Solver.solve(Rules.initial(level)).verdict, "jour $day")
        }
    }

    @Test
    fun `la serie avance d'un jour sur l'autre et tombe apres un jour saute`() {
        assertEquals(1, Daily.nextStreak(100, -1, 0))
        assertEquals(4, Daily.nextStreak(100, 99, 3))
        assertEquals(3, Daily.nextStreak(100, 100, 3))
        assertEquals(1, Daily.nextStreak(100, 97, 3))
        assertEquals(3, Daily.liveStreak(100, 99, 3))
        assertEquals(3, Daily.liveStreak(100, 100, 3))
        assertEquals(0, Daily.liveStreak(101, 99, 3))
    }
}
