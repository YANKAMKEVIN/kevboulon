package dev.kevin.kevboulon.ui.game

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import dev.kevin.kevboulon.domain.campaign.Campaign
import dev.kevin.kevboulon.domain.model.Status
import dev.kevin.kevboulon.game.GameEvent
import dev.kevin.kevboulon.game.GameMode
import dev.kevin.kevboulon.game.GameUiState
import dev.kevin.kevboulon.game.Overlay
import dev.kevin.kevboulon.resources.Res
import dev.kevin.kevboulon.resources.game_beyond
import dev.kevin.kevboulon.resources.game_daily
import dev.kevin.kevboulon.resources.game_hard
import dev.kevin.kevboulon.resources.game_level
import dev.kevin.kevboulon.resources.game_pause
import dev.kevin.kevboulon.resources.game_remaining
import dev.kevin.kevboulon.resources.game_remaining_short
import dev.kevin.kevboulon.resources.tool_hint
import dev.kevin.kevboulon.resources.tool_restart
import dev.kevin.kevboulon.resources.tool_undo
import dev.kevin.kevboulon.ui.components.GareIcons
import dev.kevin.kevboulon.ui.components.RoundIconButton
import dev.kevin.kevboulon.ui.components.pulse
import dev.kevin.kevboulon.ui.text.stageName
import dev.kevin.kevboulon.ui.theme.Dimens
import dev.kevin.kevboulon.ui.theme.GareColors
import dev.kevin.kevboulon.ui.theme.GareTheme
import dev.kevin.kevboulon.ui.theme.Spacing
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Barre du haut : pause à gauche, niveau au centre, voyageurs restants à droite. */
@Composable
fun GameTopBar(
    state: GameUiState,
    onEvent: (GameEvent) -> Unit,
) {
    val remaining = state.game.remaining
    val remainingLabel = pluralStringResource(Res.plurals.game_remaining, remaining, remaining)
    Box(Modifier.fillMaxWidth().height(Dimens.topBar).padding(horizontal = Spacing.m)) {
        RoundIconButton(
            GareIcons.Pause,
            stringResource(Res.string.game_pause),
            { onEvent(GameEvent.PauseClicked) },
            Modifier.align(Alignment.CenterStart).testTag("pause"),
        )
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            when (val mode = state.mode) {
                is GameMode.Route -> {
                    Text(
                        stringResource(Res.string.game_level, mode.number),
                        style = GareTheme.type.heading,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        if (Campaign.isHard(mode.number)) {
                            stringResource(Res.string.game_hard)
                        } else if (mode.number > Campaign.LEVELS) {
                            stringResource(Res.string.game_beyond)
                        } else {
                            stringResource(stageName(Campaign.stage(mode.number)))
                        },
                        style = GareTheme.type.label,
                    )
                }
                is GameMode.Daily ->
                    Text(
                        stringResource(Res.string.game_daily),
                        style = GareTheme.type.heading,
                        modifier = Modifier.semantics { heading() },
                    )
            }
        }
        Column(
            Modifier
                .align(Alignment.CenterEnd)
                .clip(CircleShape)
                .background(GareColors.Paper)
                .padding(horizontal = Spacing.m, vertical = Spacing.xxs)
                .clearAndSetSemantics { contentDescription = remainingLabel },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("$remaining", style = GareTheme.type.number)
            Text(stringResource(Res.string.game_remaining_short), style = GareTheme.type.caption)
        }
    }
}

/** Les trois outils, gratuits et sans limite : annuler, indice, recommencer. */
@Composable
fun GameToolBar(
    state: GameUiState,
    onEvent: (GameEvent) -> Unit,
) {
    val playing = state.game.status == Status.PLAYING && state.overlay == Overlay.None
    Row(
        Modifier.fillMaxWidth().height(Dimens.toolBar).padding(horizontal = Spacing.l),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Tool(
            GareIcons.Undo,
            stringResource(Res.string.tool_undo),
            "annuler",
            enabled = state.canUndo,
            urgent = state.deadEnd && state.canUndo,
        ) { onEvent(GameEvent.UndoClicked) }
        Tool(GareIcons.Hint, stringResource(Res.string.tool_hint), "indice", enabled = playing) { onEvent(GameEvent.HintClicked) }
        Tool(GareIcons.Restart, stringResource(Res.string.tool_restart), "recommencer", enabled = state.canUndo) {
            onEvent(GameEvent.RestartClicked)
        }
    }
}

/** Un outil : bouton rond et son nom dessous. [urgent] le fait battre en jaune (impasse : il faut annuler). */
@Composable
private fun Tool(
    icon: ImageVector,
    label: String,
    tag: String,
    enabled: Boolean,
    urgent: Boolean = false,
    onClick: () -> Unit,
) {
    val beat by pulse(urgent)
    Column(
        Modifier.widthIn(min = Dimens.toolWidth),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
    ) {
        RoundIconButton(
            icon = icon,
            contentDescription = label,
            onClick = onClick,
            enabled = enabled,
            size = Dimens.toolButton,
            background = if (urgent) GareColors.Sun else GareColors.Paper,
            modifier =
                Modifier.testTag(tag).graphicsLayer {
                    scaleX = 1f + beat * URGENT_GROW
                    scaleY = 1f + beat * URGENT_GROW
                },
        )
        Text(
            label,
            style = GareTheme.type.label.copy(color = if (enabled) GareColors.Ink else GareColors.InkSoft),
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

private const val URGENT_GROW = 0.12f
