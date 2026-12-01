package dev.kevin.kevboulon.domain.model

/** Sens de marche d'un minibus dans la cour (y vers le bas). */
enum class Dir(
    val dx: Int,
    val dy: Int,
) {
    N(0, -1),
    E(1, 0),
    S(0, 1),
    W(-1, 0),
    ;

    val horizontal: Boolean get() = dx != 0
}

/** Destinations : chacune a sa couleur ET son pictogramme (jamais la couleur seule). */
enum class Dest { PLAGE, MARCHE, MONTAGNE, VILLAGE, PORT, VILLE, STADE }

data class Cell(
    val x: Int,
    val y: Int,
)

/**
 * Un minibus garé dans la cour : il occupe [len] cases à partir de ([x], [y]) (coin haut-gauche),
 * et roule tout droit dans le sens [dir] jusqu'à sortir de la cour.
 */
data class Bus(
    val id: Int,
    val x: Int,
    val y: Int,
    val len: Int,
    val dir: Dir,
    val dest: Dest,
) {
    /** Deux places par case : 4 pour un minibus, 6 pour un car. */
    val seats: Int get() = len * SEATS_PER_CELL

    fun cells(): List<Cell> = List(len) { i -> if (dir.horizontal) Cell(x + i, y) else Cell(x, y + i) }

    /** Case de l'avant (côté du sens de marche). */
    fun front(): Cell =
        when (dir) {
            Dir.E -> Cell(x + len - 1, y)
            Dir.S -> Cell(x, y + len - 1)
            Dir.N, Dir.W -> Cell(x, y)
        }

    companion object {
        const val SEATS_PER_CELL = 2
    }
}

/**
 * Un niveau : la cour ([width] x [height]) et ses minibus, les étals qui gênent ([blocks]),
 * la file des voyageurs (dans l'ordre) et le nombre de places à quai ([slots]).
 * Si [mystery], seuls les premiers voyageurs de la file montrent leur destination.
 */
data class Level(
    val width: Int,
    val height: Int,
    val buses: List<Bus>,
    val queue: List<Dest>,
    val slots: Int,
    val blocks: Set<Cell> = emptySet(),
    val mystery: Boolean = false,
) {
    val dests: List<Dest> get() = buses.map { it.dest }.distinct().sortedBy { it.ordinal }

    companion object {
        /** Voyageurs dont la destination reste visible en tête d'une file « mystère ». */
        const val MYSTERY_VISIBLE = 4
    }
}
