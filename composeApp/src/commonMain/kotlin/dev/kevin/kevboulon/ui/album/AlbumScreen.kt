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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kevin.kevboulon.domain.campaign.Campaign
import dev.kevin.kevboulon.domain.model.Pattern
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
import dev.kevin.kevboulon.ui.components.AtelierIcons
import dev.kevin.kevboulon.ui.components.MenuScaffold
import dev.kevin.kevboulon.ui.components.ProgressPill
import dev.kevin.kevboulon.ui.text.stageName
import dev.kevin.kevboulon.ui.theme.AtelierColors
import dev.kevin.kevboulon.ui.theme.AtelierTheme
import dev.kevin.kevboulon.ui.theme.Dimens
import dev.kevin.kevboulon.ui.theme.Spacing
import dev.kevin.kevboulon.ui.theme.colors
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AlbumScreen(viewModel: AlbumViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AlbumScreenContent(state, viewModel::onBack)
}

/** Le carnet d'atelier : une page par atelier, tamponnée quand ses dix niveaux sont gagnés. */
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
                style = AtelierTheme.type.bodyStrong,
            )
            state.stages.forEach { Stage(it) }
            if (state.beyond > 0) {
                Text(pluralStringResource(Res.plurals.album_beyond, state.beyond, state.beyond), style = AtelierTheme.type.body)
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
            .background(if (reached) AtelierColors.Paper else AtelierColors.SandDeep)
            .border(Dimens.border, if (card.current) AtelierColors.Action else AtelierColors.SandLine, shape)
            .padding(Spacing.m)
            .testTag("atelier-${card.index}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Stamp(card)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(stringResource(stageName(card.index)), style = AtelierTheme.type.heading)
            if (reached) {
                ProgressPill(card.won / Campaign.STAGE.toFloat(), Modifier.fillMaxWidth())
                Text(
                    stringResource(Res.string.album_progress, card.won, Campaign.STAGE) + " · " +
                        pluralStringResource(Res.plurals.stars, card.stars, card.stars),
                    style = AtelierTheme.type.label,
                )
            } else {
                Text(stringResource(Res.string.album_locked, card.index * Campaign.STAGE + 1), style = AtelierTheme.type.label)
            }
        }
    }
}

/** Le tampon de l'atelier, une tête de boulon : à l'encre de sa couleur une fois gagné, en creux sinon. */
@Composable
private fun Stamp(card: StageCard) {
    val ink = Pattern.entries[card.index % Pattern.entries.size].colors.dark
    val label = stringResource(if (card.stamped) Res.string.album_stamp_done else Res.string.album_stamp_todo)
    Box(Modifier.size(Dimens.stamp).semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        if (card.stamped) {
            Canvas(Modifier.size(Dimens.stamp).rotate(STAMP_TILT).clearAndSetSemantics {}) {
                val r = size.minDimension / 2
                val c = Offset(size.width / 2, size.height / 2)
                drawCircle(ink, r * OUTER, c, style = Stroke(r * RING))
                drawCircle(ink, r * INNER, c, style = Stroke(r * THIN))
                val hex =
                    Path().apply {
                        for (k in 0 until HEX_SIDES) {
                            val a = (k * 60f + 30f) * PI.toFloat() / 180f
                            val p = Offset(c.x + cos(a) * r * HEX, c.y + sin(a) * r * HEX)
                            if (k == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                        }
                        close()
                    }
                drawPath(hex, ink, style = Stroke(r * RING))
                drawLine(ink, Offset(c.x - r * SLOT, c.y), Offset(c.x + r * SLOT, c.y), r * RING)
                drawLine(ink, Offset(c.x, c.y - r * SLOT), Offset(c.x, c.y + r * SLOT), r * RING)
            }
        } else {
            Icon(AtelierIcons.Lock, contentDescription = null, tint = AtelierColors.InkFaint, modifier = Modifier.size(Dimens.icon))
        }
    }
}

private const val STAMP_TILT = -12f
private const val OUTER = 0.9f
private const val INNER = 0.72f
private const val RING = 0.1f
private const val THIN = 0.04f
private const val HEX = 0.46f
private const val SLOT = 0.22f
private const val HEX_SIDES = 6
