package dev.kevin.kevboulon.ui.theme

import androidx.compose.ui.graphics.Color
import dev.kevin.kevboulon.domain.model.Dest

/**
 * Palette : tout ce qui se joue est saturé, tout le reste est pâle (sable, papier). Une seule couleur
 * d'action, le turquoise, qu'aucune destination n'utilise. Les sept destinations restent distinctes
 * pour les trois daltonismes (vérifié par les tests) et portent chacune un pictogramme.
 */
object GareColors {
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
    val Quay = Color(0xFFDCE7EA)
    val QuayLine = Color(0xFFA9C0C6)
    val Glass = Color(0xFF23344A)
    val White = Color(0xFFFFFFFF)
    val Shadow = Color(0x33301808)
    val Scrim = Color(0xB82A1608)
    val Mystery = Color(0xFF9A8C7E)
}

/** Couleur d'une destination et sa nuance sombre (contours, pictogramme sur fond clair). */
data class DestColors(
    val main: Color,
    val dark: Color,
)

val Dest.colors: DestColors
    get() =
        when (this) {
            Dest.PLAGE -> DestColors(Color(0xFF45ADF7), Color(0xFF1E78C2))
            Dest.MARCHE -> DestColors(Color(0xFFF07A1C), Color(0xFFB55208))
            Dest.MONTAGNE -> DestColors(Color(0xFF5B3CA8), Color(0xFF3B2478))
            Dest.VILLAGE -> DestColors(Color(0xFF1E9450), Color(0xFF0F6634))
            Dest.PORT -> DestColors(Color(0xFFF06BB0), Color(0xFFB5387A))
            Dest.VILLE -> DestColors(Color(0xFFAE1D24), Color(0xFF7A0F16))
            Dest.STADE -> DestColors(Color(0xFFFFD12E), Color(0xFF8F6E00))
        }

/**
 * Couleur du pictogramme posé sur la couleur de la destination : blanc sur les teintes sombres, encre
 * sur les teintes claires, pour un contraste d'au moins 3:1 (vérifié par les tests).
 */
val Dest.glyph: Color
    get() =
        when (this) {
            Dest.MONTAGNE, Dest.VILLAGE, Dest.VILLE -> GareColors.White
            Dest.PLAGE, Dest.MARCHE, Dest.PORT, Dest.STADE -> GareColors.Ink
        }
