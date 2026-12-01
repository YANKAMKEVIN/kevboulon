package dev.kevin.kevboulon.domain.rules

import dev.kevin.kevboulon.domain.model.Blocker
import dev.kevin.kevboulon.domain.model.Bus
import dev.kevin.kevboulon.domain.model.Cell
import dev.kevin.kevboulon.domain.model.Dest
import dev.kevin.kevboulon.domain.model.Docked
import dev.kevin.kevboulon.domain.model.GameState
import dev.kevin.kevboulon.domain.model.Level
import dev.kevin.kevboulon.domain.model.LossReason
import dev.kevin.kevboulon.domain.model.MoveEvent
import dev.kevin.kevboulon.domain.model.MoveResult
import dev.kevin.kevboulon.domain.model.Status

/**
 * Règles de la gare.
 *  - Un minibus sort s'il a la voie libre devant lui jusqu'au bord de la cour ; il se range à quai.
 *  - Le voyageur en tête de file monte dans un minibus à quai de sa destination (le plus rempli d'abord).
 *  - Un minibus plein s'en va et libère sa place.
 *  - Gagné quand la file est vide ; perdu quand le quai est plein et que personne ne peut monter.
 */
object Rules {
    const val MAX_BUSES = 60

    fun initial(level: Level): GameState {
        require(level.buses.size <= MAX_BUSES) { "Trop de minibus" }
        val yard = if (level.buses.isEmpty()) 0L else (1L shl level.buses.size) - 1
        val start = GameState(level, yard, List(level.slots) { null }, 0, Status.PLAYING)
        return if (level.queue.isEmpty()) start.copy(status = Status.WON) else start
    }

    /** Ce qui bloque le minibus [busId], ou `null` s'il a la voie libre. */
    fun blocker(
        state: GameState,
        busId: Int,
    ): Blocker? {
        val level = state.level
        val bus = level.buses[busId]
        val front = bus.front()
        var x = front.x + bus.dir.dx
        var y = front.y + bus.dir.dy
        while (x in 0 until level.width && y in 0 until level.height) {
            val cell = Cell(x, y)
            if (cell in level.blocks) return Blocker.ByStall(cell)
            val other = busAt(state, cell)
            if (other != null) return Blocker.ByBus(other)
            x += bus.dir.dx
            y += bus.dir.dy
        }
        return null
    }

    fun canExit(
        state: GameState,
        busId: Int,
    ): Boolean = state.inYard(busId) && blocker(state, busId) == null

    /** Minibus de la cour qui peuvent sortir maintenant. */
    fun exitable(state: GameState): List<Int> =
        state.level.buses.indices
            .filter { canExit(state, it) }

    fun busAt(
        state: GameState,
        cell: Cell,
    ): Int? =
        state.level.buses
            .firstOrNull { state.inYard(it.id) && covers(it, cell) }
            ?.id

    private fun covers(
        bus: Bus,
        cell: Cell,
    ): Boolean =
        if (bus.dir.horizontal) {
            cell.y == bus.y && cell.x >= bus.x && cell.x < bus.x + bus.len
        } else {
            cell.x == bus.x && cell.y >= bus.y && cell.y < bus.y + bus.len
        }

    /** Le joueur touche le minibus [busId]. */
    fun tap(
        state: GameState,
        busId: Int,
    ): MoveResult {
        if (state.status != Status.PLAYING || busId !in state.level.buses.indices || !state.inYard(busId)) return MoveResult.Ignored
        blocker(state, busId)?.let { return MoveResult.Blocked(busId, it) }
        val slot = state.quay.indexOfFirst { it == null }
        if (slot < 0) return MoveResult.Ignored
        val events = ArrayList<MoveEvent>()
        val quay = state.quay.toMutableList()
        quay[slot] = Docked(busId, 0)
        events += MoveEvent.Exited(busId, slot)
        val yard = state.yard and (1L shl busId).inv()
        val served = board(state.level, quay, state.served, events)
        val next = GameState(state.level, yard, quay, served, Status.PLAYING)
        return MoveResult.Moved(conclude(next), events)
    }

    /** Fait monter les voyageurs tant que la tête de file trouve son minibus ; renvoie le nouveau compte. */
    private fun board(
        level: Level,
        quay: MutableList<Docked?>,
        from: Int,
        events: MutableList<MoveEvent>,
    ): Int {
        var served = from
        while (served < level.queue.size) {
            val slot = boardingSlot(level, quay, level.queue[served])
            if (slot < 0) break
            val docked = quay[slot] ?: break
            val bus = level.buses[docked.busId]
            events += MoveEvent.Boarded(served, bus.id, docked.boarded)
            served++
            if (docked.boarded + 1 == bus.seats) {
                quay[slot] = null
                events += MoveEvent.Departed(bus.id, slot)
            } else {
                quay[slot] = docked.copy(boarded = docked.boarded + 1)
            }
        }
        return served
    }

    /** Place du minibus à quai où monte un voyageur pour [dest] : le plus rempli, puis la place la plus à gauche. */
    fun boardingSlot(
        level: Level,
        quay: List<Docked?>,
        dest: Dest,
    ): Int {
        var best = -1
        var bestBoarded = -1
        quay.forEachIndexed { i, d ->
            if (d != null && level.buses[d.busId].dest == dest && d.boarded > bestBoarded) {
                best = i
                bestBoarded = d.boarded
            }
        }
        return best
    }

    private fun conclude(state: GameState): GameState =
        when {
            state.served == state.level.queue.size -> state.copy(status = Status.WON)
            state.freeSlots == 0 -> state.copy(status = Status.LOST, loss = LossReason.QUAY_FULL)
            exitable(state).isEmpty() -> state.copy(status = Status.LOST, loss = LossReason.STUCK)
            else -> state
        }

    /** Un niveau est cohérent si chaque destination a autant de voyageurs que de places. */
    fun validate(level: Level): String? {
        val seats = level.buses.groupBy { it.dest }.mapValues { (_, b) -> b.sumOf { it.seats } }
        val travelers = level.queue.groupingBy { it }.eachCount()
        val occupied = HashSet<Cell>()
        for (bus in level.buses) {
            for (c in bus.cells()) {
                if (c.x !in 0 until level.width || c.y !in 0 until level.height) return "Minibus ${bus.id} hors de la cour"
                if (c in level.blocks || !occupied.add(c)) return "Case ${c.x},${c.y} occupée deux fois"
            }
        }
        return when {
            level.buses.withIndex().any { (i, b) -> b.id != i } -> "Identifiants de minibus désordonnés"
            seats != travelers -> "Places et voyageurs ne correspondent pas"
            level.slots < 1 -> "Aucune place à quai"
            else -> null
        }
    }
}
