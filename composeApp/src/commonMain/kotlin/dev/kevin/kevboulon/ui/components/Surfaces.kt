package dev.kevin.kevboulon.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import dev.kevin.kevboulon.ui.theme.AtelierColors
import dev.kevin.kevboulon.ui.theme.AtelierTheme
import dev.kevin.kevboulon.ui.theme.Dimens
import dev.kevin.kevboulon.ui.theme.Spacing

/** Fond de tous les écrans : sable clair qui fonce doucement vers le bas, contenu dans la zone sûre. */
@Composable
fun ScreenBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(AtelierColors.Sand, AtelierColors.SandDeep)))
            .safeDrawingPadding(),
        content = content,
    )
}

/** Carte de papier : le support des textes hors du plateau. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(Dimens.cardRadius))
            .background(AtelierColors.Paper)
            .border(Dimens.border, AtelierColors.SandLine, RoundedCornerShape(Dimens.cardRadius))
            .padding(Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
        content = content,
    )
}

/** Écran secondaire (réglages, carnet) : bouton retour, titre, contenu centré de largeur bornée. */
@Composable
fun MenuScaffold(
    title: String,
    backLabel: String,
    onBack: () -> Unit,
    tag: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    ScreenBackground(Modifier.testTag(tag)) {
        Column(Modifier.fillMaxSize().padding(horizontal = Spacing.l)) {
            Row(Modifier.fillMaxWidth().height(Dimens.topBar), verticalAlignment = Alignment.CenterVertically) {
                RoundIconButton(AtelierIcons.Back, backLabel, onBack, Modifier.testTag("retour"))
                Text(title, style = AtelierTheme.type.title, modifier = Modifier.padding(start = Spacing.m).semantics { heading() })
            }
            Column(
                Modifier.widthIn(max = Dimens.contentMaxWidth).fillMaxWidth().align(Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(Spacing.m),
                content = content,
            )
        }
    }
}

/** Rangée d'étoiles : [count] pleines sur [of]. La couleur n'est pas seule à parler : les vides sont creuses. */
@Composable
fun StarRow(
    count: Int,
    modifier: Modifier = Modifier,
    of: Int = MAX_STARS,
    size: Dp = Dimens.star,
) {
    Row(modifier.clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
        repeat(of) { i ->
            Icon(
                AtelierIcons.Star,
                contentDescription = null,
                tint = if (i < count) AtelierColors.Sun else AtelierColors.InkFaint,
                modifier = Modifier.size(size),
            )
        }
    }
}

/** Jauge de progression en pilule (vers le prochain coffre). */
@Composable
fun ProgressPill(
    fraction: Float,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .height(Dimens.progressBar)
            .clip(CircleShape)
            .background(AtelierColors.SandLine),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(MIN_FILL, 1f))
                .height(Dimens.progressBar)
                .clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(AtelierColors.Sun, AtelierColors.SunDeep))),
        )
    }
}

const val MAX_STARS = 3
private const val MIN_FILL = 0.04f
