package dev.kevin.kevboulon.scene

import dev.kevin.kevboulon.domain.model.Cell
import dev.kevin.kevboulon.domain.model.Level
import dev.kevin.kevboulon.domain.model.Plank
import dev.kevin.kevboulon.domain.model.Pose
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

data class Pt(
    val x: Float,
    val y: Float,
)

/**
 * Où dessiner une planche : le rang [anchor] est en ([x], [y]), la planche part dans la direction
 * [angle] (degrés, 0 vers la droite, 90 vers le bas), [cell] pixels par rang.
 */
data class PlankPlacement(
    val x: Float,
    val y: Float,
    val angle: Float,
    val anchor: Int,
    val cell: Float,
    val alpha: Float,
)

/** Où dessiner un boulon : centre, hauteur au-dessus du panneau (0..1) et rotation (degrés). */
data class BoltPlacement(
    val x: Float,
    val y: Float,
    val lift: Float,
    val turn: Float,
)

/**
 * Géométrie du plateau pour une surface de [width] x [height] pixels : le panneau perforé, centré,
 * avec une marge en bas pour les planches qui pendent. Une case par trou possible ; une cible tactile
 * par case, donc au moins 44 dp sur un téléphone dès que le panneau a 7 colonnes au plus.
 */
class BoardGeometry(
    val width: Float,
    val height: Float,
    private val level: Level,
) {
    private val margin = width * MARGIN

    val cell: Float =
        min(
            min((width - 2 * margin) / level.width, (height - 2 * margin) / (level.height + HANG_ROOM)),
            width * MAX_CELL,
        )
    val boardWidth: Float = cell * level.width
    val boardHeight: Float = cell * level.height
    val boardLeft: Float = (width - boardWidth) / 2
    val boardTop: Float = (height - cell * (level.height + HANG_ROOM)) / 2

    fun center(c: Cell): Pt = Pt(boardLeft + (c.x + HALF) * cell, boardTop + (c.y + HALF) * cell)

    fun hole(index: Int): Pt = center(level.holes[index])

    /** Trou sous le point ([x], [y]) : le plus proche, à moins d'une demi-case. */
    fun holeAt(
        x: Float,
        y: Float,
    ): Int? =
        level.holes.indices
            .filter { i ->
                val c = hole(i)
                abs(c.x - x) <= cell * HALF && abs(c.y - y) <= cell * HALF
            }.minByOrNull { i ->
                val c = hole(i)
                (c.x - x) * (c.x - x) + (c.y - y) * (c.y - y)
            }

    /** Planche immobile dans la pose [pose]. */
    fun still(pose: Pose): PlankPlacement {
        val a = center(pose.at(0))
        return PlankPlacement(a.x, a.y, angleOf(pose), 0, cell, 1f)
    }

    fun placement(
        plank: Plank,
        frame: PlankFrame,
    ): PlankPlacement? {
        val pose = frame.pose ?: return null
        return when (frame.phase) {
            PlankPhase.GONE -> null
            PlankPhase.STILL -> still(pose)
            PlankPhase.SWINGING -> swinging(plank, pose, frame)
            PlankPhase.FALLING -> {
                val t = frame.progress
                val base = still(pose)
                val spin = if (plank.id % 2 == 0) FALL_SPIN else -FALL_SPIN
                base.copy(
                    y = base.y + t * t * cell * FALL_DROP,
                    angle = base.angle + spin * t,
                    alpha = (1f - (t - FADE_FROM) / (1f - FADE_FROM)).coerceIn(0f, 1f),
                )
            }
        }
    }

    /** La planche tourne autour de son boulon, avec un léger rebond en arrivant. */
    private fun swinging(
        plank: Plank,
        pose: Pose,
        frame: PlankFrame,
    ): PlankPlacement {
        val target = frame.target ?: return still(pose)
        val pivot = frame.pivot ?: return still(target)
        val anchor = pose.rankOf(pivot, plank.length) ?: return still(target)
        val from = angleOf(pose)
        val delta = turn(from, angleOf(target))
        val p = center(pivot)
        return PlankPlacement(p.x, p.y, from + delta * easeOutBack(frame.progress), anchor, cell, 1f)
    }

    /** Boulon vissé au trou [hole], ou en vol ([flight]) ; [shake] (0..1) le fait trembler. */
    fun bolt(
        hole: Int,
        flight: BoltFlight?,
        shake: Float,
    ): BoltPlacement {
        val at = hole(hole)
        val dx = if (shake >= 0f) sin(shake * PI.toFloat() * SHAKES) * cell * SHAKE * (1f - shake) else 0f
        if (flight == null) return BoltPlacement(at.x + dx, at.y, 0f, 0f)
        val from = hole(flight.from)
        val p = flight.progress
        return when {
            p < LIFT_END -> BoltPlacement(from.x, from.y, p / LIFT_END, -FULL_TURN * p / LIFT_END)
            p < SINK_FROM -> {
                val t = easeInOut((p - LIFT_END) / (SINK_FROM - LIFT_END))
                val arc = sin(t * PI.toFloat()) * cell * ARC
                BoltPlacement(from.x + (at.x - from.x) * t, from.y + (at.y - from.y) * t - arc, 1f, 0f)
            }
            else -> {
                val t = (p - SINK_FROM) / (1f - SINK_FROM)
                BoltPlacement(at.x, at.y, 1f - t, FULL_TURN * t)
            }
        }
    }

    /** Extrémités ([rang 0], [rang final]) d'une planche placée, en pixels. */
    fun ends(
        plank: Plank,
        p: PlankPlacement,
    ): Pair<Pt, Pt> {
        val rad = p.angle * PI.toFloat() / HALF_TURN
        val ux = cos(rad) * p.cell
        val uy = sin(rad) * p.cell
        val start = Pt(p.x - p.anchor * ux, p.y - p.anchor * uy)
        return start to Pt(start.x + plank.length * ux, start.y + plank.length * uy)
    }

    companion object {
        private const val MARGIN = 0.035f
        private const val MAX_CELL = 0.24f
        private const val HANG_ROOM = 1.2f
        private const val HALF = 0.5f
        private const val HALF_TURN = 180f
        private const val FULL_TURN = 360f
        private const val FALL_DROP = 9f
        private const val FALL_SPIN = 28f
        private const val FADE_FROM = 0.6f
        private const val LIFT_END = 0.3f
        private const val SINK_FROM = 0.72f
        private const val ARC = 0.45f
        private const val SHAKE = 0.08f
        private const val SHAKES = 6f
        private const val BACK = 1.6f

        fun angleOf(pose: Pose): Float =
            when {
                pose.dx > 0 -> 0f
                pose.dy > 0 -> 90f
                pose.dx < 0 -> 180f
                else -> 270f
            }

        /** Rotation signée la plus courte de [from] vers [to] (un demi-tour se fait dans le sens horaire). */
        fun turn(
            from: Float,
            to: Float,
        ): Float {
            var d = (to - from) % FULL_TURN
            if (d > HALF_TURN) d -= FULL_TURN
            if (d <= -HALF_TURN) d += FULL_TURN
            return d
        }

        fun easeInOut(t: Float): Float = if (t < HALF) 2 * t * t else 1 - 2 * (1 - t) * (1 - t)

        /** Arrive un peu trop loin puis revient : le balancement d'une planche lourde. */
        fun easeOutBack(t: Float): Float {
            val u = t - 1f
            return 1f + (BACK + 1f) * u * u * u + BACK * u * u
        }
    }
}
