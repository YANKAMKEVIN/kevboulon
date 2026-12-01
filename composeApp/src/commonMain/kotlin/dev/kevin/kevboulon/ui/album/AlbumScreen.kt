package dev.kevin.kevboulon.ui.album

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kevin.kevboulon.domain.campaign.Campaign
import dev.kevin.kevboulon.domain.model.Dest
import dev.kevin.kevboulon.presentation.album.AlbumUiState
import dev.kevin.kevboulon.presentation.album.AlbumViewModel
import dev.kevin.kevboulon.presentation.album.StageCard
import dev.kevin.kevboulon.resources.Res
import dev.kevin.kevboulon.resources.album_best_streak
import dev.kevin.kevboulon.resources.album_beyond
import dev.kevin.kevboulon.resources.album_locked
import dev.kevin.kevboulon.resources.album_progress
import dev.kevin.kevboulon.resources.album_stamp_done
import dev.kevin.kevboulon.resources.album_stamp_todo
import dev.kevin.kevboulon.resources.album_title
import dev.kevin.kevboulon.resources.back
import dev.kevin.kevboulon.resources.stars
import dev.kevin.kevboulon.ui.components.GareIcons
import dev.kevin.kevboulon.ui.components.MenuScaffold
import dev.kevin.kevboulon.ui.components.ProgressPill
import dev.kevin.kevboulon.ui.game.drawPictogram
import dev.kevin.kevboulon.ui.text.stageName
import dev.kevin.kevboulon.ui.theme.Dimens
import dev.kevin.kevboulon.ui.theme.GareColors
import dev.kevin.kevboulon.ui.theme.GareTheme
import dev.kevin.kevboulon.ui.theme.Spacing
import dev.kevin.kevboulon.ui.theme.colors
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun AlbumScreen(viewModel: AlbumViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AlbumScreenContent(state, viewModel::onBack)
}

/** Le carnet de route : une page par gare, tamponnée quand ses dix niveaux sont gagnés. */
@Composable
fun AlbumScreenContent(
    state: AlbumUiState,
    onBack: () -> Unit,
) {
    MenuScaffold(stringResource(Res.string.album_title), stringResource(Res.string.back), onBack, "ecran-carnet") {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            Text(
                pluralStringResource(Res.plurals.stars, state.stars, state.stars) + " · " +
                    pluralStringResource(Res.plurals.album_best_streak, state.bestStreak, state.bestStreak),
                style = GareTheme.type.bodyStrong,
            )
            state.stages.forEach { Stage(it) }
            if (state.beyond > 0) {
                Text(pluralStringResource(Res.plurals.album_beyond, state.beyond, state.beyond), style = GareTheme.type.body)
            }
        }
    }
}

@Composable
private fun Stage(card: StageCard) {
    val reached = card.won > 0 || card.current
    val shape = RoundedCornerShape(Dimens.cardRadius)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (reached) GareColors.Paper else GareColors.SandDeep)
            .border(Dimens.border, if (card.current) GareColors.Action else GareColors.SandLine, shape)
            .padding(Spacing.m)
            .testTag("gare-${card.index}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Stamp(card)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(stringResource(stageName(card.index)), style = GareTheme.type.heading)
            if (reached) {
                ProgressPill(card.won / Campaign.STAGE.toFloat(), Modifier.fillMaxWidth())
                Text(
                    stringResource(Res.string.album_progress, card.won, Campaign.STAGE) + " · " +
                        pluralStringResource(Res.plurals.stars, card.stars, card.stars),
                    style = GareTheme.type.label,
                )
            } else {
                Text(stringResource(Res.string.album_locked, card.index * Campaign.STAGE + 1), style = GareTheme.type.label)
            }
        }
    }
}

/** Le tampon de la gare : à l'encre de sa couleur une fois gagné, en creux sinon. */
@Composable
private fun Stamp(card: StageCard) {
    val dest = Dest.entries[card.index % Dest.entries.size]
    val label = stringResource(if (card.stamped) Res.string.album_stamp_done else Res.string.album_stamp_todo)
    Box(Modifier.size(Dimens.stamp).semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        if (card.stamped) {
            Canvas(Modifier.size(Dimens.stamp).rotate(STAMP_TILT).clearAndSetSemantics {}) {
                val r = size.minDimension / 2
                val c = Offset(size.width / 2, size.height / 2)
                drawCircle(dest.colors.dark, r * OUTER, c, style = Stroke(r * RING))
                drawCircle(dest.colors.dark, r * INNER, c, style = Stroke(r * THIN))
                drawPictogram(dest, c, r, dest.colors.dark)
            }
        } else {
            Icon(GareIcons.Lock, contentDescription = null, tint = GareColors.InkFaint, modifier = Modifier.size(Dimens.icon))
        }
    }
}

private const val STAMP_TILT = -12f
private const val OUTER = 0.9f
private const val INNER = 0.72f
private const val RING = 0.1f
private const val THIN = 0.04f
