package dev.kevin.kevboulon.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Texte « bombé » : un contour sombre épais sous un remplissage clair (uni ou en dégradé).
 * C'est la convention du genre pour un texte blanc sur un bouton saturé, et pour les titres d'émotion.
 */
@Composable
fun OutlinedText(
    text: String,
    style: TextStyle,
    outline: Color,
    modifier: Modifier = Modifier,
    fill: Brush? = null,
    outlineWidth: Dp = 4.dp,
    textAlign: TextAlign = TextAlign.Center,
    maxLines: Int = Int.MAX_VALUE,
) {
    val width = with(LocalDensity.current) { outlineWidth.toPx() }
    Box(modifier) {
        Text(
            text,
            style = style.copy(color = outline, drawStyle = Stroke(width = width, join = StrokeJoin.Round)),
            textAlign = textAlign,
            maxLines = maxLines,
            modifier = Modifier.clearAndSetSemantics {},
        )
        Text(text, style = if (fill != null) style.copy(brush = fill) else style, textAlign = textAlign, maxLines = maxLines)
    }
}
