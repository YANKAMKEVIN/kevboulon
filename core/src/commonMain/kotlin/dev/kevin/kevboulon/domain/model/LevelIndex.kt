package dev.kevin.kevboulon.domain.model

/**
 * Ce qu'une planche posée occupe, en masques de trous du panneau (un bit par trou) :
 * [span] les trous qu'elle recouvre, [pinHoles] ceux qui tombent sous un de ses trous à elle.
 */
class PoseInfo(
    val span: Long,
    val pinHoles: Long,
    /** Numéro de la pose parmi celles de la planche (à partir de 1), ou -1 si elle n'est pas indexée. */
    val id: Int = -1,
)

/**
 * Index précalculé d'un niveau : pour chaque planche, toutes les poses qu'elle peut prendre (celle du
 * départ, puis pendue par l'un de ses trous). Les règles se réduisent
 * alors à des opérations sur des masques : le solveur et le générateur vont vite. Immuable une fois
 * construit, donc lisible depuis plusieurs fils.
 */
class LevelIndex(
    private val level: Level,
) {
    /** Tous les trous du panneau. */
    val all: Long = if (level.holes.isEmpty()) 0L else -1L ushr (Long.SIZE_BITS - level.holes.size)

    private val infos: List<Map<Pose, PoseInfo>> =
        level.planks.map { plank ->
            reachable(plank).withIndex().associate { (i, pose) -> pose to compute(plank, pose, i + 1) }
        }

    /** Trous que chaque planche peut recouvrir un jour, dans l'une ou l'autre de ses poses possibles. */
    val reach: List<Long> = infos.map { poses -> poses.values.fold(0L) { acc, info -> acc or info.span } }

    fun info(
        plank: Plank,
        pose: Pose,
    ): PoseInfo = infos[plank.id][pose] ?: compute(plank, pose)

    /**
     * Les poses de toutes les planches tassées dans un entier (8 bits par planche, 0 = tombée) :
     * la clé d'une position pour le solveur. `null` si le niveau ne s'y prête pas.
     */
    fun pack(infos: List<PoseInfo?>): Long? {
        if (infos.size > packedPlanks) return null
        var packed = 0L
        for (i in infos.indices) {
            val id = infos[i]?.id ?: 0
            if (id < 0 || id > packMask) return null
            packed = packed or (id.toLong() shl (i * packBits))
        }
        return packed
    }

    private val packBits = 8
    private val packMask = 255
    private val packedPlanks = 8

    private fun compute(
        plank: Plank,
        pose: Pose,
        id: Int = -1,
    ): PoseInfo {
        var span = 0L
        var pins = 0L
        for (rank in 0..plank.length) {
            val hole = level.holeAt(pose.at(rank)) ?: continue
            span = span or (1L shl hole)
            if (rank in plank.holes) pins = pins or (1L shl hole)
        }
        return PoseInfo(span, pins, id)
    }

    /**
     * Poses qu'une planche peut prendre : celle du départ, puis, de proche en proche, pendue à l'un de ses
     * trous posé sur un trou du panneau (seul endroit où un boulon peut la tenir).
     */
    private fun reachable(plank: Plank): Set<Pose> {
        val seen = LinkedHashSet<Pose>()
        val queue = ArrayDeque(listOf(plank.start))
        while (queue.isNotEmpty()) {
            val pose = queue.removeFirst()
            if (!seen.add(pose)) continue
            for (rank in plank.holes) {
                if (level.holeAt(pose.at(rank)) != null) queue += hang(plank, pose, rank)
            }
        }
        return seen
    }

    companion object {
        /** Pose d'une planche tenue seulement au rang [rank] : elle pend, le plus long côté en bas. */
        fun hang(
            plank: Plank,
            pose: Pose,
            rank: Int,
        ): Pose {
            val pivot = pose.at(rank)
            val len = plank.length
            return when {
                rank * 2 == len -> pose
                rank > len - rank -> Pose(Cell(pivot.x, pivot.y + rank), 0, -1)
                else -> Pose(Cell(pivot.x, pivot.y - rank), 0, 1)
            }
        }
    }
}
