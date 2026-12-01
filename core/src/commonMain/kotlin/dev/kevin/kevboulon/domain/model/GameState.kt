package dev.kevin.kevboulon.domain.model

/** Un minibus à quai et le nombre de voyageurs déjà montés. */
data class Docked(
    val busId: Int,
    val boarded: Int,
)

enum class Status { PLAYING, WON, LOST }

/** Pourquoi la partie est perdue. */
enum class LossReason { QUAY_FULL, STUCK }

/**
 * État d'une partie : les minibus encore dans la cour ([yard], un bit par minibus), le quai
 * (une entrée par place, `null` si libre) et le nombre de voyageurs déjà partis ([served]).
 */
data class GameState(
    val level: Level,
    val yard: Long,
    val quay: List<Docked?>,
    val served: Int,
    val status: Status,
    val loss: LossReason? = null,
) {
    fun inYard(busId: Int): Boolean = yard and (1L shl busId) != 0L

    val remaining: Int get() = level.queue.size - served

    val freeSlots: Int get() = quay.count { it == null }
}

/** Ce qui bloque un minibus. */
sealed interface Blocker {
    data class ByBus(
        val busId: Int,
    ) : Blocker

    data class ByStall(
        val cell: Cell,
    ) : Blocker
}

/** Ce qui s'est passé pendant un coup, dans l'ordre (l'écran l'anime tel quel). */
sealed interface MoveEvent {
    data class Exited(
        val busId: Int,
        val slot: Int,
    ) : MoveEvent

    data class Boarded(
        val traveler: Int,
        val busId: Int,
        val seat: Int,
    ) : MoveEvent

    data class Departed(
        val busId: Int,
        val slot: Int,
    ) : MoveEvent
}

/** Résultat d'un toucher sur un minibus. */
sealed interface MoveResult {
    /** Le minibus est sorti : nouvel état et événements. */
    data class Moved(
        val state: GameState,
        val events: List<MoveEvent>,
    ) : MoveResult

    /** Le minibus ne peut pas sortir : on dit pourquoi. */
    data class Blocked(
        val busId: Int,
        val by: Blocker,
    ) : MoveResult

    /** Toucher sans objet (partie finie, minibus déjà sorti). */
    data object Ignored : MoveResult
}
