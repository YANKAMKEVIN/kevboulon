package dev.kevin.kevboulon.domain.rules

import dev.kevin.kevboulon.domain.model.Cell
import dev.kevin.kevboulon.domain.model.GameState
import dev.kevin.kevboulon.domain.model.Level
import dev.kevin.kevboulon.domain.model.LevelIndex
import dev.kevin.kevboulon.domain.model.Move
import dev.kevin.kevboulon.domain.model.MoveEvent
import dev.kevin.kevboulon.domain.model.MoveResult
import dev.kevin.kevboulon.domain.model.Plank
import dev.kevin.kevboulon.domain.model.Pose
import dev.kevin.kevboulon.domain.model.Preview
import dev.kevin.kevboulon.domain.model.Refusal
import dev.kevin.kevboulon.domain.model.Status

/**
 * Règles de l'atelier. Physique discrète et déterministe, sans simulation continue :
 *  - un boulon tient chaque planche qui a un trou là où il est vissé ;
 *  - on dévisse un boulon qui tient au moins une planche et que rien ne cache (aucune planche posée
 *    par-dessus), et on le revisse dans un trou du panneau à nu : vide, et qu'aucune planche ne recouvre
 *    (même percée à cet endroit). Il y est rangé : il ne tient plus rien et ne bouge plus, sauf si une
 *    planche vient s'y accrocher en pivotant ;
 *  - une planche sans boulon tombe ; tenue par un seul, elle pivote pour pendre à la verticale, le plus
 *    long côté en bas (tenue en son milieu, elle reste en équilibre) ;
 *  - gagné quand toutes les planches sont tombées ; perdu quand plus aucun coup n'est possible.
 */
object Rules {
    /** Les boulons tiennent dans un mot de 64 bits. */
    const val MAX_HOLES = 62

    fun initial(level: Level): GameState {
        require(level.holes.size <= MAX_HOLES) { "Trop de trous" }
        var bolts = 0L
        level.bolts.forEach { bolts = bolts or (1L shl it) }
        val poses = settle(level, bolts, level.planks.map { it.start }, null)
        return conclude(GameState(level, bolts, poses, Status.PLAYING))
    }

    /** Rang de la case [cell] sous la planche [plank] posée en [pose], ou `null`. */
    fun rankAt(
        plank: Plank,
        pose: Pose,
        cell: Cell,
    ): Int? = pose.rankOf(cell, plank.length)

    /**
     * Planche qui cache le boulon du trou [hole] (la plus haute posée par-dessus sans trou à cet endroit),
     * ou `null` s'il est visible.
     */
    fun hider(
        state: GameState,
        hole: Int,
    ): Int? {
        val bit = 1L shl hole
        var pinnedTop = -1
        var hider = -1
        state.infos.forEachIndexed { id, info ->
            when {
                info == null -> Unit
                info.pinHoles and bit != 0L -> pinnedTop = id
                info.span and bit != 0L -> hider = id
            }
        }
        return hider.takeIf { it > pinnedTop }
    }

    /** Planche posée sur le trou [hole] (la plus haute), ou `null` si le trou est à nu. */
    fun cover(
        state: GameState,
        hole: Int,
    ): Int? {
        val bit = 1L shl hole
        return state.infos.indexOfLast { it != null && it.span and bit != 0L }.takeIf { it >= 0 }
    }

    /** Trous recouverts par au moins une planche. */
    private fun covered(state: GameState): Long {
        var mask = 0L
        state.infos.forEach { if (it != null) mask = mask or it.span }
        return mask
    }

    /** Trous vides et à nu : les seuls où l'on peut revisser. */
    fun freeHoles(state: GameState): Long = state.level.index.all and state.bolts.inv() and covered(state).inv()

    /** Vrai si le boulon du trou [hole] tient au moins une planche. */
    fun holds(
        state: GameState,
        hole: Int,
    ): Boolean {
        val bit = 1L shl hole
        return state.hasBolt(hole) && state.infos.any { it != null && it.pinHoles and bit != 0L }
    }

    fun canLift(
        state: GameState,
        hole: Int,
    ): Boolean = holds(state, hole) && hider(state, hole) == null

    fun canReceive(
        state: GameState,
        hole: Int,
    ): Boolean = hole in state.level.holes.indices && freeHoles(state) and (1L shl hole) != 0L

    /** Trous où le boulon du trou [from] peut aller. */
    fun targets(
        state: GameState,
        from: Int,
    ): List<Int> =
        if (state.status != Status.PLAYING || !canLift(state, from)) {
            emptyList()
        } else {
            bits(freeHoles(state))
        }

    /** Tous les coups possibles. */
    fun moves(state: GameState): List<Move> {
        val free = bits(freeHoles(state))
        if (free.isEmpty()) return emptyList()
        return bits(state.bolts).filter { canLift(state, it) }.flatMap { from -> free.map { Move(from, it) } }
    }

    /** Trous qu'une planche encore accrochée pourra recouvrir un jour ; les autres sont interchangeables. */
    internal fun relevant(state: GameState): Long {
        var mask = 0L
        val reach = state.level.index.reach
        state.poses.forEachIndexed { i, pose -> if (pose != null) mask = mask or reach[i] }
        return mask
    }

    /**
     * Coups pour la recherche : ranger un boulon dans un trou qu'aucune planche n'atteindra jamais revient
     * au même quel que soit ce trou, on n'en garde qu'un.
     */
    internal fun searchMoves(state: GameState): List<Move> {
        val free = freeHoles(state)
        if (free == 0L) return emptyList()
        val relevant = relevant(state)
        val idle = free and relevant.inv()
        val targets = bits((free and relevant) or (idle and -idle))
        return bits(state.bolts).filter { canLift(state, it) }.flatMap { from -> targets.map { Move(from, it) } }
    }

    /** Vrai s'il reste au moins un coup (sans tous les énumérer). */
    private fun hasMove(state: GameState): Boolean =
        freeHoles(state) != 0L && bits(state.bolts).any { canLift(state, it) }

    private fun bits(mask: Long): List<Int> {
        val list = ArrayList<Int>(mask.countOneBits())
        var m = mask
        while (m != 0L) {
            val i = m.countTrailingZeroBits()
            list += i
            m = m and (m - 1)
        }
        return list
    }

    fun move(
        state: GameState,
        move: Move,
    ): MoveResult = move(state, move.from, move.to)

    /** Dévisse le boulon du trou [from] et le revisse dans le trou [to]. */
    fun move(
        state: GameState,
        from: Int,
        to: Int,
    ): MoveResult {
        refusal(state, from, to)?.let { return it }
        val events = mutableListOf<MoveEvent>(MoveEvent.BoltMoved(from, to))
        val bolts = (state.bolts and (1L shl from).inv()) or (1L shl to)
        val poses = settle(state.level, bolts, state.poses, events)
        return MoveResult.Moved(conclude(GameState(state.level, bolts, poses, Status.PLAYING)), events)
    }

    /** Joue un coup déjà reconnu légal, sans vérification ni événements : la voie rapide du solveur. */
    internal fun advance(
        state: GameState,
        move: Move,
    ): GameState {
        val bolts = (state.bolts and (1L shl move.from).inv()) or (1L shl move.to)
        return conclude(GameState(state.level, bolts, settle(state.level, bolts, state.poses, null), Status.PLAYING))
    }

    /** Ce que ferait le retrait du boulon du trou [hole], avant même de choisir où le revisser. */
    fun preview(
        state: GameState,
        hole: Int,
    ): Preview {
        if (!state.hasBolt(hole)) return Preview(emptyList(), emptyMap())
        val events = ArrayList<MoveEvent>()
        settle(state.level, state.bolts and (1L shl hole).inv(), state.poses, events)
        return Preview(
            falls = events.filterIsInstance<MoveEvent.Fell>().map { it.plank },
            swings = events.filterIsInstance<MoveEvent.Swung>().associate { it.plank to it.to },
        )
    }

    /** Pose d'une planche tenue seulement au rang [rank] : elle pend, le plus long côté en bas. */
    fun hang(
        plank: Plank,
        pose: Pose,
        rank: Int,
    ): Pose = LevelIndex.hang(plank, pose, rank)

    /**
     * Applique la pesanteur : chaque planche ne dépend que des boulons, donc une seule passe suffit.
     * Une planche qui pivote et dont un trou retombe sur un boulon s'y accroche.
     */
    private fun settle(
        level: Level,
        bolts: Long,
        poses: List<Pose?>,
        events: MutableList<MoveEvent>?,
    ): List<Pose?> =
        level.planks.map { plank ->
            val pose = poses[plank.id] ?: return@map null
            val held = level.index.info(plank, pose).pinHoles and bolts
            when (held.countOneBits()) {
                0 -> {
                    events?.add(MoveEvent.Fell(plank.id, pose))
                    null
                }
                1 -> {
                    val pivot = level.holes[held.countTrailingZeroBits()]
                    val hung = hang(plank, pose, pose.rankOf(pivot, plank.length) ?: 0)
                    if (hung != pose) events?.add(MoveEvent.Swung(plank.id, pose, hung, pivot))
                    hung
                }
                else -> pose
            }
        }

    private fun conclude(state: GameState): GameState =
        when {
            state.remaining == 0 -> state.copy(status = Status.WON)
            !hasMove(state) -> state.copy(status = Status.LOST)
            else -> state
        }

    /** Un niveau est cohérent si tout est dans le panneau et qu'aucune planche ne bouge au départ. */
    fun validate(level: Level): String? {
        val inside = { c: Cell -> c.x in 0 until level.width && c.y in 0 until level.height }
        return when {
            level.holes.size > MAX_HOLES -> "Trop de trous"
            level.holes.toSet().size != level.holes.size -> "Trou en double"
            !level.holes.all(inside) -> "Trou hors du panneau"
            level.bolts.any { it !in level.holes.indices } -> "Boulon hors des trous"
            level.planks.withIndex().any { (i, p) -> p.id != i } -> "Identifiants de planches désordonnés"
            level.planks.any { it.length < 1 || (it.from.x != it.to.x && it.from.y != it.to.y) } -> "Planche ni droite ni horizontale"
            level.planks.any { p -> !inside(p.from) || !inside(p.to) } -> "Planche hors du panneau"
            level.planks.any { p -> p.holes.isEmpty() || p.holes.any { it !in 0..p.length } } -> "Trou de planche hors de la planche"
            else -> stability(level)
        }
    }

    private fun stability(level: Level): String? {
        var bolts = 0L
        level.bolts.forEach { bolts = bolts or (1L shl it) }
        val events = ArrayList<MoveEvent>()
        settle(level, bolts, level.planks.map { it.start }, events)
        return if (events.isEmpty()) null else "Une planche bouge dès le départ"
    }
}

/** Pourquoi le coup [from] → [to] ne se joue pas, ou `null` s'il est légal. */
private fun refusal(
    state: GameState,
    from: Int,
    to: Int,
): MoveResult? {
    val holes = state.level.holes.indices
    val hider = if (from in holes) Rules.hider(state, from) else null
    return when {
        state.status != Status.PLAYING || from !in holes || to !in holes || from == to -> MoveResult.Ignored
        !state.hasBolt(from) -> MoveResult.Refused(from, Refusal.EMPTY, null)
        hider != null -> MoveResult.Refused(from, Refusal.HIDDEN, hider)
        !Rules.holds(state, from) -> MoveResult.Refused(from, Refusal.PARKED, null)
        state.hasBolt(to) -> MoveResult.Ignored
        else -> Rules.cover(state, to)?.let { MoveResult.Refused(to, Refusal.COVERED, it) }
    }
}
