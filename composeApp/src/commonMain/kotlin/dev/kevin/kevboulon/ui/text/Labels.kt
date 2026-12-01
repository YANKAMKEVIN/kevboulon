package dev.kevin.kevboulon.ui.text

import androidx.compose.runtime.Composable
import dev.kevin.kevboulon.domain.campaign.Feature
import dev.kevin.kevboulon.domain.model.Bus
import dev.kevin.kevboulon.domain.model.Dest
import dev.kevin.kevboulon.resources.Res
import dev.kevin.kevboulon.resources.bus_label
import dev.kevin.kevboulon.resources.dest_marche
import dev.kevin.kevboulon.resources.dest_montagne
import dev.kevin.kevboulon.resources.dest_plage
import dev.kevin.kevboulon.resources.dest_port
import dev.kevin.kevboulon.resources.dest_stade
import dev.kevin.kevboulon.resources.dest_village
import dev.kevin.kevboulon.resources.dest_ville
import dev.kevin.kevboulon.resources.feature_long_bus
import dev.kevin.kevboulon.resources.feature_mystery
import dev.kevin.kevboulon.resources.feature_stalls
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
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Nom d'une destination (la couleur n'est jamais seule : pictogramme à l'écran, nom à l'oral). */
val Dest.label: StringResource
    get() =
        when (this) {
            Dest.PLAGE -> Res.string.dest_plage
            Dest.MARCHE -> Res.string.dest_marche
            Dest.MONTAGNE -> Res.string.dest_montagne
            Dest.VILLAGE -> Res.string.dest_village
            Dest.PORT -> Res.string.dest_port
            Dest.VILLE -> Res.string.dest_ville
            Dest.STADE -> Res.string.dest_stade
        }

/** « Minibus Plage, 4 places » pour les lecteurs d'écran. */
@Composable
fun busLabel(bus: Bus): String = pluralStringResource(Res.plurals.bus_label, bus.seats, stringResource(bus.dest.label), bus.seats)

/** Nom d'une gare de la route. */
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
            Feature.LONG_BUS -> Res.string.feature_long_bus
            Feature.STALLS -> Res.string.feature_stalls
            Feature.MYSTERY -> Res.string.feature_mystery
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
