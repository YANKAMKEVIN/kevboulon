package dev.kevin.kevboulon

import dev.kevin.kevboulon.domain.model.Bus
import dev.kevin.kevboulon.domain.model.Dest
import dev.kevin.kevboulon.domain.model.Dir
import dev.kevin.kevboulon.domain.model.GameState
import dev.kevin.kevboulon.domain.model.Level
import dev.kevin.kevboulon.domain.model.MoveResult
import dev.kevin.kevboulon.domain.model.Progress
import dev.kevin.kevboulon.domain.repository.ProgressRepository
import dev.kevin.kevboulon.domain.rules.Rules
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Progression en mémoire pour les tests ; [fail] simule un stockage plein. */
class FakeProgressRepository(
    start: Progress = Progress(),
    var fail: Boolean = false,
) : ProgressRepository {
    private val state = MutableStateFlow(start)
    override val progress: StateFlow<Progress> = state

    override fun update(transform: (Progress) -> Progress): Boolean {
        state.value = transform(state.value).let { it.copy(writes = it.writes + 1) }
        return !fail
    }

    override fun reset() {
        state.value = Progress()
    }
}

fun bus(
    id: Int,
    x: Int,
    y: Int,
    dir: Dir,
    dest: Dest,
    len: Int = 2,
) = Bus(id, x, y, len, dir, dest)

fun travelers(vararg groups: Pair<Dest, Int>): List<Dest> = groups.flatMap { (d, n) -> List(n) { d } }

/** Deux minibus : le 0 (Plage) est barré par le 1 (Marché). */
val BLOCKED_PAIR =
    Level(
        4,
        4,
        listOf(bus(0, 0, 2, Dir.E, Dest.PLAGE), bus(1, 3, 1, Dir.N, Dest.MARCHE)),
        travelers(Dest.MARCHE to 4, Dest.PLAGE to 4),
        slots = 2,
    )

/** Trois minibus libres, deux places à quai : il faut suivre la file. */
val THREE_FREE =
    Level(
        4,
        4,
        listOf(bus(0, 0, 0, Dir.W, Dest.PLAGE), bus(1, 1, 2, Dir.E, Dest.VILLAGE), bus(2, 3, 0, Dir.N, Dest.MARCHE)),
        travelers(Dest.MARCHE to 4, Dest.VILLAGE to 4, Dest.PLAGE to 4),
        slots = 2,
    )

fun GameState.play(vararg ids: Int): GameState = ids.fold(this) { s, id -> (Rules.tap(s, id) as MoveResult.Moved).state }
