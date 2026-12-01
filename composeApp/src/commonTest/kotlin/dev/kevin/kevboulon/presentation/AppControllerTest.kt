package dev.kevin.kevboulon.presentation

import dev.kevin.kevboulon.domain.usecase.ObserveProgressUseCase
import dev.kevin.kevboulon.presentation.feedback.Sounds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AppControllerTest {
    private val repo = FakeProgressRepository()
    private val sounds = RecordingSounds()
    private val haptics = RecordingHaptics()
    private val feedback = feedbackFor(repo, sounds, haptics)
    private val controller = AppController(ObserveProgressUseCase(repo), feedback, sounds)

    @Test
    fun `charge toute la banque de sons - un fichier manquant n'empeche rien`() =
        runTest {
            controller.loadSounds { path ->
                if (path.endsWith("${Sounds.VICTORY}.wav")) error("absent") else path.encodeToByteArray()
            }
            assertTrue(controller.isLoaded)
            assertEquals(Sounds.ALL.size - 1, sounds.loaded.size)
            assertEquals("files/sons/prise.wav", sounds.loaded[Sounds.PICK]?.decodeToString())
        }

    @Test
    fun `la musique suit le reglage de volume et se coupe a zero`() =
        runTest(UnconfinedTestDispatcher()) {
            val job = launch { controller.followMusic() }
            assertEquals(Sounds.MUSIC, sounds.looping?.first)
            repo.update { it.copy(settings = it.settings.copy(music = 0.0)) }
            assertNull(sounds.looping)
            repo.update { it.copy(settings = it.settings.copy(music = 0.3)) }
            assertEquals(0.3f, sounds.looping?.second)
            job.cancel()
        }

    @Test
    fun `l'arriere-plan suspend le son`() {
        controller.onBackground(true)
        assertTrue(sounds.suspended)
        controller.onBackground(false)
        assertFalse(sounds.suspended)
        controller.uiTap()
        assertEquals(Sounds.UI, sounds.played.last())
    }

    @Test
    fun `chaque evenement du plateau a son bruit et sa vibration`() {
        feedback.pick()
        feedback.unscrew()
        feedback.swing()
        feedback.fall(2)
        feedback.fall(99)
        feedback.screw()
        feedback.blocked()
        feedback.undo()
        feedback.hint()
        feedback.win()
        feedback.lose()
        feedback.star(1)
        feedback.chest()
        assertEquals(
            listOf(
                Sounds.PICK,
                Sounds.UNSCREW,
                Sounds.SWING,
                Sounds.fall(2),
                Sounds.fall(Sounds.FALL_STEPS - 1),
                Sounds.SCREW,
                Sounds.BLOCKED,
                Sounds.UNDO,
                Sounds.HINT,
                Sounds.VICTORY,
                Sounds.DEFEAT,
                Sounds.star(1),
                Sounds.CHEST,
            ),
            sounds.played,
        )
        assertEquals(sounds.played.size, haptics.calls.size)
    }

    @Test
    fun `sans vibrations seuls les sons restent`() {
        repo.update { it.copy(settings = it.settings.copy(haptics = false)) }
        feedback.pick()
        feedback.win()
        feedback.ui()
        assertEquals(3, sounds.played.size)
        assertTrue(haptics.calls.isEmpty())
    }

    @Test
    fun `tous les sons de la banque ont un nom distinct`() {
        assertEquals(Sounds.ALL.size, Sounds.ALL.toSet().size)
    }
}
