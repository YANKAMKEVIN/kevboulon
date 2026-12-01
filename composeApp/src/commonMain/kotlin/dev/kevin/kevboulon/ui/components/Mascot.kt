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
import androidx.compose.ui.semantics.clearAndSetSemantics
import dev.kevin.kevboulon.ui.theme.GareColors

/** Humeurs de Zémi, le minibus mascotte. */
enum class Mood { HAPPY, CHEER, SAD }

/**
 * Zémi, le minibus jaune vu de face : ses phares sont ses yeux, sa calandre sa bouche, et sa galerie
 * déborde de bagages. Dessiné en code, il reste net à toutes les tailles et suit l'humeur du moment.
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

    fun box(
        color: Color,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        r: Float,
    ) = drawRoundRect(color, at(x, y), Size(w * u, h * u), CornerRadius(r * u))

    // Ombre au sol et roues.
    drawOval(GareColors.Shadow, at(14f, 88f), Size(72 * u, 9 * u))
    box(GareColors.Glass, 20f, 78f, 14f, 13f, 4f)
    box(GareColors.Glass, 66f, 78f, 14f, 13f, 4f)
    // Bagages sur la galerie.
    box(MascotColors.Bundle1, 24f, 9f, 20f, 15f, 5f)
    box(MascotColors.Bundle2, 42f, 4f, 22f, 20f, 6f)
    box(MascotColors.Bundle3, 62f, 11f, 15f, 13f, 5f)
    drawLine(GareColors.Ink, at(26f, 16f), at(42f, 16f), 1.6f * u, StrokeCap.Round)
    drawLine(GareColors.Ink, at(53f, 5f), at(53f, 23f), 1.6f * u, StrokeCap.Round)
    box(GareColors.Ink, 18f, 22f, 64f, 5f, 2.5f)
    // Carrosserie.
    box(MascotColors.BodyDark, 12f, 25f, 76f, 62f, 16f)
    box(MascotColors.Body, 14.5f, 27.5f, 71f, 55f, 14f)
    box(GareColors.White.copy(alpha = 0.35f), 19f, 30.5f, 30f, 3f, 1.5f)
    // Pare-brise.
    box(GareColors.Glass, 20f, 34f, 60f, 21f, 8f)
    drawLine(GareColors.White.copy(alpha = 0.3f), at(29f, 51f), at(40f, 38f), 3.5f * u, StrokeCap.Round)
    drawLine(GareColors.White.copy(alpha = 0.2f), at(37f, 51f), at(46f, 40f), 2f * u, StrokeCap.Round)
    // Phares : les yeux.
    val gaze =
        when (mood) {
            Mood.HAPPY -> Offset.Zero
            Mood.CHEER -> Offset(0f, -1.6f * u)
            Mood.SAD -> Offset(0f, 1.8f * u)
        }
    for (x in listOf(30f, 70f)) {
        drawCircle(MascotColors.BodyDark, 9.5f * u, at(x, 67f))
        drawCircle(GareColors.White, 8f * u, at(x, 67f))
        drawCircle(GareColors.Ink, 4.2f * u, at(x, 67f) + gaze)
        drawCircle(GareColors.White, 1.5f * u, at(x - 1.6f, 65.2f) + gaze)
    }
    if (mood == Mood.SAD) {
        drawLine(GareColors.Ink, at(21f, 56.5f), at(36f, 59.5f), 2.4f * u, StrokeCap.Round)
        drawLine(GareColors.Ink, at(79f, 56.5f), at(64f, 59.5f), 2.4f * u, StrokeCap.Round)
    }
    // Calandre : la bouche.
    val mouth = Path()
    when (mood) {
        Mood.HAPPY -> {
            mouth.moveTo(left + 43 * u, top + 68 * u)
            mouth.quadraticTo(left + 50 * u, top + 76 * u, left + 57 * u, top + 68 * u)
            drawPath(mouth, GareColors.Ink, style = Stroke(2.8f * u, cap = StrokeCap.Round))
        }
        Mood.CHEER -> {
            mouth.moveTo(left + 42 * u, top + 66 * u)
            mouth.quadraticTo(left + 50 * u, top + 82 * u, left + 58 * u, top + 66 * u)
            mouth.close()
            drawPath(mouth, GareColors.Ink)
            drawOval(MascotColors.Tongue, at(46.5f, 71f), Size(7 * u, 4.5f * u))
        }
        Mood.SAD -> {
            mouth.moveTo(left + 44 * u, top + 74 * u)
            mouth.quadraticTo(left + 50 * u, top + 68 * u, left + 56 * u, top + 74 * u)
            drawPath(mouth, GareColors.Ink, style = Stroke(2.8f * u, cap = StrokeCap.Round))
        }
    }
    // Pare-chocs.
    box(GareColors.Ink, 15f, 80f, 70f, 6.5f, 3.2f)
}

private object MascotColors {
    val Body = Color(0xFFFFC62E)
    val BodyDark = Color(0xFFC98A06)
    val Bundle1 = Color(0xFF45ADF7)
    val Bundle2 = Color(0xFFF06BB0)
    val Bundle3 = Color(0xFF1E9450)
    val Tongue = Color(0xFFFF7A6B)
}

private const val UNITS = 100f
