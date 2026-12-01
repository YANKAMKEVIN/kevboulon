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
import dev.kevin.kevboulon.domain.model.Blocker
import dev.kevin.kevboulon.domain.session.Hint
import dev.kevin.kevboulon.domain.session.HintReason
import dev.kevin.kevboulon.game.GameUiState
import dev.kevin.kevboulon.resources.Res
import dev.kevin.kevboulon.resources.blocked_bus
import dev.kevin.kevboulon.resources.blocked_stall
import dev.kevin.kevboulon.resources.dead_end
import dev.kevin.kevboulon.resources.hint_board
import dev.kevin.kevboulon.resources.hint_frees
import dev.kevin.kevboulon.resources.hint_none
import dev.kevin.kevboulon.resources.hint_prepare
import dev.kevin.kevboulon.resources.lesson_blocked
import dev.kevin.kevboulon.resources.lesson_queue
import dev.kevin.kevboulon.resources.lesson_tap
import dev.kevin.kevboulon.resources.lesson_undo
import dev.kevin.kevboulon.resources.quay_last
import dev.kevin.kevboulon.resources.upcoming
import dev.kevin.kevboulon.ui.components.GareIcons
import dev.kevin.kevboulon.ui.text.label
import dev.kevin.kevboulon.ui.theme.Dimens
import dev.kevin.kevboulon.ui.theme.GareColors
import dev.kevin.kevboulon.ui.theme.GareTheme
import dev.kevin.kevboulon.ui.theme.Spacing
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private enum class Tone(
    val background: Color,
    val border: Color,
) {
    INFO(GareColors.Paper, GareColors.SandLine),
    ADVICE(GareColors.Paper, GareColors.Sun),
    WARNING(GareColors.Paper, GareColors.Danger),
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
                    Icon(message.icon, contentDescription = null, tint = GareColors.Ink, modifier = Modifier.size(Dimens.star))
                }
                Text(message.text, style = GareTheme.type.bodyStrong, maxLines = 2, overflow = TextOverflow.Ellipsis)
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
    return when {
        blocked != null ->
            Message(
                stringResource(if (blocked.by is Blocker.ByBus) Res.string.blocked_bus else Res.string.blocked_stall),
                Tone.WARNING,
                GareIcons.Lock,
            )
        hint is Hint.Play -> Message(hintText(hint), Tone.ADVICE, GareIcons.Hint)
        hint == Hint.Undo || state.deadEnd -> Message(stringResource(Res.string.dead_end), Tone.WARNING, GareIcons.Undo)
        hint == Hint.None -> Message(stringResource(Res.string.hint_none), Tone.ADVICE, GareIcons.Hint)
        lesson != null -> Message(stringResource(lesson.text), Tone.ADVICE, null)
        state.game.freeSlots == 1 -> Message(stringResource(Res.string.quay_last), Tone.WARNING, null)
        upcoming != null ->
            Message(stringResource(Res.string.upcoming, upcoming.level, stringResource(upcoming.label)), Tone.INFO, GareIcons.Lock)
        else -> null
    }
}

/** L'indice dit pourquoi ce minibus : c'est ce qui apprend à jouer. */
@Composable
private fun hintText(hint: Hint.Play): String =
    when (hint.reason) {
        HintReason.BOARD_NOW -> stringResource(Res.string.hint_board, stringResource(hint.wanted.label))
        HintReason.FREES -> stringResource(Res.string.hint_frees, stringResource(hint.wanted.label))
        HintReason.PREPARE -> stringResource(Res.string.hint_prepare)
    }

private val Lesson.text: StringResource
    get() =
        when (this) {
            Lesson.TAP -> Res.string.lesson_tap
            Lesson.BLOCKED -> Res.string.lesson_blocked
            Lesson.QUEUE -> Res.string.lesson_queue
            Lesson.UNDO -> Res.string.lesson_undo
        }
