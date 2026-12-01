package dev.kevin.kevboulon.ui.theme

import androidx.compose.ui.graphics.Color
import dev.kevin.kevboulon.domain.model.Pattern

/**
 * Palette : les planches sont peintes de couleurs franches, tout le reste est pâle (papier, contreplaqué).
 * Une seule couleur d'action, le turquoise, qu'aucune planche n'utilise. Les huit planches restent
 * distinctes pour les trois daltonismes (vérifié par les tests) et portent chacune un motif.
 */
object AtelierColors {
    val Sand = Color(0xFFF7EAD2)
    val SandDeep = Color(0xFFEAD7B2)
    val SandLine = Color(0xFFD8BE8F)
    val Paper = Color(0xFFFFFBF3)
    val Ink = Color(0xFF4A2B1A)
    val InkSoft = Color(0xFF6B4E3A)
    val InkFaint = Color(0x666B4E3A)
    val Action = Color(0xFF0E9384)
    val ActionLight = Color(0xFF3CC9B8)
    val ActionDeep = Color(0xFF09695E)
    val Sun = Color(0xFFFFC53D)
    val SunDeep = Color(0xFFD98A0B)
    val Danger = Color(0xFFD9423B)
    val White = Color(0xFFFFFFFF)
    val Shadow = Color(0x33301808)
    val Scrim = Color(0xB82A1608)

    /** Le panneau perforé : contreplaqué clair, chant plus foncé, petits trous de l'établi. */
    val Panel = Color(0xFFE8CD98)
    val PanelEdge = Color(0xFFC4975A)
    val PanelDot = Color(0xFFCDA86E)

    /** Trou fileté du panneau, cerclé de laiton. */
    val Hole = Color(0xFF3B2414)
    val Brass = Color(0xFFC9A227)

    /** Acier des boulons. */
    val Steel = Color(0xFFA7B0B9)
    val SteelLight = Color(0xFFE3E8EC)
    val SteelDark = Color(0xFF59626B)
}

/** Couleur d'une planche et sa nuance sombre (chant, contour). */
data class PlankColors(
    val main: Color,
    val dark: Color,
)

val Pattern.colors: PlankColors
    get() =
        when (this) {
            Pattern.STRIPES -> PlankColors(Color(0xFF45ADF7), Color(0xFF1E78C2))
            Pattern.DOTS -> PlankColors(Color(0xFFF07A1C), Color(0xFFB55208))
            Pattern.CHEVRONS -> PlankColors(Color(0xFF5B3CA8), Color(0xFF3B2478))
            Pattern.CHECKS -> PlankColors(Color(0xFF1E9450), Color(0xFF0F6634))
            Pattern.WAVES -> PlankColors(Color(0xFFF06BB0), Color(0xFFB5387A))
            Pattern.DIAMONDS -> PlankColors(Color(0xFFAE1D24), Color(0xFF7A0F16))
            Pattern.RINGS -> PlankColors(Color(0xFFFFD12E), Color(0xFF8F6E00))
            Pattern.CROSSES -> PlankColors(Color(0xFF1F3A68), Color(0xFF0D1C38))
        }

/**
 * Couleur du motif peint sur la planche : blanc sur les teintes sombres, encre sur les teintes claires,
 * pour un contraste d'au moins 3:1 (vérifié par les tests).
 */
val Pattern.ink: Color
    get() =
        when (this) {
            Pattern.CHEVRONS, Pattern.CHECKS, Pattern.DIAMONDS, Pattern.CROSSES -> AtelierColors.White
            Pattern.STRIPES, Pattern.DOTS, Pattern.WAVES, Pattern.RINGS -> AtelierColors.Ink
        }
