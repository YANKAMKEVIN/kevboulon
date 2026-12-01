package dev.kevin.kevboulon.presentation

import dev.kevin.kevboulon.domain.campaign.Campaign
import dev.kevin.kevboulon.domain.model.DailyProgress
import dev.kevin.kevboulon.domain.model.Move
import dev.kevin.kevboulon.domain.model.Progress
import dev.kevin.kevboulon.domain.repository.Calendar
import dev.kevin.kevboulon.domain.session.SavedRun
import dev.kevin.kevboulon.domain.usecase.ObserveProgressUseCase
import dev.kevin.kevboulon.domain.usecase.RecordDailyWinUseCase
import dev.kevin.kevboulon.domain.usecase.RecordWinUseCase
import dev.kevin.kevboulon.domain.usecase.ResetProgressUseCase
import dev.kevin.kevboulon.domain.usecase.SaveDailyRunUseCase
import dev.kevin.kevboulon.domain.usecase.SaveRunUseCase
import dev.kevin.kevboulon.domain.usecase.TodayUseCase
import dev.kevin.kevboulon.domain.usecase.UpdateSettingsUseCase
import dev.kevin.kevboulon.game.GameDeps
import dev.kevin.kevboulon.game.GameEvent
import dev.kevin.kevboulon.game.GameMode
import dev.kevin.kevboulon.game.Overlay
import dev.kevin.kevboulon.presentation.album.AlbumViewModel
import dev.kevin.kevboulon.presentation.feedback.Sounds
import dev.kevin.kevboulon.presentation.game.GameViewModel
import dev.kevin.kevboulon.presentation.home.HomeEvent
import dev.kevin.kevboulon.presentation.home.HomeViewModel
import dev.kevin.kevboulon.presentation.navigation.AppNavigator
import dev.kevin.kevboulon.presentation.navigation.Route
import dev.kevin.kevboulon.presentation.settings.SettingsEvent
import dev.kevin.kevboulon.presentation.settings.SettingsViewModel
import dev.kevin.kevboulon.scene.Timing
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ViewModelsTest {
    private val day = 20_000L
    private val calendar = Calendar { day }
    private val navigator = AppNavigator()
    private val config = AppConfig(fast = true, version = "1.2.3")

    private fun home(repo: FakeProgressRepository) = HomeViewModel(ObserveProgressUseCase(repo), TodayUseCase(calendar), navigator, config)

    private fun game(
        repo: FakeProgressRepository,
        mode: GameMode,
        sounds: RecordingSounds = RecordingSounds(),
    ): GameViewModel {
        val feedback = feedbackFor(repo, sounds)
        val clock = GameClock()
        val deps =
            GameDeps(
                observeProgress = ObserveProgressUseCase(repo),
                saveRun = SaveRunUseCase(repo),
                saveDailyRun = SaveDailyRunUseCase(repo),
                recordWin = RecordWinUseCase(repo),
                recordDailyWin = RecordDailyWinUseCase(repo),
                feedback = feedback,
                timing = Timing.INSTANT,
                clock = clock::now,
                worker = Dispatchers.Unconfined,
            )
        return GameViewModel(mode, deps, navigator, feedback, clock)
    }

    @Test
    fun `l'accueil d'un nouveau joueur propose le niveau 1 et ferme l'atelier du jour`() =
        withMain {
            val vm = home(FakeProgressRepository())
            val s = vm.state.value
            assertEquals(1, s.level)
            assertEquals(0, s.stage)
            assertFalse(s.inProgress)
            assertFalse(s.dailyOpen)
            assertEquals(Campaign.STAGE, s.toChest)
            assertEquals("1.2.3", s.version)
            vm.onEvent(HomeEvent.DailyClicked)
            assertEquals(Route.Home, navigator.current)
            vm.onEvent(HomeEvent.PlayClicked)
            assertEquals(Route.Game(GameMode.Route(1)), navigator.current)
        }

    @Test
    fun `l'accueil suit la progression - partie en cours et etoiles et coffre et serie`() =
        withMain {
            val repo =
                FakeProgressRepository(
                    Progress(
                        level = 14,
                        stars = List(13) { 2 },
                        run = SavedRun(listOf(Move(0, 1))),
                        daily = DailyProgress(lastWin = day - 1, streak = 4, bestStreak = 6),
                    ),
                )
            val vm = home(repo)
            val s = vm.state.value
            assertEquals(14, s.level)
            assertEquals(1, s.stage)
            assertTrue(s.inProgress)
            assertEquals(26, s.stars)
            assertEquals(7, s.toChest)
            assertTrue(s.dailyOpen)
            assertFalse(s.dailyDone)
            assertEquals(4, s.streak)
            vm.onEvent(HomeEvent.DailyClicked)
            assertEquals(Route.Game(GameMode.Daily(day)), navigator.current)
            navigator.home()
            vm.onEvent(HomeEvent.AlbumClicked)
            assertEquals(Route.Album, navigator.current)
            navigator.home()
            vm.onEvent(HomeEvent.SettingsClicked)
            assertEquals(Route.Settings, navigator.current)
        }

    @Test
    fun `une serie interrompue retombe a zero et l'atelier du jour gagne se ferme`() =
        withMain {
            val broken = home(FakeProgressRepository(Progress(level = 9, daily = DailyProgress(lastWin = day - 3, streak = 5))))
            assertEquals(0, broken.state.value.streak)
            val done = home(FakeProgressRepository(Progress(level = 9, daily = DailyProgress(lastWin = day, streak = 5))))
            assertTrue(done.state.value.dailyDone)
            assertEquals(5, done.state.value.streak)
        }

    @Test
    fun `les reglages s'ecrivent tout de suite et l'effacement demande deux touchers`() =
        withMain {
            val repo = FakeProgressRepository(Progress(level = 8, stars = List(7) { 3 }))
            navigator.open(Route.Settings)
            val vm =
                SettingsViewModel(ObserveProgressUseCase(repo), UpdateSettingsUseCase(repo), ResetProgressUseCase(repo), navigator, config)
            vm.onEvent(SettingsEvent.MusicChanged(0.2f))
            vm.onEvent(SettingsEvent.SfxChanged(7f))
            vm.onEvent(SettingsEvent.HapticsToggled)
            assertEquals(0.2f, vm.state.value.music)
            assertEquals(1f, vm.state.value.sfx)
            assertFalse(vm.state.value.haptics)
            vm.onEvent(SettingsEvent.ResetClicked)
            assertTrue(vm.state.value.isResetArmed)
            assertEquals(8, repo.progress.value.level)
            vm.onEvent(SettingsEvent.ResetClicked)
            assertFalse(vm.state.value.isResetArmed)
            assertEquals(1, repo.progress.value.level)
            assertFalse(repo.progress.value.settings.haptics)
            vm.onEvent(SettingsEvent.BackClicked)
            assertEquals(Route.Home, navigator.current)
        }

    @Test
    fun `le carnet tamponne les ateliers finis et montre l'atelier en cours`() =
        withMain {
            val repo = FakeProgressRepository(Progress(level = 14, stars = List(13) { 3 }, daily = DailyProgress(bestStreak = 6)))
            navigator.open(Route.Album)
            val vm = AlbumViewModel(ObserveProgressUseCase(repo), navigator)
            val s = vm.state.value
            assertEquals(Campaign.STAGES, s.stages.size)
            assertTrue(s.stages[0].stamped)
            assertEquals(30, s.stages[0].stars)
            assertEquals(3, s.stages[1].won)
            assertTrue(s.stages[1].current)
            assertFalse(s.stages[1].stamped)
            assertEquals(0, s.stages[2].won)
            assertEquals(39, s.stars)
            assertEquals(6, s.bestStreak)
            assertEquals(0, s.beyond)
            vm.onBack()
            assertEquals(Route.Home, navigator.current)
        }

    @Test
    fun `apres la route le carnet compte les niveaux en plus`() =
        withMain {
            val repo = FakeProgressRepository(Progress(level = 64, stars = List(63) { 1 }))
            val s = AlbumViewModel(ObserveProgressUseCase(repo), navigator).state.value
            assertTrue(s.stages.all { it.stamped && !it.current })
            assertEquals(3, s.beyond)
        }

    @Test
    fun `gagner le niveau 1 puis suivant ouvre le niveau 2 a la place`() =
        withMain {
            val repo = FakeProgressRepository()
            val sounds = RecordingSounds()
            navigator.open(Route.Game(GameMode.Route(1)))
            val vm = game(repo, GameMode.Route(1), sounds)
            assertTrue(vm.now() >= 0)
            assertTrue(vm.scene != null)
            vm.onEvent(GameEvent.HoleTapped(0))
            vm.onEvent(GameEvent.HoleTapped(1))
            val won = assertIs<Overlay.Won>(vm.state.value?.overlay)
            assertEquals(3, won.stars)
            assertEquals(2, repo.progress.value.level)
            vm.starShown(0)
            vm.chestShown()
            assertEquals(listOf(Sounds.star(0), Sounds.CHEST), sounds.played.takeLast(2))
            vm.onEvent(GameEvent.NextClicked)
            assertEquals(listOf(Route.Home, Route.Game(GameMode.Route(2))), navigator.entries.value.map { it.route })
        }

    @Test
    fun `le retour systeme ouvre la pause puis la referme et quitte une partie finie`() =
        withMain {
            val repo = FakeProgressRepository()
            navigator.open(Route.Game(GameMode.Route(1)))
            val vm = game(repo, GameMode.Route(1))
            vm.onBack()
            assertEquals(Overlay.Pause, vm.state.value?.overlay)
            vm.onBack()
            assertEquals(Overlay.None, vm.state.value?.overlay)
            vm.onEvent(GameEvent.HoleTapped(0))
            vm.onEvent(GameEvent.HoleTapped(1))
            vm.onBack()
            assertEquals(Route.Home, navigator.current)
        }

    @Test
    fun `accueil depuis la pause et suite de l'atelier du jour ramenent a l'accueil`() =
        withMain {
            val repo = FakeProgressRepository(Progress(level = 9))
            navigator.open(Route.Game(GameMode.Daily(day)))
            val vm = game(repo, GameMode.Daily(day))
            vm.onEvent(GameEvent.PauseClicked)
            vm.onEvent(GameEvent.HomeClicked)
            assertEquals(Route.Home, navigator.current)
            navigator.open(Route.Game(GameMode.Daily(day)))
            vm.onEvent(GameEvent.NextClicked)
            assertEquals(Route.Home, navigator.current)
        }
}
