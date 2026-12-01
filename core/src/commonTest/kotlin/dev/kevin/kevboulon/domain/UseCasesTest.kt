package dev.kevin.kevboulon.domain

import dev.kevin.kevboulon.FakeProgressRepository
import dev.kevin.kevboulon.domain.model.Move
import dev.kevin.kevboulon.domain.model.Progress
import dev.kevin.kevboulon.domain.session.SavedRun
import dev.kevin.kevboulon.domain.usecase.ObserveProgressUseCase
import dev.kevin.kevboulon.domain.usecase.RecordDailyWinUseCase
import dev.kevin.kevboulon.domain.usecase.RecordWinUseCase
import dev.kevin.kevboulon.domain.usecase.ResetProgressUseCase
import dev.kevin.kevboulon.domain.usecase.SaveDailyRunUseCase
import dev.kevin.kevboulon.domain.usecase.SaveRunUseCase
import dev.kevin.kevboulon.domain.usecase.TodayUseCase
import dev.kevin.kevboulon.domain.usecase.UpdateSettingsUseCase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UseCasesTest {
    private val repo = FakeProgressRepository()
    private val progress get() = ObserveProgressUseCase(repo)().value

    @Test
    fun `la partie en cours est gardee puis effacee`() {
        val save = SaveRunUseCase(repo)
        assertTrue(save(SavedRun(listOf(Move(1, 2)))))
        assertEquals(SavedRun(listOf(Move(1, 2))), progress.run)
        save(SavedRun(emptyList(), undos = 3))
        assertNull(progress.run)
        save(SavedRun(listOf(Move(1, 0))))
        save(null)
        assertNull(progress.run)
    }

    @Test
    fun `gagner ouvre le niveau suivant et efface la partie en cours`() {
        SaveRunUseCase(repo)(SavedRun(listOf(Move(0, 1))))
        RecordWinUseCase(repo)(1, 3)
        assertEquals(2, progress.level)
        assertEquals(listOf(3), progress.stars)
        assertNull(progress.run)
        // Une victoire sur un autre niveau que le niveau courant ne compte pas deux fois.
        RecordWinUseCase(repo)(1, 2)
        assertEquals(2, progress.level)
        RecordWinUseCase(repo)(2, 9)
        assertEquals(listOf(3, 3), progress.stars)
    }

    @Test
    fun `le depart du jour garde sa partie et fait avancer la serie`() {
        SaveDailyRunUseCase(repo)(100, SavedRun(listOf(Move(4, 5))))
        assertEquals(100, progress.daily.runDay)
        assertEquals(SavedRun(listOf(Move(4, 5))), progress.daily.run)
        val win = RecordDailyWinUseCase(repo)
        win(100)
        assertNull(progress.daily.run)
        assertEquals(1, progress.daily.streak)
        win(100)
        assertEquals(1, progress.daily.streak)
        win(101)
        win(102)
        assertEquals(3, progress.daily.streak)
        win(110)
        assertEquals(1, progress.daily.streak)
        assertEquals(3, progress.daily.bestStreak)
        assertEquals(110, progress.daily.lastWin)
        SaveDailyRunUseCase(repo)(111, null)
        assertEquals(111, progress.daily.runDay)
    }

    @Test
    fun `les reglages changent et survivent a l'effacement de la progression`() {
        UpdateSettingsUseCase(repo)() { it.copy(music = 0.0, haptics = false) }
        RecordWinUseCase(repo)(1, 3)
        ResetProgressUseCase(repo)()
        assertEquals(1, progress.level)
        assertEquals(0.0, progress.settings.music)
        assertFalse(progress.settings.haptics)
    }

    @Test
    fun `une ecriture refusee est signalee`() {
        val full = FakeProgressRepository(Progress(), fail = true)
        assertFalse(SaveRunUseCase(full)(SavedRun(listOf(Move(1, 0)))))
    }

    @Test
    fun `le jour vient du calendrier fourni`() {
        assertEquals(20_800L, TodayUseCase { 20_800L }())
    }
}
