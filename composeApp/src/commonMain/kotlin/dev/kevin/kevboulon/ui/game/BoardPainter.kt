package dev.kevin.kevboulon.ui.game

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import dev.kevin.kevboulon.domain.model.Bus
import dev.kevin.kevboulon.domain.model.Dest
import dev.kevin.kevboulon.domain.model.Level
import dev.kevin.kevboulon.scene.BoardGeometry
import dev.kevin.kevboulon.scene.Placement
import dev.kevin.kevboulon.ui.theme.DestColors
import dev.kevin.kevboulon.ui.theme.GareColors
import dev.kevin.kevboulon.ui.theme.colors
import dev.kevin.kevboulon.ui.theme.glyph
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Le décor fixe : le quai et ses places, le couloir de la file, la cour et ses étals. */
fun DrawScope.drawStation(
    g: BoardGeometry,
    level: Level,
) {
    // Quai : une dalle claire et une place par minibus.
    drawRect(GareColors.Quay, Offset.Zero, Size(g.width, g.quayHeight))
    drawLine(GareColors.QuayLine, Offset(0f, g.quayHeight), Offset(g.width, g.quayHeight), g.quayCell * 0.08f)
    val bayWidth = g.quayCell * 1.14f
    for (slot in 0 until level.slots) {
        drawRoundRect(
            GareColors.White.copy(alpha = 0.55f),
            Offset(g.slotX(slot) - bayWidth / 2, g.quayCell * 0.04f),
            Size(bayWidth, g.quayHeight - g.quayCell * 0.16f),
            CornerRadius(g.quayCell * 0.2f),
        )
    }
    // Couloir de la file.
    drawRoundRect(
        GareColors.Paper.copy(alpha = 0.7f),
        Offset(g.width * 0.02f, g.quayHeight + g.token * 0.1f),
        Size(g.width * 0.96f, g.queueHeight - g.token * 0.16f),
        CornerRadius(g.token * 0.5f),
    )
    // Cour.
    val pad = g.cell * 0.1f
    drawRoundRect(
        GareColors.SandLine,
        Offset(g.yardLeft - pad, g.yardTop - pad),
        Size(g.yardWidth + 2 * pad, g.yardHeight + 2 * pad),
        CornerRadius(g.cell * 0.3f),
    )
    drawRoundRect(
        GareColors.SandDeep,
        Offset(g.yardLeft - pad / 2, g.yardTop - pad / 2),
        Size(g.yardWidth + pad, g.yardHeight + pad),
        CornerRadius(g.cell * 0.26f),
    )
    for (x in 1 until level.width) {
        for (y in 1 until level.height) {
            drawCircle(GareColors.SandLine, g.cell * 0.035f, Offset(g.yardLeft + x * g.cell, g.yardTop + y * g.cell))
        }
    }
    level.blocks.forEach { drawStall(Offset(g.yardLeft + (it.x + 0.5f) * g.cell, g.yardTop + (it.y + 0.5f) * g.cell), g.cell) }
}

/** Les places libres du quai : en pointillé, rouges quand il n'en reste qu'une (jauge de danger). */
fun DrawScope.drawFreeBays(
    g: BoardGeometry,
    free: List<Int>,
) {
    val bayWidth = g.quayCell * 1.14f
    val color = if (free.size <= 1) GareColors.Danger else GareColors.QuayLine
    val dash = PathEffect.dashPathEffect(floatArrayOf(g.quayCell * 0.22f, g.quayCell * 0.16f))
    free.forEach { slot ->
        drawRoundRect(
            color,
            Offset(g.slotX(slot) - bayWidth / 2, g.quayCell * 0.04f),
            Size(bayWidth, g.quayHeight - g.quayCell * 0.16f),
            CornerRadius(g.quayCell * 0.2f),
            style = Stroke(g.quayCell * 0.06f, pathEffect = dash),
        )
    }
}

/** Étal de marché : un auvent rayé rouge et blanc vu de dessus. */
private fun DrawScope.drawStall(
    center: Offset,
    cell: Float,
) {
    val s = cell * 0.78f
    val topLeft = Offset(center.x - s / 2, center.y - s / 2)
    drawRoundRect(GareColors.Shadow, topLeft + Offset(cell * 0.03f, cell * 0.06f), Size(s, s), CornerRadius(cell * 0.12f))
    drawRoundRect(GareColors.Paper, topLeft, Size(s, s), CornerRadius(cell * 0.12f))
    val stripe = s / STALL_STRIPES
    for (i in 0 until STALL_STRIPES step 2) {
        drawRect(GareColors.Danger, Offset(topLeft.x + i * stripe, topLeft.y + s * 0.08f), Size(stripe, s * 0.84f))
    }
    drawRoundRect(GareColors.Ink, topLeft, Size(s, s), CornerRadius(cell * 0.12f), style = Stroke(cell * 0.05f))
}

/**
 * Un minibus vu de dessus, posé selon [p] : carrosserie de la couleur de sa destination, pare-brise
 * et chevron à l'avant, pastille du pictogramme, puis ses sièges ([boarded] sont occupés).
 * [glow] (0..1) l'entoure d'un halo doré (indice), [flash] (0..1) d'un halo rouge (il barre la route).
 */
fun DrawScope.drawBus(
    bus: Bus,
    p: Placement,
    boarded: Int,
    glow: Float = 0f,
    flash: Float = 0f,
) {
    if (p.alpha <= 0f) return
    val c = p.cell
    val w = c * 0.8f
    val l = bus.len * c - c * 0.12f
    val colors = bus.dest.colors
    val corner = CornerRadius(c * 0.22f)
    translate(p.x, p.y) {
        rotate(p.angle, Offset.Zero) {
            val topLeft = Offset(-w / 2, -l / 2)
            if (glow > 0f) halo(topLeft, w, l, c, GareColors.Sun, glow)
            if (flash > 0f) halo(topLeft, w, l, c, GareColors.Danger, flash)
            drawRoundRect(
                GareColors.Shadow.copy(alpha = GareColors.Shadow.alpha * p.alpha),
                topLeft + Offset(0f, c * 0.07f),
                Size(w, l),
                corner,
            )
            drawRoundRect(colors.dark.copy(alpha = p.alpha), topLeft, Size(w, l), corner)
            val rim = c * 0.055f
            drawRoundRect(
                colors.main.copy(alpha = p.alpha),
                topLeft + Offset(rim, rim),
                Size(w - 2 * rim, l - 2 * rim),
                CornerRadius(c * 0.17f),
            )
            // Reflet sur le flanc gauche : donne le volume « bonbon ».
            drawRoundRect(
                GareColors.White.copy(alpha = 0.22f * p.alpha),
                topLeft + Offset(rim * 1.6f, c * 0.3f),
                Size(c * 0.07f, l - c * 0.6f),
                CornerRadius(c * 0.04f),
            )
            drawCab(c, w, l, p.alpha)
            drawSeats(bus, c, boarded, colors, p.alpha)
        }
        // Pastille du pictogramme, près du nez, toujours à l'endroit.
        val nose = bus.len * c / 2 - c * 0.56f
        val rad = p.angle * PI.toFloat() / HALF_TURN
        val badge = Offset(sin(rad) * nose, -cos(rad) * nose)
        drawCircle(GareColors.White.copy(alpha = p.alpha), c * 0.23f, badge)
        drawPictogram(bus.dest, badge, c * 0.27f, colors.dark.copy(alpha = p.alpha))
    }
}

/** Pare-brise, chevron du sens de marche, lunette arrière et phares, dans le repère du minibus. */
private fun DrawScope.drawCab(
    c: Float,
    w: Float,
    l: Float,
    alpha: Float,
) {
    // Pare-brise et chevron (sens de marche), lunette arrière.
    drawRoundRect(
        GareColors.Glass.copy(alpha = alpha),
        Offset(-w / 2 + c * 0.13f, -l / 2 + c * 0.09f),
        Size(w - c * 0.26f, c * 0.2f),
        CornerRadius(c * 0.07f),
    )
    val chevron =
        Path().apply {
            moveTo(-c * 0.13f, -l / 2 + c * 0.24f)
            lineTo(0f, -l / 2 + c * 0.13f)
            lineTo(c * 0.13f, -l / 2 + c * 0.24f)
        }
    drawPath(
        chevron,
        GareColors.White.copy(alpha = alpha),
        style = Stroke(c * 0.06f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    drawRoundRect(
        GareColors.Glass.copy(alpha = 0.8f * alpha),
        Offset(-w / 2 + c * 0.18f, l / 2 - c * 0.17f),
        Size(w - c * 0.36f, c * 0.08f),
        CornerRadius(c * 0.04f),
    )
    // Phares.
    drawCircle(GareColors.Sun.copy(alpha = alpha), c * 0.055f, Offset(-w / 2 + c * 0.12f, -l / 2 + c * 0.05f))
    drawCircle(GareColors.Sun.copy(alpha = alpha), c * 0.055f, Offset(w / 2 - c * 0.12f, -l / 2 + c * 0.05f))
}

/** Les sièges, de l'arrière vers l'avant : pleins pour les voyageurs montés, creux sinon. */
private fun DrawScope.drawSeats(
    bus: Bus,
    c: Float,
    boarded: Int,
    colors: DestColors,
    alpha: Float,
) {
    // Sièges, de l'arrière vers l'avant.
    for (seat in 0 until bus.seats) {
        val s = BoardGeometry.seatLocal(bus.len, seat, c)
        val at = Offset(s.x, s.y)
        if (seat < boarded) {
            drawCircle(colors.dark.copy(alpha = alpha), c * 0.17f, at)
            drawCircle(GareColors.Paper.copy(alpha = alpha), c * 0.125f, at)
        } else {
            drawCircle(colors.dark.copy(alpha = 0.45f * alpha), c * 0.15f, at)
        }
    }
}

private fun DrawScope.halo(
    topLeft: Offset,
    w: Float,
    l: Float,
    c: Float,
    color: Color,
    strength: Float,
) {
    val grow = c * 0.1f
    drawRoundRect(
        color.copy(alpha = 0.85f * strength),
        topLeft - Offset(grow, grow),
        Size(w + 2 * grow, l + 2 * grow),
        CornerRadius(c * 0.3f),
    )
}

/** Un voyageur : un jeton de la couleur de sa destination, marqué de son pictogramme (ou d'un « ? »). */
fun DrawScope.drawTraveler(
    dest: Dest?,
    center: Offset,
    diameter: Float,
    alpha: Float = 1f,
) {
    val r = diameter * 0.44f
    drawCircle(GareColors.Shadow.copy(alpha = GareColors.Shadow.alpha * alpha), r, center + Offset(0f, diameter * 0.06f))
    if (dest == null) {
        drawCircle(GareColors.InkSoft.copy(alpha = alpha), r, center)
        drawCircle(GareColors.Mystery.copy(alpha = alpha), r * 0.86f, center)
        drawQuestionMark(center, diameter * 0.44f, GareColors.White.copy(alpha = alpha))
    } else {
        val colors = dest.colors
        drawCircle(colors.dark.copy(alpha = alpha), r, center)
        drawCircle(colors.main.copy(alpha = alpha), r * 0.86f, center)
        drawPictogram(dest, center, diameter * 0.46f, dest.glyph.copy(alpha = alpha))
    }
}

private const val STALL_STRIPES = 5
private const val HALF_TURN = 180f
