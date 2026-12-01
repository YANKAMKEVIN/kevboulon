package dev.kevin.kevboulon.scene

import dev.kevin.kevboulon.domain.model.Cell
import dev.kevin.kevboulon.domain.model.GameState
import dev.kevin.kevboulon.domain.model.Level
import dev.kevin.kevboulon.domain.model.MoveEvent
import dev.kevin.kevboulon.domain.model.Pose

/** Durées des animations, en millisecondes. Tout à zéro en mode rapide (parcours automatisés). */
data class Timing(
    /** Le boulon se dévisse, vole et se revisse. */
    val boltMs: Long = 360,
    /** Instant où le boulon quitte son trou : les planches réagissent alors. */
    val liftMs: Long = 110,
    val swingMs: Long = 340,
    /** Une chute dure moins de 400 ms. */
    val fallMs: Long = 380,
    val bumpMs: Long = 320,
) {
    companion object {
        val INSTANT = Timing(0, 0, 0, 0, 0)
    }
}

enum class PlankPhase { STILL, SWINGING, FALLING, GONE }

/** Où en est une planche : sa pose de départ, sa pose d'arrivée (pivot) et l'avancement (0..1). */
data class PlankFrame(
    val phase: PlankPhase,
    val pose: Pose?,
    val target: Pose? = null,
    val pivot: Cell? = null,
    val progress: Float = 0f,
)

/** Un boulon en vol, du trou [from] au trou [to]. */
data class BoltFlight(
    val from: Int,
    val to: Int,
    val progress: Float,
)

enum class CueKind { UNSCREW, SCREW, SWING, FALL }

/** Un son à jouer à l'instant [at] ; [step] monte d'un cran à chaque planche tombée. */
data class Cue(
    val at: Long,
    val kind: CueKind,
    val step: Int = 0,
)

/**
 * La scène animée du plateau, en Kotlin pur : elle transforme les événements des règles en une
 * chronologie (le boulon se dévisse et vole, les planches pivotent ou tombent) que l'écran lit à chaque
 * image. On peut rejouer pendant une animation : les chronologies se chevauchent sans se gêner.
 */
class BoardScene(
    private val level: Level,
    private val timing: Timing = Timing(),
) {
    private val planks = level.planks.size
    private val poses = arrayOfNulls<Pose>(planks)
    private val before = arrayOfNulls<Pose>(planks)
    private val pivots = arrayOfNulls<Cell>(planks)
    private val swingAt = LongArray(planks) { NEVER }
    private val fallAt = LongArray(planks) { NEVER }
    private val flightFrom = IntArray(level.holes.size) { -1 }
    private val flightAt = LongArray(level.holes.size) { NEVER }
    private val bumpAt = LongArray(level.holes.size) { NEVER }

    /** Instant où toutes les animations lancées seront finies. */
    var settleAt: Long = PAST
        private set

    /** Remet la scène dans l'état [state], sans animation (reprise, annulation, nouveau niveau). */
    fun reset(state: GameState) {
        for (p in 0 until planks) {
            poses[p] = state.poses[p]
            before[p] = state.poses[p]
            pivots[p] = null
        }
        swingAt.fill(NEVER)
        fallAt.fill(NEVER)
        flightFrom.fill(-1)
        flightAt.fill(NEVER)
        bumpAt.fill(NEVER)
        settleAt = PAST
    }

    /** Programme les animations d'un coup joué à l'instant [now] ; renvoie les sons à jouer, dans l'ordre. */
    fun apply(
        events: List<MoveEvent>,
        now: Long,
    ): List<Cue> {
        val cues = ArrayList<Cue>()
        val react = now + timing.liftMs
        for (event in events) {
            when (event) {
                is MoveEvent.BoltMoved -> {
                    flightFrom[event.to] = event.from
                    flightAt[event.to] = now
                    flightFrom[event.from] = -1
                    settle(now + timing.boltMs)
                    cues += Cue(now, CueKind.UNSCREW)
                    cues += Cue(now + timing.boltMs, CueKind.SCREW)
                }
                is MoveEvent.Swung -> {
                    before[event.plank] = event.from
                    poses[event.plank] = event.to
                    pivots[event.plank] = event.pivot
                    swingAt[event.plank] = react
                    settle(react + timing.swingMs)
                    cues += Cue(react, CueKind.SWING)
                }
                is MoveEvent.Fell -> {
                    before[event.plank] = event.pose
                    poses[event.plank] = null
                    fallAt[event.plank] = react
                    settle(react + timing.fallMs)
                    cues += Cue(react, CueKind.FALL, poses.count { it == null } - 1)
                }
            }
        }
        return cues.sortedBy { it.at }
    }

    /** Toucher refusé sur le trou [hole] : le boulon (ou le trou) tremble à l'instant [now]. */
    fun bump(
        hole: Int,
        now: Long,
    ) {
        bumpAt[hole] = now
        settle(now + timing.bumpMs)
    }

    private fun settle(at: Long) {
        if (at > settleAt) settleAt = at
    }

    fun animating(now: Long): Boolean = now < settleAt

    fun plank(
        id: Int,
        now: Long,
    ): PlankFrame {
        val fall = fallAt[id]
        val swing = swingAt[id]
        return when {
            fall != NEVER && now >= fall + timing.fallMs -> PlankFrame(PlankPhase.GONE, null)
            fall != NEVER && now >= fall -> PlankFrame(PlankPhase.FALLING, before[id], progress = ratio(now, fall, timing.fallMs))
            fall != NEVER -> PlankFrame(PlankPhase.STILL, before[id])
            swing != NEVER && now < swing -> PlankFrame(PlankPhase.STILL, before[id])
            swing != NEVER && now < swing + timing.swingMs ->
                PlankFrame(PlankPhase.SWINGING, before[id], poses[id], pivots[id], ratio(now, swing, timing.swingMs))
            poses[id] == null -> PlankFrame(PlankPhase.GONE, null)
            else -> PlankFrame(PlankPhase.STILL, poses[id])
        }
    }

    /** Le boulon qui arrive au trou [hole], s'il est encore en vol à l'instant [now]. */
    fun flight(
        hole: Int,
        now: Long,
    ): BoltFlight? {
        val from = flightFrom[hole]
        val at = flightAt[hole]
        if (from < 0 || now >= at + timing.boltMs) return null
        return BoltFlight(from, hole, ratio(now, at, timing.boltMs))
    }

    /** Avancement du tremblement du trou [hole] (0..1), ou -1. */
    fun shake(
        hole: Int,
        now: Long,
    ): Float {
        val at = bumpAt[hole]
        return if (at != NEVER && now < at + timing.bumpMs) ratio(now, at, timing.bumpMs) else -1f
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
