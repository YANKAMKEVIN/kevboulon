package dev.kevin.kevboulon.ui.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import dev.kevin.kevboulon.domain.model.Dest
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pictogramme d'une destination, dessiné dans un carré de côté [size] centré sur [center].
 * Chaque destination a sa silhouette : la règle du jeu ne repose jamais sur la couleur seule.
 */
fun DrawScope.drawPictogram(
    dest: Dest,
    center: Offset,
    size: Float,
    color: Color,
) {
    when (dest) {
        Dest.PLAGE -> plage(center, size, color)
        Dest.MARCHE -> marche(center, size, color)
        Dest.MONTAGNE -> montagne(center, size, color)
        Dest.VILLAGE -> village(center, size, color)
        Dest.PORT -> port(center, size, color)
        Dest.VILLE -> ville(center, size, color)
        Dest.STADE -> stade(center, size, color)
    }
}

private fun DrawScope.plage(
    center: Offset,
    size: Float,
    color: Color,
) {
    val h = size / 2
    val line = Stroke(width = size * 0.15f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    // Deux vagues.
    for (row in 0..1) {
        val y = center.y - h * 0.3f + row * h * 0.62f
        val wave =
            Path().apply {
                moveTo(center.x - h * 0.9f, y)
                quadraticTo(center.x - h * 0.45f, y - h * 0.5f, center.x, y)
                quadraticTo(center.x + h * 0.45f, y + h * 0.5f, center.x + h * 0.9f, y)
            }
        drawPath(wave, color, style = line)
    }
}

private fun DrawScope.marche(
    center: Offset,
    size: Float,
    color: Color,
) {
    val h = size / 2
    val line = Stroke(width = size * 0.15f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    // Panier : anse et corbeille.
    drawArc(
        color,
        180f,
        180f,
        false,
        Offset(center.x - h * 0.5f, center.y - h * 0.85f),
        Size(h, h * 1.1f),
        style = line,
    )
    val basket =
        Path().apply {
            moveTo(center.x - h * 0.9f, center.y - h * 0.15f)
            lineTo(center.x + h * 0.9f, center.y - h * 0.15f)
            lineTo(center.x + h * 0.6f, center.y + h * 0.8f)
            lineTo(center.x - h * 0.6f, center.y + h * 0.8f)
            close()
        }
    drawPath(basket, color)
}

private fun DrawScope.montagne(
    center: Offset,
    size: Float,
    color: Color,
) {
    val h = size / 2
    val peaks =
        Path().apply {
            moveTo(center.x - h, center.y + h * 0.75f)
            lineTo(center.x - h * 0.35f, center.y - h * 0.35f)
            lineTo(center.x - h * 0.05f, center.y + h * 0.1f)
            lineTo(center.x + h * 0.3f, center.y - h * 0.8f)
            lineTo(center.x + h, center.y + h * 0.75f)
            close()
        }
    drawPath(peaks, color)
}

private fun DrawScope.village(
    center: Offset,
    size: Float,
    color: Color,
) {
    val h = size / 2
    // Case : toit pointu et mur.
    val roof =
        Path().apply {
            moveTo(center.x - h, center.y - h * 0.05f)
            lineTo(center.x, center.y - h * 0.9f)
            lineTo(center.x + h, center.y - h * 0.05f)
            close()
        }
    drawPath(roof, color)
    drawRect(color, Offset(center.x - h * 0.6f, center.y + h * 0.1f), Size(h * 1.2f, h * 0.75f))
}

private fun DrawScope.port(
    center: Offset,
    size: Float,
    color: Color,
) {
    val h = size / 2
    val line = Stroke(width = size * 0.15f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    // Ancre.
    drawCircle(color, h * 0.2f, Offset(center.x, center.y - h * 0.7f), style = Stroke(size * 0.11f))
    drawLine(color, Offset(center.x, center.y - h * 0.5f), Offset(center.x, center.y + h * 0.8f), line.width, StrokeCap.Round)
    drawLine(
        color,
        Offset(center.x - h * 0.45f, center.y - h * 0.15f),
        Offset(center.x + h * 0.45f, center.y - h * 0.15f),
        line.width,
        StrokeCap.Round,
    )
    drawArc(
        color,
        20f,
        140f,
        false,
        Offset(center.x - h * 0.8f, center.y - h * 0.75f),
        Size(h * 1.6f, h * 1.55f),
        style = line,
    )
}

private fun DrawScope.ville(
    center: Offset,
    size: Float,
    color: Color,
) {
    val h = size / 2
    // Deux immeubles.
    drawRect(color, Offset(center.x - h * 0.8f, center.y - h * 0.85f), Size(h * 0.8f, h * 1.65f))
    drawRect(color, Offset(center.x + h * 0.15f, center.y - h * 0.3f), Size(h * 0.65f, h * 1.1f))
}

private fun DrawScope.stade(
    center: Offset,
    size: Float,
    color: Color,
) {
    val h = size / 2
    // Ballon : cercle et pentagone.
    drawCircle(color, h * 0.82f, center, style = Stroke(size * 0.13f))
    val pentagon = Path()
    for (i in 0 until PENTAGON) {
        val a = -PI / 2 + i * 2 * PI / PENTAGON
        val x = center.x + (cos(a) * h * 0.36f).toFloat()
        val y = center.y + (sin(a) * h * 0.36f).toFloat()
        if (i == 0) pentagon.moveTo(x, y) else pentagon.lineTo(x, y)
    }
    pentagon.close()
    drawPath(pentagon, color)
}

/** Point d'interrogation des voyageurs « mystère ». */
fun DrawScope.drawQuestionMark(
    center: Offset,
    size: Float,
    color: Color,
) {
    val h = size / 2
    val hook =
        Path().apply {
            moveTo(center.x - h * 0.45f, center.y - h * 0.4f)
            cubicTo(
                center.x - h * 0.45f,
                center.y - h * 1.1f,
                center.x + h * 0.6f,
                center.y - h * 1.1f,
                center.x + h * 0.5f,
                center.y - h * 0.4f,
            )
            cubicTo(center.x + h * 0.45f, center.y - h * 0.05f, center.x, center.y - h * 0.05f, center.x, center.y + h * 0.3f)
        }
    drawPath(hook, color, style = Stroke(width = size * 0.16f, cap = StrokeCap.Round))
    drawCircle(color, size * 0.1f, Offset(center.x, center.y + h * 0.75f))
}

private const val PENTAGON = 5
