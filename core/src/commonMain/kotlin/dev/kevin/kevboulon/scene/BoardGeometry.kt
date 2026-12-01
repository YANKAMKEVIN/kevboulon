package dev.kevin.kevboulon.scene

import dev.kevin.kevboulon.domain.model.Bus
import dev.kevin.kevboulon.domain.model.Dir
import dev.kevin.kevboulon.domain.model.Level
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin

data class Pt(
    val x: Float,
    val y: Float,
)

/** Où et comment dessiner un minibus : centre, cap (degrés, 0 = nez en haut), taille d'une case, opacité. */
data class Placement(
    val x: Float,
    val y: Float,
    val angle: Float,
    val cell: Float,
    val alpha: Float,
)

/**
 * Géométrie du plateau pour une surface de [width] x [height] pixels. De haut en bas, toujours au même
 * endroit : le quai (les minibus y entrent par le haut, nez vers la file), la file des voyageurs en
 * serpentin sur deux rangs, puis la cour.
 */
class BoardGeometry(
    val width: Float,
    val height: Float,
    private val level: Level,
) {
    private val margin = width * MARGIN
    val quayHeight: Float = height * QUAY_SHARE
    val queueHeight: Float = height * QUEUE_SHARE

    /** Taille d'une case de minibus à quai. */
    val quayCell: Float = min(width / (level.slots * BAY_PITCH + 0.5f), quayHeight / (MAX_LEN + 0.15f))

    /** Diamètre d'un voyageur. */
    val token: Float = min(width / TOKENS_ACROSS, queueHeight / (QUEUE_ROWS + 0.3f))
    private val tokenPitch = token * TOKEN_PITCH
    val perRow: Int = floor((width - 2 * margin) / tokenPitch).toInt().coerceAtLeast(1)

    /** Voyageurs de la file dessinés (les suivants sont comptés). */
    val visible: Int = perRow * QUEUE_ROWS

    val yardTopLimit: Float = quayHeight + queueHeight

    /** Taille d'une case de la cour. */
    val cell: Float =
        min(
            min((width - 2 * margin) / level.width, (height - yardTopLimit - margin) / level.height),
            width * MAX_CELL,
        )
    val yardWidth: Float = cell * level.width
    val yardHeight: Float = cell * level.height
    val yardLeft: Float = (width - yardWidth) / 2
    val yardTop: Float = yardTopLimit + (height - yardTopLimit - margin - yardHeight) / 2

    fun slotX(slot: Int): Float {
        val pitch = quayCell * BAY_PITCH
        return width / 2 + (slot - (level.slots - 1) / 2f) * pitch
    }

    /** Centre du minibus [bus] garé dans la cour. */
    fun yardCenter(bus: Bus): Pt {
        val w = if (bus.dir.horizontal) bus.len else 1
        val h = if (bus.dir.horizontal) 1 else bus.len
        return Pt(yardLeft + (bus.x + w / 2f) * cell, yardTop + (bus.y + h / 2f) * cell)
    }

    private fun dockedY(bus: Bus): Float = quayCell * QUAY_PAD + bus.len * quayCell / 2

    fun placement(
        bus: Bus,
        pose: BusPose,
    ): Placement =
        when (pose.phase) {
            BusPhase.YARD -> parked(bus, if (pose.bump < 0) 0f else sin(pose.bump * PI.toFloat()) * BUMP * cell)
            BusPhase.EXITING ->
                if (pose.progress < EXIT_SPLIT) {
                    val t = easeIn(pose.progress / EXIT_SPLIT)
                    parked(bus, t * exitDistance(bus)).copy(alpha = (1f - (t - FADE_FROM) / (1f - FADE_FROM)).coerceIn(0f, 1f))
                } else {
                    val t = easeOut((pose.progress - EXIT_SPLIT) / (1f - EXIT_SPLIT))
                    val from = -bus.len * quayCell
                    Placement(slotX(pose.slot), from + (dockedY(bus) - from) * t, NOSE_DOWN, quayCell, (t * 3).coerceAtMost(1f))
                }
            BusPhase.DOCKED -> Placement(slotX(pose.slot), dockedY(bus), NOSE_DOWN, quayCell, 1f)
            BusPhase.LEAVING -> {
                val t = easeIn(pose.progress)
                val to = -bus.len * quayCell
                Placement(slotX(pose.slot), dockedY(bus) + (to - dockedY(bus)) * t, NOSE_DOWN, quayCell, 1f)
            }
            BusPhase.GONE -> Placement(slotX(pose.slot), -bus.len * quayCell, NOSE_DOWN, quayCell, 0f)
        }

    private fun parked(
        bus: Bus,
        forward: Float,
    ): Placement {
        val c = yardCenter(bus)
        return Placement(c.x + bus.dir.dx * forward, c.y + bus.dir.dy * forward, angleOf(bus.dir), cell, 1f)
    }

    /** Distance pour sortir entièrement de la cour. */
    private fun exitDistance(bus: Bus): Float {
        val front = bus.front()
        val cells =
            when (bus.dir) {
                Dir.N -> front.y
                Dir.S -> level.height - 1 - front.y
                Dir.W -> front.x
                Dir.E -> level.width - 1 - front.x
            }
        return (cells + bus.len) * cell
    }

    /** Position du voyageur de rang [k] dans la file (0 = tête), fractionnaire pendant que la file avance. */
    fun queuePoint(k: Float): Pt {
        val clamped = k.coerceAtLeast(0f)
        val i = floor(clamped).toInt()
        val a = queueSlot(i)
        val b = queueSlot(i + 1)
        val t = clamped - i
        return Pt(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
    }

    private fun queueSlot(i: Int): Pt {
        val row = i / perRow
        val col = i % perRow
        val span = (perRow - 1) * tokenPitch
        val left = (width - span) / 2
        val x = if (row % 2 == 0) left + col * tokenPitch else left + span - col * tokenPitch
        return Pt(x, quayHeight + token * QUEUE_PAD + row * token * ROW_PITCH)
    }

    /** Position à l'écran du siège [seat] d'un minibus à quai (il y est garé nez en bas : l'arrière est en haut). */
    fun seat(
        bus: Bus,
        slot: Int,
        seat: Int,
    ): Pt {
        val local = seatLocal(bus.len, seat, quayCell)
        return Pt(slotX(slot) - local.x, dockedY(bus) - local.y)
    }

    companion object {
        const val NOSE_DOWN = 180f
        const val QUEUE_ROWS = 2
        private const val MARGIN = 0.035f
        private const val QUAY_SHARE = 0.2f
        private const val QUEUE_SHARE = 0.165f
        private const val BAY_PITCH = 1.3f
        private const val MAX_LEN = 3
        private const val TOKENS_ACROSS = 9.6f
        private const val TOKEN_PITCH = 1.06f
        private const val ROW_PITCH = 1.04f
        private const val QUEUE_PAD = 0.68f
        private const val QUAY_PAD = 0.08f
        private const val MAX_CELL = 0.19f
        private const val BUMP = 0.16f
        private const val EXIT_SPLIT = 0.5f
        private const val FADE_FROM = 0.55f
        private const val SEAT_SPREAD = 0.42f
        private const val SEAT_FIRST = 0.36f
        private const val SEAT_PITCH = 0.5f

        /**
         * Siège [seat] dans le repère du minibus (centre à l'origine, nez vers le haut, [cell] par case) :
         * deux sièges par rang, en partant de l'arrière.
         */
        fun seatLocal(
            len: Int,
            seat: Int,
            cell: Float,
        ): Pt = Pt((0.5f - seat % 2) * SEAT_SPREAD * cell, len * cell / 2 - (SEAT_FIRST + (seat / 2) * SEAT_PITCH) * cell)

        fun angleOf(dir: Dir): Float =
            when (dir) {
                Dir.N -> 0f
                Dir.E -> 90f
                Dir.S -> 180f
                Dir.W -> 270f
            }

        fun easeIn(t: Float): Float = t * t

        fun easeOut(t: Float): Float = 1f - (1f - t) * (1f - t)
    }
}
