package dev.kevin.kevboulon.ui.game

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import dev.kevin.kevboulon.domain.model.Cell
import dev.kevin.kevboulon.domain.model.Level
import dev.kevin.kevboulon.domain.model.Pattern
import dev.kevin.kevboulon.domain.model.Plank
import dev.kevin.kevboulon.scene.BoardGeometry
import dev.kevin.kevboulon.scene.BoltPlacement
import dev.kevin.kevboulon.scene.PlankPlacement
import dev.kevin.kevboulon.ui.theme.AtelierColors
import dev.kevin.kevboulon.ui.theme.colors
import dev.kevin.kevboulon.ui.theme.ink
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Le décor fixe : le panneau perforé de contreplaqué, ses petits trous d'établi et les trous filetés du niveau. */
fun DrawScope.drawPanel(
    g: BoardGeometry,
    level: Level,
) {
    val c = g.cell
    val pad = c * 0.14f
    val outer = Size(g.boardWidth + 2 * pad, g.boardHeight + 2 * pad)
    val corner = CornerRadius(c * 0.3f)
    drawRoundRect(AtelierColors.Shadow, Offset(g.boardLeft - pad, g.boardTop - pad + c * 0.1f), outer, corner)
    drawRoundRect(AtelierColors.PanelEdge, Offset(g.boardLeft - pad, g.boardTop - pad), outer, corner)
    drawRoundRect(
        AtelierColors.Panel,
        Offset(g.boardLeft - pad * 0.55f, g.boardTop - pad * 0.55f),
        Size(g.boardWidth + 1.1f * pad, g.boardHeight + 1.1f * pad),
        CornerRadius(c * 0.24f),
    )
    // Veinage du bois, très discret.
    for (i in 1 until level.height * 2) {
        val y = g.boardTop + i * c / 2 + sin(i * 1.7f) * c * 0.06f
        drawLine(AtelierColors.PanelDot.copy(alpha = 0.35f), Offset(g.boardLeft, y), Offset(g.boardLeft + g.boardWidth, y), c * 0.02f)
    }
    // Petits trous de l'établi là où l'on ne peut pas visser.
    for (x in 0 until level.width) {
        for (y in 0 until level.height) {
            val cell = Cell(x, y)
            if (level.holeAt(cell) == null) drawCircle(AtelierColors.PanelDot, c * 0.06f, g.center(cell).let { Offset(it.x, it.y) })
        }
    }
    level.holes.indices.forEach { drawHole(g.hole(it).let { p -> Offset(p.x, p.y) }, c) }
}

/** Un trou fileté du panneau, cerclé de laiton. */
private fun DrawScope.drawHole(
    center: Offset,
    c: Float,
) {
    drawCircle(AtelierColors.Brass, c * 0.21f, center)
    drawCircle(AtelierColors.Hole, c * 0.15f, center)
}

/**
 * Les trous libres (vides et à nu) : un anneau en pointillé. Quand il n'en reste qu'un, il devient rouge
 * et plus épais : la jauge du danger.
 */
fun DrawScope.drawFreeHoles(
    g: BoardGeometry,
    free: List<Int>,
) {
    val last = free.size <= 1
    val color = if (last) AtelierColors.Danger else AtelierColors.InkSoft
    val dash = PathEffect.dashPathEffect(floatArrayOf(g.cell * 0.09f, g.cell * 0.07f))
    free.forEach { hole ->
        val p = g.hole(hole)
        drawCircle(
            color,
            g.cell * 0.3f,
            Offset(p.x, p.y),
            style = Stroke(g.cell * if (last) 0.06f else 0.035f, pathEffect = dash),
        )
    }
}

/** Anneau de mise en valeur autour d'un trou (cible possible, indice, tutoriel). */
fun DrawScope.drawRing(
    center: Offset,
    c: Float,
    color: Color,
    strength: Float,
    grow: Float = 0f,
) {
    drawCircle(color.copy(alpha = 0.25f * strength), c * (0.42f + grow), center)
    drawCircle(color.copy(alpha = strength), c * (0.36f + grow), center, style = Stroke(c * 0.07f))
}

/**
 * Une planche peinte posée selon [p] : chant sombre, couleur, motif, et ses trous. [glow] (0..1) l'entoure
 * d'un halo doré (indice), [flash] (0..1) d'un halo rouge (elle gêne), [ghost] la dessine en aperçu.
 */
fun DrawScope.drawPlank(
    plank: Plank,
    p: PlankPlacement,
    glow: Float = 0f,
    flash: Float = 0f,
    ghost: Boolean = false,
) {
    if (p.alpha <= 0f) return
    val c = p.cell
    val w = c * PLANK_WIDTH
    val left = -p.anchor * c - c * PLANK_OVERHANG
    val len = plank.length * c + 2 * c * PLANK_OVERHANG
    val topLeft = Offset(left, -w / 2)
    val colors = plank.pattern.colors
    val a = if (ghost) GHOST_ALPHA else p.alpha
    translate(p.x, p.y) {
        rotate(p.angle, Offset.Zero) {
            if (glow > 0f) halo(topLeft, len, w, AtelierColors.Sun, glow)
            if (flash > 0f) halo(topLeft, len, w, AtelierColors.Danger, flash)
            if (ghost) {
                drawRoundRect(
                    AtelierColors.Ink,
                    topLeft,
                    Size(len, w),
                    CornerRadius(w / 2),
                    style = Stroke(c * 0.05f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(c * 0.16f, c * 0.1f))),
                )
            } else {
                drawRoundRect(
                    AtelierColors.Shadow.copy(alpha = AtelierColors.Shadow.alpha * a),
                    topLeft + Offset(0f, c * 0.07f),
                    Size(len, w),
                    CornerRadius(w / 2),
                )
            }
            drawRoundRect(colors.dark.copy(alpha = a), topLeft, Size(len, w), CornerRadius(w / 2))
            val rim = c * 0.05f
            val inner = RoundRect(left + rim, -w / 2 + rim, left + len - rim, w / 2 - rim, CornerRadius(w / 2 - rim))
            drawRoundRect(
                colors.main.copy(alpha = a),
                Offset(inner.left, inner.top),
                Size(inner.width, inner.height),
                CornerRadius(w / 2 - rim),
            )
            clipPath(Path().apply { addRoundRect(inner) }) {
                drawPattern(plank.pattern, inner.left, inner.right, inner.height / 2, c, plank.pattern.ink.copy(alpha = PATTERN_ALPHA * a))
            }
            // Reflet le long du chant : donne l'épaisseur de la planche.
            drawLine(
                AtelierColors.White.copy(alpha = 0.25f * a),
                Offset(left + w / 2, -w / 2 + rim * 1.8f),
                Offset(left + len - w / 2, -w / 2 + rim * 1.8f),
                c * 0.035f,
                StrokeCap.Round,
            )
            plank.holes.forEach { rank ->
                val at = Offset((rank - p.anchor) * c, 0f)
                drawCircle(colors.dark.copy(alpha = a), c * 0.19f, at)
                drawCircle(AtelierColors.Hole.copy(alpha = a), c * 0.14f, at)
            }
        }
    }
}

/** Le motif peint de chaque planche, le long de la planche (repère local : x de [from] à [to], y de -[half] à [half]). */
@Suppress("LongParameterList", "CyclomaticComplexMethod", "LongMethod")
private fun DrawScope.drawPattern(
    pattern: Pattern,
    from: Float,
    to: Float,
    half: Float,
    c: Float,
    color: Color,
) {
    val line = Stroke(c * 0.055f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (pattern) {
        Pattern.STRIPES -> {
            var x = from
            while (x < to + half * 2) {
                drawLine(color, Offset(x, half), Offset(x + half * 1.4f, -half), c * 0.07f)
                x += c * 0.3f
            }
        }
        Pattern.DOTS -> {
            var x = from + c * 0.14f
            var row = 0
            while (x < to) {
                drawCircle(color, c * 0.055f, Offset(x, if (row % 2 == 0) -half * 0.45f else half * 0.45f))
                x += c * 0.16f
                row++
            }
        }
        Pattern.CHEVRONS -> {
            val path = Path()
            var x = from
            var up = true
            path.moveTo(x, half * 0.45f)
            while (x < to) {
                x += c * 0.18f
                path.lineTo(x, if (up) -half * 0.45f else half * 0.45f)
                up = !up
            }
            drawPath(path, color, style = line)
        }
        Pattern.CHECKS -> {
            val s = half * 0.9f
            var x = from
            var k = 0
            while (x < to) {
                drawRect(color, Offset(x, if (k % 2 == 0) -s else 0f), Size(s, s))
                x += s
                k++
            }
        }
        Pattern.WAVES -> {
            val path = Path()
            var x = from
            path.moveTo(x, 0f)
            while (x < to) {
                path.quadraticTo(x + c * 0.12f, -half * 0.9f, x + c * 0.24f, 0f)
                path.quadraticTo(x + c * 0.36f, half * 0.9f, x + c * 0.48f, 0f)
                x += c * 0.48f
            }
            drawPath(path, color, style = line)
        }
        Pattern.DIAMONDS -> {
            var x = from + c * 0.2f
            while (x < to) {
                val d =
                    Path().apply {
                        moveTo(x, -half * 0.6f)
                        lineTo(x + half * 0.5f, 0f)
                        lineTo(x, half * 0.6f)
                        lineTo(x - half * 0.5f, 0f)
                        close()
                    }
                drawPath(d, color)
                x += c * 0.34f
            }
        }
        Pattern.RINGS -> {
            var x = from + c * 0.2f
            while (x < to) {
                drawCircle(color, half * 0.48f, Offset(x, 0f), style = Stroke(c * 0.04f))
                x += c * 0.34f
            }
        }
        Pattern.CROSSES -> {
            var x = from + c * 0.18f
            val s = half * 0.42f
            while (x < to) {
                drawLine(color, Offset(x - s, -s), Offset(x + s, s), c * 0.045f, StrokeCap.Round)
                drawLine(color, Offset(x - s, s), Offset(x + s, -s), c * 0.045f, StrokeCap.Round)
                x += c * 0.3f
            }
        }
    }
}

private fun DrawScope.halo(
    topLeft: Offset,
    len: Float,
    w: Float,
    color: Color,
    strength: Float,
) {
    val grow = w * 0.22f
    drawRoundRect(
        color.copy(alpha = 0.85f * strength),
        topLeft - Offset(grow, grow),
        Size(len + 2 * grow, w + 2 * grow),
        CornerRadius(w / 2 + grow),
    )
}

/** Comment un boulon se présente : il tient des planches, il est rangé (ne tient rien), ou il est en main. */
enum class BoltLook { HOLDING, PARKED, HELD }

/**
 * Un boulon vu de dessus : tête hexagonale d'acier et sa fente en croix. Rangé, il est plus petit, plat
 * et ne porte qu'une fente droite : sa forme le dit, pas seulement sa teinte.
 */
fun DrawScope.drawBolt(
    b: BoltPlacement,
    c: Float,
    look: BoltLook,
) {
    val parked = look == BoltLook.PARKED
    val lift = if (look == BoltLook.HELD) maxOf(b.lift, HELD_LIFT) else b.lift
    val r = c * (if (parked) 0.17f else 0.24f) * (1f + lift * 0.28f)
    val center = Offset(b.x, b.y - lift * c * 0.12f)
    if (!parked) drawCircle(AtelierColors.Shadow, r * 1.02f, Offset(b.x + c * 0.03f, b.y + c * (0.05f + lift * 0.14f)))
    val hex = hexagon(center, r, b.turn)
    drawPath(hex, if (parked) AtelierColors.SteelDark else AtelierColors.Steel)
    drawPath(hexagon(center, r * 0.78f, b.turn), if (parked) AtelierColors.Steel else AtelierColors.SteelLight)
    drawPath(hex, AtelierColors.SteelDark, style = Stroke(c * 0.03f, join = StrokeJoin.Round))
    val rad = (b.turn + 45f) * PI.toFloat() / 180f
    val dx = cos(rad) * r * 0.5f
    val dy = sin(rad) * r * 0.5f
    drawLine(
        AtelierColors.SteelDark,
        Offset(center.x - dx, center.y - dy),
        Offset(center.x + dx, center.y + dy),
        c * 0.045f,
        StrokeCap.Round,
    )
    if (!parked) {
        drawLine(
            AtelierColors.SteelDark,
            Offset(center.x + dy, center.y - dx),
            Offset(center.x - dy, center.y + dx),
            c * 0.045f,
            StrokeCap.Round,
        )
    }
}

private fun hexagon(
    center: Offset,
    r: Float,
    turn: Float,
): Path =
    Path().apply {
        for (k in 0 until 6) {
            val a = (turn + k * 60f + 30f) * PI.toFloat() / 180f
            val x = center.x + cos(a) * r
            val y = center.y + sin(a) * r
            if (k == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

/** Petite flèche vers le bas, au centre d'une planche qui tomberait (aperçu). */
fun DrawScope.drawFallMark(
    center: Offset,
    c: Float,
) {
    drawCircle(AtelierColors.Paper, c * 0.24f, center)
    drawCircle(AtelierColors.Danger, c * 0.24f, center, style = Stroke(c * 0.04f))
    val arrow =
        Path().apply {
            moveTo(center.x, center.y - c * 0.13f)
            lineTo(center.x, center.y + c * 0.12f)
            moveTo(center.x - c * 0.1f, center.y + c * 0.03f)
            lineTo(center.x, center.y + c * 0.13f)
            lineTo(center.x + c * 0.1f, center.y + c * 0.03f)
        }
    drawPath(arrow, AtelierColors.Danger, style = Stroke(c * 0.05f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private const val PLANK_WIDTH = 0.6f
private const val PLANK_OVERHANG = 0.36f
private const val GHOST_ALPHA = 0.38f
private const val PATTERN_ALPHA = 0.8f
private const val HELD_LIFT = 0.6f
