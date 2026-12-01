package dev.kevin.kevboulon.domain.model

enum class Status { PLAYING, WON, LOST }

/**
 * État d'une partie : les trous qui portent un boulon ([bolts], un bit par trou du niveau) et la
 * position de chaque planche ([poses], `null` quand elle est tombée).
 */
data class GameState(
    val level: Level,
    val bolts: Long,
    val poses: List<Pose?>,
    val status: Status,
) {
    /** Masques des planches dans leur pose actuelle (`null` si tombée), calculés une fois. */
    val infos: List<PoseInfo?> = poses.mapIndexed { i, pose -> pose?.let { level.index.info(level.planks[i], it) } }

    fun hasBolt(hole: Int): Boolean = hole in level.holes.indices && bolts and (1L shl hole) != 0L

    /** Planches encore accrochées. */
    val remaining: Int get() = poses.count { it != null }
}

/** Pourquoi un toucher est refusé. */
enum class Refusal {
    /** Le boulon est caché sous une planche posée par-dessus. */
    HIDDEN,

    /** Le trou est couvert par une planche qui n'a pas de trou à cet endroit. */
    COVERED,

    /** Le boulon ne tient plus aucune planche : il est rangé et ne bouge plus. */
    PARKED,

    /** Trou vide touché sans boulon en main. */
    EMPTY,
}

/** Ce qui s'est passé pendant un coup, dans l'ordre (l'écran l'anime tel quel). */
sealed interface MoveEvent {
    data class BoltMoved(
        val from: Int,
        val to: Int,
    ) : MoveEvent

    /** La planche, tenue par un seul boulon, pivote autour de [pivot] jusqu'à pendre. */
    data class Swung(
        val plank: Int,
        val from: Pose,
        val to: Pose,
        val pivot: Cell,
    ) : MoveEvent

    /** Plus aucun boulon ne tient la planche : elle tombe. */
    data class Fell(
        val plank: Int,
        val pose: Pose,
    ) : MoveEvent
}

/** Résultat d'un coup demandé. */
sealed interface MoveResult {
    data class Moved(
        val state: GameState,
        val events: List<MoveEvent>,
    ) : MoveResult

    /** Coup impossible : on dit pourquoi, et quelle planche gêne. */
    data class Refused(
        val hole: Int,
        val reason: Refusal,
        val plank: Int?,
    ) : MoveResult

    /** Coup sans objet (partie finie, trou inconnu, même trou). */
    data object Ignored : MoveResult
}

/** Ce que ferait le retrait d'un boulon : les planches qui tomberaient et celles qui pivoteraient. */
data class Preview(
    val falls: List<Int>,
    val swings: Map<Int, Pose>,
)
