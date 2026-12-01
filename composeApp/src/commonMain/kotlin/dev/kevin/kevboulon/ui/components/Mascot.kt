package dev.kevin.kevboulon.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.clearAndSetSemantics
import dev.kevin.kevboulon.ui.theme.AtelierColors

/** Humeurs de Toki, le pic-vert menuisier. */
enum class Mood { HAPPY, CHEER, SAD }

/**
 * Toki, le pic-vert menuisier : calotte rouge, long bec, tablier de cuir avec son crayon et sa clé.
 * Dessiné en code, il reste net à toutes les tailles et suit l'humeur du moment : content, ravi
 * (bec ouvert, ailes levées), ou déçu (tête basse).
 */
@Composable
fun Mascot(
    mood: Mood,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier.clearAndSetSemantics {}) { drawMascot(mood) }
}

@Suppress("LongMethod")
private fun DrawScope.drawMascot(mood: Mood) {
    val u = size.minDimension / UNITS
    val left = (size.width - UNITS * u) / 2
    val top = (size.height - UNITS * u) / 2

    fun at(
        x: Float,
        y: Float,
    ) = Offset(left + x * u, top + y * u)

    fun oval(
        color: Color,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
    ) = drawOval(color, at(x, y), Size(w * u, h * u))

    fun box(
        color: Color,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        r: Float,
    ) = drawRoundRect(color, at(x, y), Size(w * u, h * u), CornerRadius(r * u))

    val sad = mood == Mood.SAD
    val cheer = mood == Mood.CHEER
    // Ombre au sol, queue et pattes.
    drawOval(AtelierColors.Shadow, at(22f, 90f), Size(56 * u, 8 * u))
    val tail =
        Path().apply {
            moveTo(left + 36 * u, top + 78 * u)
            lineTo(left + 24 * u, top + 95 * u)
            lineTo(left + 44 * u, top + 86 * u)
            close()
        }
    drawPath(tail, MascotColors.GreenDark)
    for (x in listOf(42f, 56f)) {
        drawLine(MascotColors.Beak, at(x, 84f), at(x, 92f), 2.6f * u, StrokeCap.Round)
        drawLine(MascotColors.Beak, at(x, 92f), at(x + 4f, 93f), 2.2f * u, StrokeCap.Round)
    }
    // Corps et ventre.
    oval(MascotColors.GreenDark, 25f, 36f, 52f, 54f)
    oval(MascotColors.Green, 27f, 38f, 48f, 50f)
    oval(MascotColors.Belly, 40f, 50f, 30f, 36f)
    // Tablier de menuisier : cuir, poche, crayon et petite clé.
    val apron =
        Path().apply {
            moveTo(left + 38 * u, top + 58 * u)
            lineTo(left + 70 * u, top + 58 * u)
            lineTo(left + 67 * u, top + 86 * u)
            quadraticTo(left + 54 * u, top + 90 * u, left + 41 * u, top + 86 * u)
            close()
        }
    drawPath(apron, MascotColors.Leather)
    drawPath(apron, MascotColors.LeatherDark, style = Stroke(1.6f * u))
    drawLine(MascotColors.LeatherDark, at(38f, 58f), at(46f, 46f), 1.8f * u, StrokeCap.Round)
    drawLine(MascotColors.LeatherDark, at(70f, 58f), at(64f, 46f), 1.8f * u, StrokeCap.Round)
    box(MascotColors.LeatherDark, 45f, 68f, 18f, 11f, 2.5f)
    box(MascotColors.Pencil, 48f, 61f, 3.5f, 12f, 1f)
    drawLine(AtelierColors.Ink, at(49.7f, 59.5f), at(49.7f, 61.5f), 2f * u, StrokeCap.Round)
    drawLine(AtelierColors.Steel, at(57f, 62f), at(57f, 72f), 2.6f * u, StrokeCap.Round)
    drawCircle(AtelierColors.Steel, 2.6f * u, at(57f, 61f))
    drawCircle(MascotColors.Leather, 1.2f * u, at(57f, 60f))
    // Aile : levée de joie, ou repliée.
    val wingAngle =
        if (cheer) {
            -55f
        } else if (sad) {
            12f
        } else {
            0f
        }
    rotate(wingAngle, at(33f, 52f)) {
        oval(MascotColors.GreenDark, 22f, 48f, 18f, 30f)
        oval(MascotColors.Green, 23.5f, 49.5f, 15f, 26f)
        drawLine(MascotColors.GreenDark, at(27f, 58f), at(33f, 70f), 1.4f * u, StrokeCap.Round)
    }
    // Tête (penchée quand il est déçu).
    rotate(if (sad) 10f else 0f, at(48f, 40f)) {
        oval(MascotColors.GreenDark, 31f, 12f, 38f, 36f)
        oval(MascotColors.Green, 33f, 14f, 34f, 32f)
        // Calotte rouge et petite huppe.
        val cap =
            Path().apply {
                moveTo(left + 34 * u, top + 24 * u)
                quadraticTo(left + 44 * u, top + 4 * u, left + 64 * u, top + 16 * u)
                lineTo(left + 58 * u, top + 22 * u)
                quadraticTo(left + 46 * u, top + 16 * u, left + 34 * u, top + 24 * u)
                close()
            }
        drawPath(cap, MascotColors.Red)
        drawLine(MascotColors.Red, at(41f, 14f), at(36f, 6f), 3.4f * u, StrokeCap.Round)
        // Bec : fermé, ouvert de joie ou baissé.
        val beak = Path()
        if (cheer) {
            beak.moveTo(left + 64 * u, top + 27 * u)
            beak.lineTo(left + 90 * u, top + 22 * u)
            beak.lineTo(left + 66 * u, top + 32 * u)
            beak.lineTo(left + 88 * u, top + 38 * u)
            beak.lineTo(left + 64 * u, top + 36 * u)
            beak.close()
        } else {
            beak.moveTo(left + 64 * u, top + 27 * u)
            beak.lineTo(left + 91 * u, top + (if (sad) 36 else 31) * u)
            beak.lineTo(left + 64 * u, top + 36 * u)
            beak.close()
        }
        drawPath(beak, MascotColors.Beak)
        drawPath(beak, MascotColors.BeakDark, style = Stroke(1.2f * u))
        // Œil.
        drawCircle(AtelierColors.White, 6.5f * u, at(54f, 28f))
        if (cheer) {
            val smile =
                Path().apply {
                    moveTo(left + 50 * u, top + 29 * u)
                    quadraticTo(left + 54 * u, top + 23 * u, left + 58 * u, top + 29 * u)
                }
            drawPath(smile, AtelierColors.Ink, style = Stroke(2.4f * u, cap = StrokeCap.Round))
        } else {
            val drop = if (sad) 1.6f else 0f
            drawCircle(AtelierColors.Ink, 3.4f * u, at(55.5f, 28f + drop))
            drawCircle(AtelierColors.White, 1.2f * u, at(54.5f, 26.8f + drop))
            if (sad) drawLine(MascotColors.GreenDark, at(48f, 23.5f), at(60f, 25.5f), 2.6f * u, StrokeCap.Round)
        }
        // Joue.
        drawCircle(MascotColors.Cheek, 3f * u, at(47f, 35f))
    }
}

private object MascotColors {
    val Green = Color(0xFF6DAF3B)
    val GreenDark = Color(0xFF3E7A1E)
    val Belly = Color(0xFFE9E6A6)
    val Red = Color(0xFFD9423B)
    val Beak = Color(0xFFE7B53C)
    val BeakDark = Color(0xFF9C6D0E)
    val Leather = Color(0xFFA8683A)
    val LeatherDark = Color(0xFF6E3F1E)
    val Pencil = Color(0xFFFFC53D)
    val Cheek = Color(0x55FF7A6B)
}

private const val UNITS = 100f
