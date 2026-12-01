package dev.kevin.kevboulon.ui.game

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kevin.kevboulon.game.GameEvent
import dev.kevin.kevboulon.game.GameMode
import dev.kevin.kevboulon.game.GameUiState
import dev.kevin.kevboulon.game.Overlay
import dev.kevin.kevboulon.presentation.game.GameViewModel
import dev.kevin.kevboulon.resources.Res
import dev.kevin.kevboulon.resources.game_loading
import dev.kevin.kevboulon.scene.BoardScene
import dev.kevin.kevboulon.ui.components.Mascot
import dev.kevin.kevboulon.ui.components.Mood
import dev.kevin.kevboulon.ui.components.ScreenBackground
import dev.kevin.kevboulon.ui.theme.AtelierTheme
import dev.kevin.kevboulon.ui.theme.Dimens
import dev.kevin.kevboulon.ui.theme.Spacing
import dev.kevin.kit.ui.KeepScreenOn
import dev.kevin.kit.ui.PlatformBackHandler
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun GameScreen(
    mode: GameMode,
    viewModel: GameViewModel = koinViewModel { parametersOf(mode) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    KeepScreenOn()
    PlatformBackHandler(enabled = true) { viewModel.onBack() }
    val current = state
    val scene = viewModel.scene
    if (current == null || scene == null) {
        LoadingScreen()
    } else {
        GameScreenContent(current, scene, viewModel::now, viewModel::onEvent, viewModel::starShown, viewModel::chestShown)
    }
}

/** Le temps que le niveau se prépare (hors du fil principal) : Toki attend à l'établi. */
@Composable
fun LoadingScreen() {
    ScreenBackground(Modifier.testTag("chargement")) {
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.m, Alignment.CenterVertically),
        ) {
            Mascot(Mood.HAPPY, Modifier.size(Dimens.mascotSmall))
            Text(stringResource(Res.string.game_loading), style = AtelierTheme.type.bodyStrong)
        }
    }
}

/**
 * L'écran de jeu. De haut en bas, toujours au même endroit : la barre du niveau, le bandeau de
 * conseil (hauteur fixe : le plateau ne bouge jamais), le panneau, puis les trois outils sous le pouce.
 */
@Composable
fun GameScreenContent(
    state: GameUiState,
    scene: BoardScene,
    now: () -> Long,
    onEvent: (GameEvent) -> Unit,
    onStar: (Int) -> Unit = {},
    onChest: () -> Unit = {},
) {
    ScreenBackground(Modifier.testTag("ecran-partie")) {
        Column(Modifier.fillMaxSize()) {
            GameTopBar(state, onEvent)
            MessageStrip(state)
            BoardView(
                state = state,
                scene = scene,
                now = now,
                onEvent = onEvent,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
            GameToolBar(state, onEvent)
        }
        when (val overlay = state.overlay) {
            Overlay.None -> Unit
            Overlay.Pause -> PauseSheet(onEvent)
            is Overlay.Won -> WinOverlay(overlay, state.mode, onEvent, onStar, onChest)
            Overlay.Lost -> LostOverlay(state.canUndo, onEvent)
        }
    }
}
