package dev.kevin.kevboulon.domain.generator

import dev.kevin.kevboulon.domain.model.Bus
import dev.kevin.kevboulon.domain.model.Cell
import dev.kevin.kevboulon.domain.model.Dest
import dev.kevin.kevboulon.domain.model.Dir
import dev.kevin.kevboulon.domain.model.Docked
import dev.kevin.kevboulon.domain.model.GameState
import dev.kevin.kevboulon.domain.model.Level
import dev.kevin.kevboulon.domain.model.MoveResult
import dev.kevin.kevboulon.domain.model.Status
import dev.kevin.kevboulon.domain.rules.Rules
import dev.kevin.kit.random.Mulberry32

/**
 * Paramètres d'un niveau généré.
 * [window] est le nombre de minibus que la solution de référence garde à quai en même temps :
 * plus il approche [slots], moins le joueur a de marge.
 */
data class GenParams(
    val width: Int,
    val height: Int,
    val buses: Int,
    val dests: Int,
    val slots: Int,
    val window: Int,
    val longRatio: Double = 0.0,
    val stalls: Int = 0,
    val mystery: Boolean = false,
    val minLayers: Int = 1,
    /** Positions comparées pour chaque minibus : plus il y en a, plus la cour est emmêlée. */
    val jam: Int = 3,
)

/**
 * Générateur de niveaux reproductible (même graine, même niveau) et gagnable par construction :
 * la cour est d'abord vidable, puis la file des voyageurs est écrite en jouant une vraie solution.
 */
object LevelGenerator {
    private const val YARD_TRIES = 120
    private const val PLACE_TRIES = 60

    fun generate(
        params: GenParams,
        seed: Long,
    ): Level {
        require(params.window in 1..params.slots) { "Fenêtre hors du quai" }
        require(params.dests in 1..Dest.entries.size) { "Nombre de destinations invalide" }
        val rng = Mulberry32(seed)
        var best: Level? = null
        var bestLayers = -1
        repeat(YARD_TRIES) {
            val yard = placeYard(params, rng) ?: return@repeat
            val layers = layers(yard)
            if (layers == 0) return@repeat
            if (layers > bestLayers) {
                val level = writeQueue(yard, params, rng)
                if (level != null) {
                    best = level
                    bestLayers = layers
                }
            }
            if (bestLayers >= params.minLayers) return best ?: error("inatteignable")
        }
        return best ?: error("Aucune cour vidable pour $params (graine $seed)")
    }

    /** Pose les étals puis les minibus au hasard ; `null` si la cour est trop pleine. */
    private fun placeYard(
        params: GenParams,
        rng: Mulberry32,
    ): Level? {
        val taken = HashSet<Cell>()
        val stalls = HashSet<Cell>()
        var guard = 0
        while (stalls.size < params.stalls && guard++ < PLACE_TRIES) {
            val c = Cell(rng.nextInt(params.width), rng.nextInt(params.height))
            if (taken.add(c)) stalls += c
        }
        val buses = ArrayList<Bus>()
        while (buses.size < params.buses) {
            val bus = placeBus(buses.size, params, buses, taken, rng) ?: return null
            buses += bus
            taken += bus.cells()
        }
        return Level(params.width, params.height, buses, emptyList(), params.slots, stalls, params.mystery)
    }

    /**
     * Pose un minibus qui a la voie libre à cet instant : il sortira avant tous ceux déjà posés, donc la cour
     * reste vidable. Parmi [GenParams.jam] positions possibles, on garde celle qui barre le plus de voies.
     */
    private fun placeBus(
        id: Int,
        params: GenParams,
        placed: List<Bus>,
        taken: Set<Cell>,
        rng: Mulberry32,
    ): Bus? {
        var best: Bus? = null
        var bestScore = -1
        var found = 0
        var tries = 0
        while (found < params.jam && tries++ < PLACE_TRIES) {
            val len = if (rng.next() < params.longRatio) 3 else 2
            val dir = Dir.entries[rng.nextInt(Dir.entries.size)]
            val maxX = params.width - if (dir.horizontal) len else 1
            val maxY = params.height - if (dir.horizontal) 1 else len
            if (maxX < 0 || maxY < 0) continue
            val bus = Bus(id, rng.nextInt(maxX + 1), rng.nextInt(maxY + 1), len, dir, Dest.PLAGE)
            val cells = bus.cells()
            if (cells.any { it in taken } || path(bus, params).any { it in taken }) continue
            found++
            val score = placed.count { other -> path(other, params).any { it in cells } }
            if (score > bestScore) {
                best = bus
                bestScore = score
            }
        }
        return best
    }

    /** Cases que le minibus traverse pour sortir de la cour. */
    private fun path(
        bus: Bus,
        params: GenParams,
    ): List<Cell> {
        val cells = ArrayList<Cell>()
        var x = bus.front().x + bus.dir.dx
        var y = bus.front().y + bus.dir.dy
        while (x in 0 until params.width && y in 0 until params.height) {
            cells += Cell(x, y)
            x += bus.dir.dx
            y += bus.dir.dy
        }
        return cells
    }

    /** Nombre de vagues de sorties nécessaires pour vider la cour ; 0 si elle ne se vide pas. */
    fun layers(level: Level): Int {
        var state = bare(level)
        var count = 0
        while (state.yard != 0L) {
            val free = Rules.exitable(state)
            if (free.isEmpty()) return 0
            var yard = state.yard
            free.forEach { yard = yard and (1L shl it).inv() }
            state = state.copy(yard = yard)
            count++
        }
        return count
    }

    private fun bare(level: Level): GameState {
        val yard = if (level.buses.isEmpty()) 0L else (1L shl level.buses.size) - 1
        return GameState(level, yard, List(level.slots) { null }, 0, Status.PLAYING)
    }

    /**
     * Attribue les destinations puis écrit la file en jouant : on sort les minibus dans un ordre valide,
     * jamais plus de [GenParams.window] à quai, et chaque voyageur ajouté monte aussitôt.
     */
    private fun writeQueue(
        yardLevel: Level,
        params: GenParams,
        rng: Mulberry32,
    ): Level? {
        val dests = shuffled(Dest.entries, rng).take(params.dests)
        val buses = yardLevel.buses.map { it.copy(dest = dests[if (it.id < dests.size) it.id else rng.nextInt(dests.size)]) }
        val level = yardLevel.copy(buses = buses)
        val order = exitOrder(level, rng)
        val queue = ArrayList<Dest>()
        val quay = MutableList<Docked?>(params.slots) { null }
        var next = 0
        while (next < order.size || quay.any { it != null }) {
            val docked = quay.count { it != null }
            val mayDock = next < order.size && docked < params.window
            if (mayDock && (docked == 0 || rng.next() < DOCK_CHANCE)) {
                quay[quay.indexOfFirst { it == null }] = Docked(order[next++], 0)
            } else {
                val present = quay.filterNotNull()
                val pick = present[rng.nextInt(present.size)]
                val dest = buses[pick.busId].dest
                queue += dest
                val slot = Rules.boardingSlot(level, quay, dest)
                val d = quay[slot] ?: return null
                quay[slot] = if (d.boarded + 1 == buses[d.busId].seats) null else d.copy(boarded = d.boarded + 1)
            }
        }
        val done = level.copy(queue = queue)
        return done.takeIf { Rules.validate(it) == null && replays(it, order) }
    }

    /** Ordre de sortie valide, tiré au hasard parmi les minibus libres à chaque pas. */
    private fun exitOrder(
        level: Level,
        rng: Mulberry32,
    ): List<Int> {
        var state = bare(level)
        val order = ArrayList<Int>()
        while (state.yard != 0L) {
            val free = Rules.exitable(state)
            val id = free[rng.nextInt(free.size)]
            order += id
            state = state.copy(yard = state.yard and (1L shl id).inv())
        }
        return order
    }

    /** Vrai si la suite [order] gagne le niveau avec les vraies règles. */
    fun replays(
        level: Level,
        order: List<Int>,
    ): Boolean {
        var state = Rules.initial(level)
        for (id in order) {
            state = (Rules.tap(state, id) as? MoveResult.Moved)?.state ?: return false
        }
        return state.status == Status.WON
    }

    private fun <T> shuffled(
        items: List<T>,
        rng: Mulberry32,
    ): List<T> {
        val list = items.toMutableList()
        for (i in list.lastIndex downTo 1) {
            val j = rng.nextInt(i + 1)
            val t = list[i]
            list[i] = list[j]
            list[j] = t
        }
        return list
    }

    private const val DOCK_CHANCE = 0.45
}
