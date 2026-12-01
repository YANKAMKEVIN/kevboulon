package dev.kevin.kevboulon.ui.game

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import dev.kevin.kevboulon.domain.campaign.Lesson
import dev.kevin.kevboulon.domain.model.Refusal
import dev.kevin.kevboulon.domain.rules.Rules
import dev.kevin.kevboulon.domain.session.Hint
import dev.kevin.kevboulon.domain.session.HintReason
import dev.kevin.kevboulon.game.GameUiState
import dev.kevin.kevboulon.resources.Res
import dev.kevin.kevboulon.resources.blocked_covered
import dev.kevin.kevboulon.resources.blocked_empty
import dev.kevin.kevboulon.resources.blocked_hidden
import dev.kevin.kevboulon.resources.blocked_parked
import dev.kevin.kevboulon.resources.dead_end
import dev.kevin.kevboulon.resources.held_falls
import dev.kevin.kevboulon.resources.held_nothing
import dev.kevin.kevboulon.resources.held_swings
import dev.kevin.kevboulon.resources.hint_drop
import dev.kevin.kevboulon.resources.hint_none
import dev.kevin.kevboulon.resources.hint_room
import dev.kevin.kevboulon.resources.hint_swing
import dev.kevin.kevboulon.resources.last_hole
import dev.kevin.kevboulon.resources.lesson_hidden
import dev.kevin.kevboulon.resources.lesson_move
import dev.kevin.kevboulon.resources.lesson_swing
import dev.kevin.kevboulon.resources.lesson_undo
import dev.kevin.kevboulon.resources.upcoming
import dev.kevin.kevboulon.ui.components.AtelierIcons
import dev.kevin.kevboulon.ui.text.label
import dev.kevin.kevboulon.ui.text.plankName
import dev.kevin.kevboulon.ui.theme.AtelierColors
import dev.kevin.kevboulon.ui.theme.AtelierTheme
import dev.kevin.kevboulon.ui.theme.Dimens
import dev.kevin.kevboulon.ui.theme.Spacing
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private enum class Tone(
    val background: Color,
    val border: Color,
) {
    INFO(AtelierColors.Paper, AtelierColors.SandLine),
    ADVICE(AtelierColors.Paper, AtelierColors.Sun),
    WARNING(AtelierColors.Paper, AtelierColors.Danger),
}

private class Message(
    val text: String,
    val tone: Tone,
    val icon: ImageVector?,
)

/**
 * Bandeau de conseil, de hauteur fixe : une seule phrase à la fois, la plus utile sur le moment
 * (pourquoi c'est bloqué, l'indice demandé, l'impasse, la leçon du niveau, la nouveauté qui approche).
 */
@Composable
fun MessageStrip(
    state: GameUiState,
    modifier: Modifier = Modifier,
) {
    val message = messageFor(state)
    Box(
        modifier.fillMaxWidth().height(Dimens.messageStrip).padding(horizontal = Spacing.m, vertical = Spacing.xxs),
        contentAlignment = Alignment.Center,
    ) {
        if (message != null) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(Dimens.cardRadius))
                    .background(message.tone.background)
                    .border(Dimens.border, message.tone.border, RoundedCornerShape(Dimens.cardRadius))
                    .padding(horizontal = Spacing.m, vertical = Spacing.xxs)
                    .testTag("conseil")
                    .semantics { liveRegion = LiveRegionMode.Polite },
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (message.icon != null) {
                    Icon(message.icon, contentDescription = null, tint = AtelierColors.Ink, modifier = Modifier.size(Dimens.star))
                }
                Text(message.text, style = AtelierTheme.type.bodyStrong, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun messageFor(state: GameUiState): Message? {
    val blocked = state.blocked
    val hint = state.hint
    val lesson = state.lesson
    val upcoming = state.upcoming
    val preview = state.preview
    val level = state.game.level
    return when {
        blocked != null -> Message(blockedText(state, blocked.reason, blocked.plank), Tone.WARNING, AtelierIcons.Lock)
        hint is Hint.Play -> Message(hintText(state, hint), Tone.ADVICE, AtelierIcons.Hint)
        hint == Hint.Undo || state.deadEnd -> Message(stringResource(Res.string.dead_end), Tone.WARNING, AtelierIcons.Undo)
        hint == Hint.None -> Message(stringResource(Res.string.hint_none), Tone.ADVICE, AtelierIcons.Hint)
        state.selected != null && preview != null ->
            Message(
                when {
                    preview.falls.isNotEmpty() -> stringResource(Res.string.held_falls, plankName(level, preview.falls.first()))
                    preview.swings.isNotEmpty() -> stringResource(Res.string.held_swings, plankName(level, preview.swings.keys.first()))
                    else -> stringResource(Res.string.held_nothing)
                },
                Tone.ADVICE,
                null,
            )
        lesson != null -> Message(stringResource(lesson.text), Tone.ADVICE, null)
        Rules.freeHoles(state.game).countOneBits() == 1 -> Message(stringResource(Res.string.last_hole), Tone.WARNING, null)
        upcoming != null ->
            Message(stringResource(Res.string.upcoming, upcoming.level, stringResource(upcoming.label)), Tone.INFO, AtelierIcons.Lock)
        else -> null
    }
}

/** Pourquoi le toucher est refusé, en nommant la planche qui gêne. */
@Composable
private fun blockedText(
    state: GameUiState,
    reason: Refusal,
    plank: Int?,
): String {
    val name = plankName(state.game.level, plank)
    return when (reason) {
        Refusal.HIDDEN -> stringResource(Res.string.blocked_hidden, name)
        Refusal.COVERED -> stringResource(Res.string.blocked_covered, name)
        Refusal.PARKED -> stringResource(Res.string.blocked_parked)
        Refusal.EMPTY -> stringResource(Res.string.blocked_empty)
    }
}

/** L'indice dit pourquoi ce coup : c'est ce qui apprend à jouer. */
@Composable
private fun hintText(
    state: GameUiState,
    hint: Hint.Play,
): String {
    val name = plankName(state.game.level, hint.plank)
    return when (hint.reason) {
        HintReason.DROP -> stringResource(Res.string.hint_drop, name)
        HintReason.SWING -> stringResource(Res.string.hint_swing, name)
        HintReason.ROOM -> stringResource(Res.string.hint_room)
    }
}

private val Lesson.text: StringResource
    get() =
        when (this) {
            Lesson.MOVE -> Res.string.lesson_move
            Lesson.SWING -> Res.string.lesson_swing
            Lesson.HIDDEN -> Res.string.lesson_hidden
            Lesson.UNDO -> Res.string.lesson_undo
        }
