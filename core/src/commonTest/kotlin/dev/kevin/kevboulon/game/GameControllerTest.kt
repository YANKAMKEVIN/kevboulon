package dev.kevin.kevboulon.game

import dev.kevin.kevboulon.FakeProgressRepository
import dev.kevin.kevboulon.deadPath
import dev.kevin.kevboulon.domain.campaign.Campaign
import dev.kevin.kevboulon.domain.campaign.Daily
import dev.kevin.kevboulon.domain.campaign.Feature
import dev.kevin.kevboulon.domain.campaign.Lesson
import dev.kevin.kevboulon.domain.model.Cell
import dev.kevin.kevboulon.domain.model.DailyProgress
import dev.kevin.kevboulon.domain.model.GameState
import dev.kevin.kevboulon.domain.model.Move
import dev.kevin.kevboulon.domain.model.MoveResult
import dev.kevin.kevboulon.domain.model.Pose
import dev.kevin.kevboulon.domain.model.Progress
import dev.kevin.kevboulon.domain.model.Refusal
import dev.kevin.kevboulon.domain.model.Status
import dev.kevin.kevboulon.domain.rules.Rules
import dev.kevin.kevboulon.domain.session.Hint
import dev.kevin.kevboulon.domain.session.SavedRun
import dev.kevin.kevboulon.domain.solver.Solver
import dev.kevin.kevboulon.domain.usecase.ObserveProgressUseCase
import dev.kevin.kevboulon.domain.usecase.RecordDailyWinUseCase
import dev.kevin.kevboulon.domain.usecase.RecordWinUseCase
import dev.kevin.kevboulon.domain.usecase.SaveDailyRunUseCase
import dev.kevin.kevboulon.domain.usecase.SaveRunUseCase
import dev.kevin.kevboulon.scene.PlankFrame
import dev.kevin.kevboulon.scene.PlankPhase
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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Enregistre les sons demandés, dans l'ordre. */
private class RecordingFeedback : BoardFeedback {
    val log = ArrayList<String>()

    override fun pick() = log.add("pick").let { }

    override fun unscrew() = log.add("unscrew").let { }

    override fun screw() = log.add("screw").let { }

    override fun swing() = log.add("swing").let { }

    override fun fall(step: Int) = log.add("fall$step").let { }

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
        ready: Boolean = true,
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
                worker = StandardTestDispatcher(testScheduler),
            )
        return GameController(mode, deps, backgroundScope).also { if (ready) settle() }
    }

    /** Laisse passer assez de temps pour toutes les animations et recherches (y compris en tâche de fond). */
    private fun TestScope.settle() {
        advanceTimeBy(60_000)
        runCurrent()
    }

    private val GameController.ui: GameUiState get() = assertNotNull(state.value)

    private fun TestScope.tap(
        c: GameController,
        vararg holes: Int,
    ) {
        holes.forEach { c.onEvent(GameEvent.HoleTapped(it)) }
        settle()
    }

    private fun TestScope.play(
        c: GameController,
        moves: List<Move>,
    ) = moves.forEach { tap(c, it.from, it.to) }

    private fun solution(c: GameController): List<Move> = Solver.solve(c.ui.game).moves

    /** Suite de coups (au plus [depth]) qui mène à une partie perdue. */
    private fun losing(
        state: GameState,
        depth: Int,
    ): List<Move>? {
        if (depth == 0) return null
        for (move in Rules.moves(state)) {
            val next = (Rules.move(state, move) as MoveResult.Moved).state
            if (next.status == Status.LOST) return listOf(move)
            if (next.status == Status.PLAYING) losing(next, depth - 1)?.let { return listOf(move) + it }
        }
        return null
    }

    private fun routeAt(number: Int) = FakeProgressRepository(Progress(level = number, stars = List(number - 1) { 3 }))

    @Test
    fun `le niveau se prepare hors du fil principal`() =
        runTest {
            val c = controller(GameMode.Route(1), ready = false)
            assertNull(c.state.value)
            assertNull(c.scene)
            c.onEvent(GameEvent.UndoClicked)
            settle()
            assertNotNull(c.state.value)
            assertNotNull(c.scene)
        }

    @Test
    fun `le premier niveau montre le geste et se gagne d'un seul coup`() =
        runTest {
            val repo = FakeProgressRepository()
            val c = controller(GameMode.Route(1), repo)
            assertEquals(Lesson.MOVE, c.ui.lesson)
            assertEquals(0, c.ui.pointAt)
            assertEquals(Feature.MIDDLE_HOLES, c.ui.upcoming)
            tap(c, 0)
            assertEquals(0, c.ui.selected)
            assertEquals(listOf(1), c.ui.targets)
            assertEquals(listOf(0), c.ui.preview?.falls)
            assertEquals(1, c.ui.pointAt)
            tap(c, 1)
            val won = assertIs<Overlay.Won>(c.ui.overlay)
            assertEquals(3, won.stars)
            assertEquals(1, won.moves)
            assertEquals(1, won.par)
            assertEquals(9, won.toChest)
            assertEquals(-1, won.chest)
            assertNull(won.unlocks)
            assertTrue(won.title in 0 until GameController.VICTORY_TITLES)
            assertEquals(2, repo.progress.value.level)
            assertNull(repo.progress.value.run)
            assertEquals(listOf("pick", "unscrew", "screw", "fall0", "win"), feedback.log)
            assertNull(c.ui.selected)
        }

    @Test
    fun `un toucher refuse dit pourquoi et rien ne change`() =
        runTest {
            val c = controller(GameMode.Route(3), routeAt(3))
            assertEquals(Lesson.HIDDEN, c.ui.lesson)
            assertNotNull(c.ui.pointAt)
            tap(c, 2)
            assertEquals(BlockedTap(2, Refusal.HIDDEN, 1, 1), c.ui.blocked)
            tap(c, 4)
            assertEquals(BlockedTap(4, Refusal.EMPTY, null, 2), c.ui.blocked)
            assertEquals(listOf("blocked", "blocked"), feedback.log)
            tap(c, 1)
            assertEquals(1, c.ui.selected)
            assertNull(c.ui.blocked)
            c.onEvent(GameEvent.BoltPicked(1))
            assertEquals(1, c.ui.selected)
            tap(c, 1)
            assertNull(c.ui.selected)
            c.onEvent(GameEvent.BoltPicked(3))
            assertEquals(3, c.ui.selected)
            c.onEvent(GameEvent.SelectionCleared)
            assertNull(c.ui.selected)
            assertEquals(emptyList(), c.ui.targets)
            tap(c, 42)
            assertFalse(c.ui.canUndo)
            assertEquals(0, c.ui.moves)
        }

    @Test
    fun `un boulon range ne se reprend pas`() =
        runTest {
            val c = controller(GameMode.Route(2), routeAt(2))
            assertEquals(Lesson.SWING, c.ui.lesson)
            tap(c, 0, 2)
            assertEquals(1, c.ui.moves)
            assertEquals(listOf("pick", "unscrew", "screw", "swing"), feedback.log)
            tap(c, 2)
            assertEquals(Refusal.PARKED, c.ui.blocked?.reason)
            assertTrue(c.ui.canUndo)
        }

    @Test
    fun `chaque coup est sauvegarde et la partie reprend`() =
        runTest {
            val repo = routeAt(3)
            val c = controller(GameMode.Route(3), repo)
            tap(c, 1, 4)
            assertEquals(SavedRun(listOf(Move(1, 4))), repo.progress.value.run)
            val again = controller(GameMode.Route(3), repo)
            assertEquals(1, again.ui.moves)
            assertTrue(again.ui.canUndo)
            assertEquals(PlankFrame(PlankPhase.STILL, Pose(Cell(2, 4), 0, -1)), again.scene?.plank(1, 0))
            // La partie en cours d'un autre niveau n'est pas reprise.
            val other = controller(GameMode.Route(2), repo)
            assertEquals(0, other.ui.moves)
        }

    @Test
    fun `un echec s'affiche puis s'annule gratuitement`() =
        runTest {
            val repo = routeAt(4)
            val c = controller(GameMode.Route(4), repo)
            assertEquals(Lesson.UNDO, c.ui.lesson)
            assertNull(c.ui.pointAt)
            val path = assertNotNull(losing(c.ui.game, 4))
            play(c, path)
            assertEquals(Overlay.Lost, c.ui.overlay)
            assertEquals("lose", feedback.log.last())
            // Les touchers sous la fenêtre sont ignorés.
            tap(c, path.first().to)
            assertEquals(Status.LOST, c.ui.game.status)
            c.onEvent(GameEvent.UndoClicked)
            settle()
            assertEquals(Overlay.None, c.ui.overlay)
            assertEquals(Status.PLAYING, c.ui.game.status)
            assertEquals(SavedRun(path.dropLast(1), undos = 1).takeIf { path.size > 1 }, repo.progress.value.run)
            assertEquals("undo", feedback.log.last())
            while (c.ui.moves > 0) c.onEvent(GameEvent.UndoClicked)
            play(c, solution(c))
            assertEquals(2, assertIs<Overlay.Won>(c.ui.overlay).stars)
        }

    @Test
    fun `une partie perdue sauvegardee se rouvre sur l'echec`() =
        runTest {
            val start = Rules.initial(Campaign.level(4))
            val path = assertNotNull(losing(start, 4))
            val repo = FakeProgressRepository(Progress(level = 4, stars = List(3) { 3 }, run = SavedRun(path)))
            val c = controller(GameMode.Route(4), repo)
            assertEquals(Overlay.Lost, c.ui.overlay)
            c.onEvent(GameEvent.RestartClicked)
            settle()
            assertEquals(Overlay.None, c.ui.overlay)
            assertNull(repo.progress.value.run)
            assertEquals(0, c.ui.moves)
        }

    @Test
    fun `une impasse est signalee des qu'elle se cree`() =
        runTest {
            val (number, path) =
                (4..20).firstNotNullOf { n -> deadPath(Rules.initial(Campaign.level(n)), 3)?.let { n to it } }
            val c = controller(GameMode.Route(number), routeAt(number))
            assertFalse(c.ui.deadEnd)
            play(c, path.dropLast(1))
            assertFalse(c.ui.deadEnd)
            play(c, path.takeLast(1))
            assertEquals(Status.PLAYING, c.ui.game.status)
            assertTrue(c.ui.deadEnd)
            c.onEvent(GameEvent.HintClicked)
            settle()
            assertEquals(Hint.Undo, c.ui.hint)
            c.onEvent(GameEvent.UndoClicked)
            settle()
            assertFalse(c.ui.deadEnd)
            assertNull(c.ui.hint)
        }

    @Test
    fun `l'indice s'explique se compte et s'efface au coup suivant`() =
        runTest {
            val repo = routeAt(3)
            val c = controller(GameMode.Route(3), repo)
            c.onEvent(GameEvent.HintClicked)
            settle()
            val hint = assertIs<Hint.Play>(c.ui.hint)
            c.onEvent(GameEvent.HintDismissed)
            assertNull(c.ui.hint)
            c.onEvent(GameEvent.HintClicked)
            settle()
            tap(c, hint.move.from, hint.move.to)
            assertNull(c.ui.hint)
            assertEquals(
                2,
                repo.progress.value.run
                    ?.hints,
            )
            play(c, solution(c))
            assertEquals(1, assertIs<Overlay.Won>(c.ui.overlay).stars)
            assertEquals(listOf(3, 3, 1), repo.progress.value.stars)
        }

    @Test
    fun `la pause s'ouvre et se referme sans toucher au plateau`() =
        runTest {
            val c = controller(GameMode.Route(2), routeAt(2))
            c.onEvent(GameEvent.PauseClicked)
            assertEquals(Overlay.Pause, c.ui.overlay)
            tap(c, 0)
            c.onEvent(GameEvent.BoltPicked(0))
            assertNull(c.ui.selected)
            c.onEvent(GameEvent.HintClicked)
            settle()
            assertNull(c.ui.hint)
            c.onEvent(GameEvent.PauseClicked)
            c.onEvent(GameEvent.ResumeClicked)
            assertEquals(Overlay.None, c.ui.overlay)
            c.onEvent(GameEvent.ResumeClicked)
            c.onEvent(GameEvent.NextClicked)
            c.onEvent(GameEvent.HomeClicked)
            assertEquals(Overlay.None, c.ui.overlay)
        }

    @Test
    fun `le dixieme niveau ouvre le coffre et le onzieme annonce la nouveaute`() =
        runTest {
            val repo = routeAt(10)
            val c = controller(GameMode.Route(10), repo)
            assertNull(c.ui.lesson)
            play(c, solution(c))
            val won = assertIs<Overlay.Won>(c.ui.overlay)
            assertEquals(0, won.chest)
            assertEquals(0, won.toChest)
            assertEquals(11, repo.progress.value.level)
            val next = controller(GameMode.Route(11), repo)
            play(next, solution(next))
            assertEquals(Feature.MIDDLE_HOLES, assertIs<Overlay.Won>(next.ui.overlay).unlocks)
        }

    @Test
    fun `apres la route il n'y a plus de coffre ni de nouveaute`() =
        runTest {
            val c = controller(GameMode.Route(70), routeAt(70))
            assertNull(c.ui.upcoming)
            play(c, solution(c))
            val won = assertIs<Overlay.Won>(c.ui.overlay)
            assertEquals(-1, won.chest)
            assertEquals(0, won.toChest)
        }

    @Test
    fun `l'atelier du jour garde sa partie et fait avancer la serie`() =
        runTest {
            val day = 20_800L
            val repo = FakeProgressRepository(Progress(daily = DailyProgress(lastWin = day - 1, streak = 2, bestStreak = 2)))
            val c = controller(GameMode.Daily(day), repo)
            assertNull(c.ui.lesson)
            assertNull(c.ui.upcoming)
            val moves = Solver.solve(Rules.initial(Daily.level(day))).moves
            play(c, moves.take(1))
            assertEquals(day, repo.progress.value.daily.runDay)
            assertEquals(SavedRun(moves.take(1)), repo.progress.value.daily.run)
            val again = controller(GameMode.Daily(day), repo)
            assertTrue(again.ui.canUndo)
            play(again, moves.drop(1))
            val won = assertIs<Overlay.Won>(again.ui.overlay)
            assertEquals(3, won.streak)
            assertEquals(moves.size, won.par)
            assertEquals(3, repo.progress.value.daily.streak)
            assertNull(repo.progress.value.daily.run)
            assertEquals(1, repo.progress.value.level)
            // La partie d'hier n'est pas reprise aujourd'hui.
            val stale = FakeProgressRepository(Progress(daily = DailyProgress(runDay = day - 1, run = SavedRun(moves.take(1)))))
            assertFalse(controller(GameMode.Daily(day), stale).ui.canUndo)
        }

    @Test
    fun `la victoire attend la fin des animations et les sons suivent la scene`() =
        runTest {
            val c = controller(GameMode.Route(1), timing = Timing())
            c.onEvent(GameEvent.HoleTapped(0))
            c.onEvent(GameEvent.HoleTapped(1))
            advanceTimeBy(100)
            assertEquals(Status.WON, c.ui.game.status)
            assertEquals(Overlay.None, c.ui.overlay)
            assertEquals(listOf("pick", "unscrew"), feedback.log)
            val scene = assertNotNull(c.scene)
            assertTrue(scene.animating(currentTime))
            advanceTimeBy(scene.settleAt - currentTime - 1)
            assertEquals(Overlay.None, c.ui.overlay)
            advanceTimeBy(2)
            runCurrent()
            assertIs<Overlay.Won>(c.ui.overlay)
            assertEquals(listOf("pick", "unscrew", "fall0", "screw", "win"), feedback.log)
        }

    @Test
    fun `annuler pendant l'animation d'un echec annule aussi la fenetre`() =
        runTest {
            val c = controller(GameMode.Route(4), routeAt(4), Timing())
            val path = assertNotNull(losing(c.ui.game, 4))
            path.dropLast(1).forEach { tap(c, it.from, it.to) }
            c.onEvent(GameEvent.HoleTapped(path.last().from))
            c.onEvent(GameEvent.HoleTapped(path.last().to))
            advanceTimeBy(50)
            assertEquals(Status.LOST, c.ui.game.status)
            c.onEvent(GameEvent.UndoClicked)
            settle()
            assertEquals(Overlay.None, c.ui.overlay)
            assertFalse("lose" in feedback.log)
            assertEquals("undo", feedback.log.last())
        }
}
