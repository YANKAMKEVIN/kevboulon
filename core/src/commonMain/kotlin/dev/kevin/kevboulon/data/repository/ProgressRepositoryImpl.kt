package dev.kevin.kevboulon.data.repository

import dev.kevin.kevboulon.data.save.ProgressFormat
import dev.kevin.kevboulon.domain.model.Progress
import dev.kevin.kevboulon.domain.repository.ProgressRepository
import dev.kevin.kit.save.KeyValueStore
import dev.kevin.kit.save.SaveSource
import dev.kevin.kit.save.VersionedSave
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.updateAndGet

const val SAVE_KEY = "kevboulon.save"

/** Progression en mémoire, écrite à chaque changement dans une sauvegarde versionnée avec copie de secours. */
class ProgressRepositoryImpl(
    store: KeyValueStore,
) : ProgressRepository {
    private val save = VersionedSave(store, ProgressFormat, SAVE_KEY)
    private val loaded = save.load()
    private val state = MutableStateFlow(loaded.data)

    /** D'où vient la progression chargée au démarrage (principale, secours ou neuve). */
    val source: SaveSource = loaded.source

    override val progress: StateFlow<Progress> = state.asStateFlow()

    override fun update(transform: (Progress) -> Progress): Boolean {
        val next = state.updateAndGet { transform(it).let { p -> p.copy(writes = p.writes + 1) } }
        return save.write(next)
    }

    override fun reset() {
        save.erase()
        state.value = Progress()
    }
}
