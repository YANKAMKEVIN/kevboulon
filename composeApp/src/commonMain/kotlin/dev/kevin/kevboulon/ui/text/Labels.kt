package dev.kevin.kevboulon.ui.text

import androidx.compose.runtime.Composable
import dev.kevin.kevboulon.domain.campaign.Feature
import dev.kevin.kevboulon.domain.model.Level
import dev.kevin.kevboulon.domain.model.Pattern
import dev.kevin.kevboulon.resources.Res
import dev.kevin.kevboulon.resources.feature_hidden
import dev.kevin.kevboulon.resources.feature_long
import dev.kevin.kevboulon.resources.feature_middle
import dev.kevin.kevboulon.resources.plank_checks
import dev.kevin.kevboulon.resources.plank_chevrons
import dev.kevin.kevboulon.resources.plank_crosses
import dev.kevin.kevboulon.resources.plank_diamonds
import dev.kevin.kevboulon.resources.plank_dots
import dev.kevin.kevboulon.resources.plank_rings
import dev.kevin.kevboulon.resources.plank_stripes
import dev.kevin.kevboulon.resources.plank_waves
import dev.kevin.kevboulon.resources.stage_0
import dev.kevin.kevboulon.resources.stage_1
import dev.kevin.kevboulon.resources.stage_2
import dev.kevin.kevboulon.resources.stage_3
import dev.kevin.kevboulon.resources.stage_4
import dev.kevin.kevboulon.resources.stage_5
import dev.kevin.kevboulon.resources.win_title_0
import dev.kevin.kevboulon.resources.win_title_1
import dev.kevin.kevboulon.resources.win_title_2
import dev.kevin.kevboulon.resources.win_title_3
import dev.kevin.kevboulon.resources.win_title_4
import dev.kevin.kevboulon.resources.win_title_5
import dev.kevin.kevboulon.resources.win_title_6
import dev.kevin.kevboulon.resources.win_title_7
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Nom d'un motif de planche (la couleur n'est jamais seule : motif à l'écran, nom dans les phrases). */
val Pattern.label: StringResource
    get() =
        when (this) {
            Pattern.STRIPES -> Res.string.plank_stripes
            Pattern.DOTS -> Res.string.plank_dots
            Pattern.CHEVRONS -> Res.string.plank_chevrons
            Pattern.CHECKS -> Res.string.plank_checks
            Pattern.WAVES -> Res.string.plank_waves
            Pattern.DIAMONDS -> Res.string.plank_diamonds
            Pattern.RINGS -> Res.string.plank_rings
            Pattern.CROSSES -> Res.string.plank_crosses
        }

/** « rayée », « à pois »… : le nom de la planche [id] du niveau, à glisser dans une phrase. */
@Composable
fun plankName(
    level: Level,
    id: Int?,
): String = id?.let { level.planks.getOrNull(it) }?.let { stringResource(it.pattern.label) }.orEmpty()

/** Nom d'un atelier de la route. */
fun stageName(stage: Int): StringResource =
    when (stage) {
        0 -> Res.string.stage_0
        1 -> Res.string.stage_1
        2 -> Res.string.stage_2
        3 -> Res.string.stage_3
        4 -> Res.string.stage_4
        else -> Res.string.stage_5
    }

/** Nom d'une nouveauté de la route. */
val Feature.label: StringResource
    get() =
        when (this) {
            Feature.MIDDLE_HOLES -> Res.string.feature_middle
            Feature.LONG_PLANKS -> Res.string.feature_long
            Feature.HIDDEN_HOLES -> Res.string.feature_hidden
        }

/** Titres de victoire : ils tournent d'un niveau à l'autre. */
fun victoryTitle(index: Int): StringResource =
    when (index) {
        0 -> Res.string.win_title_0
        1 -> Res.string.win_title_1
        2 -> Res.string.win_title_2
        3 -> Res.string.win_title_3
        4 -> Res.string.win_title_4
        5 -> Res.string.win_title_5
        6 -> Res.string.win_title_6
        else -> Res.string.win_title_7
    }
