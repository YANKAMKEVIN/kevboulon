package dev.kevin.kevboulon.game

import dev.kevin.kevboulon.FakeProgressRepository
import dev.kevin.kevboulon.domain.campaign.Campaign
import dev.kevin.kevboulon.domain.campaign.Daily
import dev.kevin.kevboulon.domain.campaign.Feature
import dev.kevin.kevboulon.domain.campaign.Lesson
import dev.kevin.kevboulon.domain.model.Blocker
import dev.kevin.kevboulon.domain.model.DailyProgress
import dev.kevin.kevboulon.domain.model.GameState
import dev.kevin.kevboulon.domain.model.LossReason
import dev.kevin.kevboulon.domain.model.MoveResult
import dev.kevin.kevboulon.domain.model.Progress
import dev.kevin.kevboulon.domain.model.Status
import dev.kevin.kevboulon.domain.rules.Rules
import dev.kevin.kevboulon.domain.session.Hint
import dev.kevin.kevboulon.domain.session.SavedRun
import dev.kevin.kevboulon.domain.solver.Solver
import dev.kevin.kevboulon.domain.solver.Verdict
import dev.kevin.kevboulon.domain.usecase.ObserveProgressUseCase
import dev.kevin.kevboulon.domain.usecase.RecordDailyWinUseCase
import dev.kevin.kevboulon.domain.usecase.RecordWinUseCase
import dev.kevin.kevboulon.domain.usecase.SaveDailyRunUseCase
import dev.kevin.kevboulon.domain.usecase.SaveRunUseCase
import dev.kevin.kevboulon.scene.BusPhase
import dev.kevin.kevboulon.scene.Timing
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Enregistre les sons demandés, dans l'ordre. */
private class RecordingFeedback : BoardFeedback {
    val log = ArrayList<String>()

    override fun exit() = log.add("exit").let { }

    override fun hop(step: Int) = log.add("hop$step").let { }

    override fun depart() = log.add("depart").let { }

    override fun blocked() = log.add("blocked").let { }

    override fun undo() = log.add("undo").let { }

    override fun hint() = log.add("hint").let { }

    override fun win() = log.add("win").let { }

    override fun lose() = log.add("lose").let { }
}

@OptIn(ExperimentalCoroutinesApi::class)
class GameControllerTest {
    private val feedback = RecordingFeedback()

    private fun TestScope.controller(
        mode: GameMode,
        repo: FakeProgressRepository = FakeProgressRepository(),
        timing: Timing = Timing.INSTANT,
    ): GameController {
        val deps =
            GameDeps(
                ObserveProgressUseCase(repo),
                SaveRunUseCase(repo),
                SaveDailyRunUseCase(repo),
                RecordWinUseCase(repo),
                RecordDailyWinUseCase(repo),
                feedback,
                timing,
                clock = { currentTime },
                solver = StandardTestDispatcher(testScheduler),
            )
        return GameController(mode, deps, backgroundScope).also { settle() }
    }

    /** Laisse passer assez de temps pour toutes les animations et recherches (y compris en tâche de fond). */
    private fun TestScope.settle() {
        advanceTimeBy(60_000)
        runCurrent()
    }

    private fun TestScope.tap(
        c: GameController,
        vararg ids: Int,
    ) {
        ids.forEach { c.onEvent(GameEvent.BusTapped(it)) }
        settle()
    }

    @Test
    fun `le premier niveau montre le minibus a toucher et se gagne en un geste`() =
        runTest {
            val repo = FakeProgressRepository()
            val c = controller(GameMode.Route(1), repo)
            assertEquals(Lesson.TAP, c.state.value.lesson)
            assertEquals(0, c.state.value.pointAt)
            assertEquals(Feature.LONG_BUS, c.state.value.upcoming)
            tap(c, 0)
            val won = assertIs<Overlay.Won>(c.state.value.overlay)
            assertEquals(3, won.stars)
            assertEquals(9, won.toChest)
            assertEquals(-1, won.chest)
            assertEquals(2, repo.progress.value.level)
            assertNull(repo.progress.value.run)
            assertEquals(listOf("exit", "hop0", "hop1", "hop2", "hop3", "depart", "win"), feedback.log)
        }

    @Test
    fun `un minibus bloque le dit et rien ne change`() =
        runTest {
            val c = controller(GameMode.Route(2))
            assertEquals(1, c.state.value.pointAt)
            tap(c, 0)
            assertEquals(BlockedTap(0, Blocker.ByBus(1), 1), c.state.value.blocked)
            tap(c, 0)
            assertEquals(
                2,
                c.state.value.blocked
                    ?.stamp,
            )
            assertEquals(listOf("blocked", "blocked"), feedback.log)
            assertFalse(c.state.value.canUndo)
            tap(c, 1)
            assertNull(c.state.value.blocked)
            assertEquals(0, c.state.value.pointAt)
        }

    @Test
    fun `chaque coup est sauvegarde et la partie reprend`() =
        runTest {
            val repo = FakeProgressRepository(Progress(level = 3, stars = listOf(3, 3)))
            val c = controller(GameMode.Route(3), repo)
            tap(c, 2)
            assertEquals(SavedRun(listOf(2)), repo.progress.value.run)
            val again = controller(GameMode.Route(3), repo)
            assertEquals(4, again.state.value.game.served)
            assertTrue(again.state.value.canUndo)
            assertEquals(BusPhase.GONE, again.scene.busPose(2, 0).phase)
        }

    @Test
    fun `la partie en cours d'un autre niveau n'est pas reprise`() =
        runTest {
            val repo = FakeProgressRepository(Progress(level = 3, stars = listOf(3, 3), run = SavedRun(listOf(0))))
            val c = controller(GameMode.Route(2), repo)
            assertEquals(0, c.state.value.game.served)
            assertTrue(
                c.state.value.game
                    .inYard(0),
            )
        }

    @Test
    fun `un echec s'affiche puis s'annule gratuitement`() =
        runTest {
            val repo = FakeProgressRepository(Progress(level = 3, stars = listOf(3, 3)))
            val c = controller(GameMode.Route(3), repo)
            tap(c, 0, 1)
            assertEquals(Overlay.Lost(LossReason.QUAY_FULL), c.state.value.overlay)
            assertEquals("lose", feedback.log.last())
            // Les touchers sous la fenêtre sont ignorés.
            tap(c, 2)
            assertEquals(Status.LOST, c.state.value.game.status)
            c.onEvent(GameEvent.UndoClicked)
            settle()
            assertEquals(Overlay.None, c.state.value.overlay)
            assertEquals(Status.PLAYING, c.state.value.game.status)
            assertEquals(SavedRun(listOf(0), undos = 1), repo.progress.value.run)
            tap(c, 2, 1)
            assertEquals(2, assertIs<Overlay.Won>(c.state.value.overlay).stars)
        }

    @Test
    fun `une partie perdue sauvegardee se rouvre sur l'echec`() =
        runTest {
            val repo = FakeProgressRepository(Progress(level = 3, stars = listOf(3, 3), run = SavedRun(listOf(0, 1))))
            val c = controller(GameMode.Route(3), repo)
            assertEquals(Overlay.Lost(LossReason.QUAY_FULL), c.state.value.overlay)
            c.onEvent(GameEvent.RestartClicked)
            settle()
            assertEquals(Overlay.None, c.state.value.overlay)
            assertNull(repo.progress.value.run)
            assertEquals(0, c.state.value.game.served)
        }

    @Test
    fun `une impasse est signalee des qu'elle se cree`() =
        runTest {
            val (number, path) = (20..40).firstNotNullOf { n -> deadPath(Rules.initial(Campaign.level(n)), 3)?.let { n to it } }
            val repo = FakeProgressRepository(Progress(level = number, stars = List(number - 1) { 3 }))
            val c = controller(GameMode.Route(number), repo)
            assertFalse(c.state.value.deadEnd)
            tap(c, *path.dropLast(1).toIntArray())
            assertFalse(c.state.value.deadEnd)
            tap(c, path.last())
            assertEquals(Status.PLAYING, c.state.value.game.status)
            assertTrue(c.state.value.deadEnd)
            c.onEvent(GameEvent.HintClicked)
            settle()
            assertEquals(Hint.Undo, c.state.value.hint)
            c.onEvent(GameEvent.UndoClicked)
            settle()
            assertFalse(c.state.value.deadEnd)
            assertNull(c.state.value.hint)
        }

    /** Suite de coups (au plus [depth]) dont le dernier laisse la partie en cours mais ingagnable. */
    private fun deadPath(
        state: GameState,
        depth: Int,
    ): List<Int>? {
        if (depth == 0) return null
        for (id in Rules.exitable(state)) {
            val next = (Rules.tap(state, id) as MoveResult.Moved).state
            if (next.status != Status.PLAYING) continue
            if (Solver.solve(next).verdict == Verdict.DEAD) return listOf(id)
            deadPath(next, depth - 1)?.let { return listOf(id) + it }
        }
        return null
    }

    @Test
    fun `l'indice montre un minibus se compte et s'efface au coup suivant`() =
        runTest {
            val repo = FakeProgressRepository(Progress(level = 3, stars = listOf(3, 3)))
            val c = controller(GameMode.Route(3), repo)
            c.onEvent(GameEvent.HintClicked)
            settle()
            val hint = assertIs<Hint.Play>(c.state.value.hint)
            assertEquals(2, hint.busId)
            c.onEvent(GameEvent.HintDismissed)
            assertNull(c.state.value.hint)
            c.onEvent(GameEvent.HintClicked)
            settle()
            tap(c, 2)
            assertNull(c.state.value.hint)
            assertEquals(
                2,
                repo.progress.value.run
                    ?.hints,
            )
            tap(c, 1, 0)
            assertEquals(1, assertIs<Overlay.Won>(c.state.value.overlay).stars)
            assertEquals(listOf(3, 3, 1), repo.progress.value.stars)
        }

    @Test
    fun `la pause s'ouvre et se referme sans toucher au plateau`() =
        runTest {
            val c = controller(GameMode.Route(2))
            c.onEvent(GameEvent.PauseClicked)
            assertEquals(Overlay.Pause, c.state.value.overlay)
            tap(c, 1)
            assertTrue(
                c.state.value.game
                    .inYard(1),
            )
            c.onEvent(GameEvent.HintClicked)
            settle()
            assertNull(c.state.value.hint)
            c.onEvent(GameEvent.ResumeClicked)
            assertEquals(Overlay.None, c.state.value.overlay)
            c.onEvent(GameEvent.ResumeClicked)
            c.onEvent(GameEvent.NextClicked)
            c.onEvent(GameEvent.HomeClicked)
            assertEquals(Overlay.None, c.state.value.overlay)
        }

    @Test
    fun `le dixieme niveau ouvre le coffre et annonce la nouveaute`() =
        runTest {
            val repo = FakeProgressRepository(Progress(level = 10, stars = List(9) { 3 }))
            val c = controller(GameMode.Route(10), repo)
            assertNull(c.state.value.lesson)
            tap(c, *Solver.solve(c.state.value.game).moves.toIntArray())
            val won = assertIs<Overlay.Won>(c.state.value.overlay)
            assertEquals(0, won.chest)
            assertEquals(0, won.toChest)
            assertEquals(Feature.LONG_BUS, won.unlocks)
            assertEquals(11, repo.progress.value.level)
        }

    @Test
    fun `apres la route il n'y a plus de coffre ni de nouveaute`() =
        runTest {
            val repo = FakeProgressRepository(Progress(level = 70, stars = List(69) { 1 }))
            val c = controller(GameMode.Route(70), repo)
            assertNull(c.state.value.upcoming)
            tap(c, *Solver.solve(c.state.value.game).moves.toIntArray())
            val won = assertIs<Overlay.Won>(c.state.value.overlay)
            assertEquals(-1, won.chest)
            assertEquals(0, won.toChest)
        }

    @Test
    fun `le depart du jour garde sa partie et fait avancer la serie`() =
        runTest {
            val day = 20_800L
            val repo = FakeProgressRepository(Progress(daily = DailyProgress(lastWin = day - 1, streak = 2, bestStreak = 2)))
            val c = controller(GameMode.Daily(day), repo)
            assertNull(c.state.value.lesson)
            assertNull(c.state.value.upcoming)
            val moves = Solver.solve(Rules.initial(Daily.level(day))).moves
            tap(c, moves.first())
            assertEquals(day, repo.progress.value.daily.runDay)
            assertEquals(SavedRun(listOf(moves.first())), repo.progress.value.daily.run)
            val again = controller(GameMode.Daily(day), repo)
            assertTrue(again.state.value.canUndo)
            tap(again, *moves.drop(1).toIntArray())
            val won = assertIs<Overlay.Won>(again.state.value.overlay)
            assertEquals(3, won.streak)
            assertEquals(3, repo.progress.value.daily.streak)
            assertNull(repo.progress.value.daily.run)
            assertEquals(1, repo.progress.value.level)
            // La partie d'hier n'est pas reprise aujourd'hui.
            val stale = FakeProgressRepository(Progress(daily = DailyProgress(runDay = day - 1, run = SavedRun(listOf(moves.first())))))
            assertFalse(controller(GameMode.Daily(day), stale).state.value.canUndo)
        }

    @Test
    fun `la victoire attend la fin des animations et les sons suivent la scene`() =
        runTest {
            val c = controller(GameMode.Route(1), timing = Timing())
            c.onEvent(GameEvent.BusTapped(0))
            advanceTimeBy(100)
            assertEquals(Status.WON, c.state.value.game.status)
            assertEquals(Overlay.None, c.state.value.overlay)
            assertEquals(listOf("exit"), feedback.log)
            assertTrue(c.scene.animating(currentTime))
            advanceTimeBy(c.scene.settleAt - currentTime - 1)
            assertEquals(Overlay.None, c.state.value.overlay)
            advanceTimeBy(2)
            runCurrent()
            assertIs<Overlay.Won>(c.state.value.overlay)
            assertEquals("win", feedback.log.last())
        }

    @Test
    fun `annuler pendant l'animation d'un echec annule aussi la fenetre`() =
        runTest {
            val repo = FakeProgressRepository(Progress(level = 3, stars = listOf(3, 3)))
            val c = controller(GameMode.Route(3), repo, Timing())
            c.onEvent(GameEvent.BusTapped(0))
            c.onEvent(GameEvent.BusTapped(1))
            advanceTimeBy(50)
            c.onEvent(GameEvent.UndoClicked)
            settle()
            assertEquals(Overlay.None, c.state.value.overlay)
            assertFalse("lose" in feedback.log)
            assertEquals("undo", feedback.log.last())
        }
}
