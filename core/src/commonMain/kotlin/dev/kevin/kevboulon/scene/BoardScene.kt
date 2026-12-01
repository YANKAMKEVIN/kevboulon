package dev.kevin.kevboulon.scene

import dev.kevin.kevboulon.domain.model.GameState
import dev.kevin.kevboulon.domain.model.Level
import dev.kevin.kevboulon.domain.model.MoveEvent

/** Durées des animations, en millisecondes. Tout à zéro en mode rapide (parcours automatisés). */
data class Timing(
    val exitMs: Long = 420,
    val hopMs: Long = 230,
    val hopGapMs: Long = 75,
    val leavePauseMs: Long = 110,
    val leaveMs: Long = 380,
    val bumpMs: Long = 320,
) {
    companion object {
        val INSTANT = Timing(0, 0, 0, 0, 0, 0)
    }
}

enum class BusPhase { YARD, EXITING, DOCKED, LEAVING, GONE }

/** Où en est un minibus à un instant donné. */
data class BusPose(
    val phase: BusPhase,
    /** Avancement de la phase (0..1) pour EXITING et LEAVING. */
    val progress: Float,
    val slot: Int,
    /** Avancement du sursaut « bloqué » (0..1), ou -1. */
    val bump: Float,
    val boarded: Int,
)

enum class CueKind { EXIT, HOP, DEPART }

/** Un son à jouer à l'instant [at] ; [step] monte d'un cran à chaque voyageur du même minibus. */
data class Cue(
    val at: Long,
    val kind: CueKind,
    val step: Int = 0,
)

/** Un voyageur en train de sauter de la file vers son minibus. */
data class Hop(
    val traveler: Int,
    val busId: Int,
    val seat: Int,
    val progress: Float,
)

/**
 * La scène animée du plateau, en Kotlin pur : elle transforme les événements des règles en une
 * chronologie (sortie du minibus, montée des voyageurs un par un, départ) que l'écran lit à chaque image.
 * Le joueur peut rejouer pendant une animation : les chronologies se chevauchent sans se gêner.
 */
class BoardScene(
    private val level: Level,
    private val timing: Timing = Timing(),
) {
    private val exitAt = LongArray(level.buses.size) { NEVER }
    private val leaveAt = LongArray(level.buses.size) { NEVER }
    private val bumpAt = LongArray(level.buses.size) { NEVER }
    private val slotOf = IntArray(level.buses.size) { -1 }
    private val hopAt = LongArray(level.queue.size) { NEVER }
    private val hopBus = IntArray(level.queue.size) { -1 }
    private val hopSeat = IntArray(level.queue.size) { -1 }
    private var lastHopAt = PAST

    /** Instant où toutes les animations lancées seront finies. */
    var settleAt: Long = PAST
        private set

    /** Remet la scène dans l'état [state], sans animation (reprise, annulation, nouveau niveau). */
    fun reset(state: GameState) {
        exitAt.fill(NEVER)
        leaveAt.fill(NEVER)
        bumpAt.fill(NEVER)
        slotOf.fill(-1)
        hopAt.fill(NEVER)
        hopBus.fill(-1)
        lastHopAt = PAST
        settleAt = PAST
        val boarded = IntArray(level.buses.size)
        state.quay.forEachIndexed { slot, docked ->
            if (docked != null) {
                exitAt[docked.busId] = PAST
                slotOf[docked.busId] = slot
                boarded[docked.busId] = docked.boarded
            }
        }
        level.buses.forEach { bus ->
            if (!state.inYard(bus.id) && exitAt[bus.id] == NEVER) {
                exitAt[bus.id] = PAST
                leaveAt[bus.id] = PAST
            }
        }
        // Les voyageurs déjà partis : on ne retient que ceux assis dans un minibus encore à quai.
        var next = 0
        state.quay.filterNotNull().forEach { docked ->
            repeat(docked.boarded) { seat ->
                if (next < state.served) {
                    hopAt[next] = PAST
                    hopBus[next] = docked.busId
                    hopSeat[next] = seat
                    next++
                }
            }
        }
        for (i in next until state.served) hopAt[i] = PAST
    }

    /** Programme les animations d'un coup joué à l'instant [now] ; renvoie les sons à jouer, dans l'ordre. */
    fun apply(
        events: List<MoveEvent>,
        now: Long,
    ): List<Cue> {
        val cues = ArrayList<Cue>()
        for (event in events) {
            when (event) {
                is MoveEvent.Exited -> {
                    exitAt[event.busId] = now
                    slotOf[event.busId] = event.slot
                    settle(now + timing.exitMs)
                    cues += Cue(now, CueKind.EXIT)
                }
                is MoveEvent.Boarded -> {
                    val arrival = exitAt[event.busId] + timing.exitMs
                    val start = maxOf(now, arrival, if (lastHopAt == PAST) now else lastHopAt + timing.hopGapMs)
                    hopAt[event.traveler] = start
                    hopBus[event.traveler] = event.busId
                    hopSeat[event.traveler] = event.seat
                    lastHopAt = start
                    settle(start + timing.hopMs)
                    cues += Cue(start + timing.hopMs, CueKind.HOP, event.seat)
                }
                is MoveEvent.Departed -> {
                    val start = maxOf(now, lastHopAt + timing.hopMs + timing.leavePauseMs)
                    leaveAt[event.busId] = start
                    settle(start + timing.leaveMs)
                    cues += Cue(start, CueKind.DEPART)
                }
            }
        }
        return cues
    }

    /** Le minibus [busId], bloqué, sursaute à l'instant [now]. */
    fun bump(
        busId: Int,
        now: Long,
    ) {
        bumpAt[busId] = now
        settle(now + timing.bumpMs)
    }

    private fun settle(at: Long) {
        if (at > settleAt) settleAt = at
    }

    fun animating(now: Long): Boolean = now < settleAt

    fun busPose(
        busId: Int,
        now: Long,
    ): BusPose {
        val bump = if (bumpAt[busId] != NEVER && now < bumpAt[busId] + timing.bumpMs) ratio(now, bumpAt[busId], timing.bumpMs) else -1f
        val slot = slotOf[busId]
        val boarded = boarded(busId, now)
        return when {
            exitAt[busId] == NEVER || now < exitAt[busId] -> BusPose(BusPhase.YARD, 0f, -1, bump, 0)
            leaveAt[busId] != NEVER && now >= leaveAt[busId] + timing.leaveMs -> BusPose(BusPhase.GONE, 1f, slot, -1f, boarded)
            leaveAt[busId] != NEVER && now >= leaveAt[busId] ->
                BusPose(BusPhase.LEAVING, ratio(now, leaveAt[busId], timing.leaveMs), slot, -1f, boarded)
            now < exitAt[busId] + timing.exitMs -> BusPose(BusPhase.EXITING, ratio(now, exitAt[busId], timing.exitMs), slot, -1f, boarded)
            else -> BusPose(BusPhase.DOCKED, 1f, slot, -1f, boarded)
        }
    }

    /** Voyageurs assis dans le minibus [busId] à l'instant [now]. */
    fun boarded(
        busId: Int,
        now: Long,
    ): Int {
        var count = 0
        for (i in hopAt.indices) {
            if (hopBus[i] == busId && hopAt[i] != NEVER && now >= hopAt[i] + timing.hopMs) count++
        }
        return count
    }

    /** Nombre de voyageurs partis de la file à l'instant [now], fractionnaire pendant un saut : la file avance en douceur. */
    fun queueOffset(now: Long): Float {
        var offset = 0f
        for (i in hopAt.indices) {
            val at = hopAt[i]
            if (at == NEVER || now < at) break
            offset += if (now >= at + timing.hopMs) 1f else ratio(now, at, timing.hopMs)
        }
        return offset
    }

    /** Voyageurs en plein saut à l'instant [now]. */
    fun hops(now: Long): List<Hop> {
        val list = ArrayList<Hop>()
        for (i in hopAt.indices) {
            val at = hopAt[i]
            if (at == NEVER || now < at) break
            if (now < at + timing.hopMs) list += Hop(i, hopBus[i], hopSeat[i], ratio(now, at, timing.hopMs))
        }
        return list
    }

    private fun ratio(
        now: Long,
        start: Long,
        duration: Long,
    ): Float = if (duration <= 0) 1f else ((now - start).toFloat() / duration).coerceIn(0f, 1f)

    private companion object {
        const val NEVER = Long.MAX_VALUE
        const val PAST = Long.MIN_VALUE / 4
    }
}
