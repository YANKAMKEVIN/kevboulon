package dev.kevin.kevboulon.ui.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.min
import dev.kevin.kevboulon.domain.campaign.Campaign
import dev.kevin.kevboulon.game.GameEvent
import dev.kevin.kevboulon.game.GameMode
import dev.kevin.kevboulon.game.Overlay
import dev.kevin.kevboulon.resources.Res
import dev.kevin.kevboulon.resources.chest_in
import dev.kevin.kevboulon.resources.game_level
import dev.kevin.kevboulon.resources.pause_home
import dev.kevin.kevboulon.resources.stars
import dev.kevin.kevboulon.resources.streak
import dev.kevin.kevboulon.resources.win_chest_open
import dev.kevin.kevboulon.resources.win_continue
import dev.kevin.kevboulon.resources.win_moves
import dev.kevin.kevboulon.resources.win_moves_best
import dev.kevin.kevboulon.resources.win_par
import dev.kevin.kevboulon.resources.win_praise_1
import dev.kevin.kevboulon.resources.win_praise_2
import dev.kevin.kevboulon.resources.win_praise_3
import dev.kevin.kevboulon.resources.win_unlock
import dev.kevin.kevboulon.ui.components.AppButton
import dev.kevin.kevboulon.ui.components.AtelierIcons
import dev.kevin.kevboulon.ui.components.ButtonStyle
import dev.kevin.kevboulon.ui.components.LocalAnimated
import dev.kevin.kevboulon.ui.components.MAX_STARS
import dev.kevin.kevboulon.ui.components.Mascot
import dev.kevin.kevboulon.ui.components.Mood
import dev.kevin.kevboulon.ui.components.OutlinedText
import dev.kevin.kevboulon.ui.components.Panel
import dev.kevin.kevboulon.ui.components.ProgressPill
import dev.kevin.kevboulon.ui.text.label
import dev.kevin.kevboulon.ui.text.stageName
import dev.kevin.kevboulon.ui.text.victoryTitle
import dev.kevin.kevboulon.ui.theme.AtelierColors
import dev.kevin.kevboulon.ui.theme.AtelierTheme
import dev.kevin.kevboulon.ui.theme.Dimens
import dev.kevin.kevboulon.ui.theme.Spacing
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Victoire. Le bouton « niveau suivant » est là tout de suite, sous le pouce : la fête (titre, Toki,
 * étoiles qui tombent une à une, confettis) se joue autour sans jamais faire attendre.
 */
@Composable
fun WinOverlay(
    overlay: Overlay.Won,
    mode: GameMode,
    onEvent: (GameEvent) -> Unit,
    onStar: (Int) -> Unit,
    onChest: () -> Unit,
) {
    val animated = LocalAnimated.current
    var shown by remember { mutableIntStateOf(if (animated) 0 else overlay.stars) }
    LaunchedEffect(Unit) {
        if (animated) {
            repeat(overlay.stars) { i ->
                delay(STAGGER_MS)
                shown = i + 1
                onStar(i)
            }
            delay(STAGGER_MS)
        }
        if (overlay.chest >= 0) onChest()
    }
    Scrim(Modifier.testTag("victoire")) {
        if (animated) Confetti(Modifier.fillMaxSize())
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val screen = maxHeight
            val buttonTop = screen * BUTTON_AT
            Column(
                Modifier
                    .fillMaxWidth()
                    .height(buttonTop)
                    .padding(horizontal = Spacing.l)
                    .padding(top = Spacing.l),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.m, Alignment.CenterVertically),
            ) {
                OutlinedText(
                    stringResource(victoryTitle(overlay.title)),
                    AtelierTheme.type.display,
                    AtelierColors.Ink,
                    Modifier.semantics { heading() },
                    fill = Brush.verticalGradient(listOf(AtelierColors.White, AtelierColors.Sun)),
                    outlineWidth = Dimens.titleOutline,
                )
                Mascot(Mood.CHEER, Modifier.size(min(Dimens.mascot, screen * MASCOT_SHARE)))
                Stars(overlay.stars, shown)
                Panel(Modifier.widthIn(max = Dimens.menuMaxWidth).fillMaxWidth()) { Rewards(overlay) }
            }
            Column(
                Modifier.align(Alignment.TopCenter).offset(y = buttonTop),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                AppButton(
                    when (mode) {
                        is GameMode.Route -> stringResource(Res.string.game_level, mode.number + 1)
                        is GameMode.Daily -> stringResource(Res.string.win_continue)
                    },
                    { onEvent(GameEvent.NextClicked) },
                    Modifier.widthIn(min = Dimens.buttonMinWidth).testTag("suivant"),
                    ButtonStyle.PRIMARY,
                )
                if (mode is GameMode.Route) {
                    AppButton(
                        stringResource(Res.string.pause_home),
                        { onEvent(GameEvent.HomeClicked) },
                        Modifier.testTag("victoire-accueil"),
                        ButtonStyle.GHOST,
                        small = true,
                    )
                }
            }
        }
    }
}

/** Les étoiles gagnées tombent une à une, avec un rebond ; les autres restent creuses. */
@Composable
private fun Stars(
    earned: Int,
    shown: Int,
) {
    val label = pluralStringResource(Res.plurals.stars, earned, earned)
    Row(Modifier.semantics { contentDescription = label }, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        repeat(MAX_STARS) { i ->
            val lit = i < shown
            val scale = remember { Animatable(1f) }
            LaunchedEffect(lit) {
                if (lit) {
                    scale.snapTo(POP_FROM)
                    scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
                }
            }
            Icon(
                AtelierIcons.Star,
                contentDescription = null,
                tint = if (lit) AtelierColors.Sun else AtelierColors.White.copy(alpha = EMPTY_STAR),
                modifier =
                    Modifier.size(starSize(i)).graphicsLayer {
                        scaleX = scale.value
                        scaleY = scale.value
                    },
            )
        }
    }
}

private fun starSize(index: Int): Dp = if (index == 1) Dimens.starBig else Dimens.starBig * SIDE_STAR

/** Ce que la victoire rapporte : la phrase sur la performance, puis la prochaine récompense, toujours visible. */
@Composable
private fun Rewards(overlay: Overlay.Won) {
    Text(
        stringResource(
            when (overlay.stars) {
                MAX_STARS -> Res.string.win_praise_3
                2 -> Res.string.win_praise_2
                else -> Res.string.win_praise_1
            },
        ),
        style = AtelierTheme.type.bodyStrong,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    Text(
        movesText(overlay.moves, overlay.par),
        style = AtelierTheme.type.body,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().testTag("coups"),
    )
    when {
        overlay.chest >= 0 ->
            Text(
                stringResource(Res.string.win_chest_open, stringResource(stageName(overlay.chest))),
                style = AtelierTheme.type.body,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().testTag("coffre"),
            )
        overlay.toChest > 0 -> {
            ProgressPill((Campaign.STAGE - overlay.toChest) / Campaign.STAGE.toFloat(), Modifier.fillMaxWidth())
            Text(
                pluralStringResource(Res.plurals.chest_in, overlay.toChest, overlay.toChest),
                style = AtelierTheme.type.label,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    overlay.unlocks?.let {
        Text(
            stringResource(Res.string.win_unlock, stringResource(it.label)),
            style = AtelierTheme.type.body,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    if (overlay.streak > 0) {
        Text(
            pluralStringResource(Res.plurals.streak, overlay.streak, overlay.streak),
            style = AtelierTheme.type.body,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** La performance, nommée : le chemin le plus court, ou combien il en comptait. */
@Composable
private fun movesText(
    moves: Int,
    par: Int,
): String =
    when {
        par > 0 && moves <= par -> pluralStringResource(Res.plurals.win_moves_best, moves, moves)
        par > 0 -> pluralStringResource(Res.plurals.win_moves, moves, moves) + " " + pluralStringResource(Res.plurals.win_par, par, par)
        else -> pluralStringResource(Res.plurals.win_moves, moves, moves)
    }

private const val STAGGER_MS = 300L
private const val BUTTON_AT = 0.72f
private const val MASCOT_SHARE = 0.2f
private const val POP_FROM = 0.2f
private const val EMPTY_STAR = 0.35f
private const val SIDE_STAR = 0.8f
