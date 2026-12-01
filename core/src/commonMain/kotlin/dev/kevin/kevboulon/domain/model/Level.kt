package dev.kevin.kevboulon.domain.model

import kotlin.math.abs
import kotlin.math.sign

/** Une case du panneau (x vers la droite, y vers le bas). */
data class Cell(
    val x: Int,
    val y: Int,
)

/**
 * Motif peint sur une planche. Chaque planche a sa couleur ET son motif : on les distingue
 * sans compter sur la couleur seule.
 */
enum class Pattern { STRIPES, DOTS, CHEVRONS, CHECKS, WAVES, DIAMONDS, RINGS, CROSSES }

/**
 * Position d'une planche : son rang 0 est en [origin], puis chaque rang avance d'un pas ([dx], [dy]).
 * Une planche est toujours horizontale ou verticale.
 */
data class Pose(
    val origin: Cell,
    val dx: Int,
    val dy: Int,
) {
    fun at(rank: Int): Cell = Cell(origin.x + rank * dx, origin.y + rank * dy)

    /** Rang de la case [cell] sur une planche de [length] pas, ou `null` si elle n'est pas dessous. */
    fun rankOf(
        cell: Cell,
        length: Int,
    ): Int? {
        val ox = cell.x - origin.x
        val oy = cell.y - origin.y
        val rank =
            when {
                dx != 0 && oy == 0 && ox % dx == 0 -> ox / dx
                dy != 0 && ox == 0 && oy % dy == 0 -> oy / dy
                else -> return null
            }
        return rank.takeIf { it in 0..length }
    }

    /** Pose verticale, rang 0 en haut. */
    val hanging: Boolean get() = dx == 0
}

/**
 * Une planche : elle va de [from] à [to] (droite, horizontale ou verticale) et porte des trous aux
 * rangs [holes] (0 = [from], [length] = [to]). [pattern] la distingue des autres.
 */
data class Plank(
    val id: Int,
    val from: Cell,
    val to: Cell,
    val holes: List<Int>,
    val pattern: Pattern,
) {
    val length: Int get() = abs(to.x - from.x) + abs(to.y - from.y)

    /** Position au départ du niveau. */
    val start: Pose get() = Pose(from, (to.x - from.x).sign, (to.y - from.y).sign)
}

/**
 * Un niveau : le panneau ([width] x [height] cases), ses trous ([holes], dans un ordre fixe : un boulon
 * est repéré par le trou où il est vissé), les planches dans l'ordre d'empilement (la dernière est
 * au-dessus) et les trous qui portent un boulon au départ ([bolts]).
 */
data class Level(
    val width: Int,
    val height: Int,
    val holes: List<Cell>,
    val planks: List<Plank>,
    val bolts: Set<Int>,
) {
    private val byCell: Map<Cell, Int> = holes.withIndex().associate { (i, c) -> c to i }

    /** Trou du panneau en [cell], ou `null`. */
    fun holeAt(cell: Cell): Int? = byCell[cell]

    /** Masques précalculés des poses des planches (calculés au premier usage). */
    val index: LevelIndex by lazy { LevelIndex(this) }
}

/** Un coup : dévisser le boulon du trou [from] et le revisser dans le trou [to]. */
data class Move(
    val from: Int,
    val to: Int,
) {
    /** Forme compacte pour la sauvegarde. */
    val code: Int get() = from * CODE_BASE + to

    companion object {
        const val CODE_BASE = 64

        fun ofCode(code: Int): Move = Move(code / CODE_BASE, code % CODE_BASE)
    }
}
