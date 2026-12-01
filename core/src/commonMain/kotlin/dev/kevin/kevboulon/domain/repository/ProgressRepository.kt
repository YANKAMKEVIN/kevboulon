package dev.kevin.kevboulon.domain.repository

import dev.kevin.kevboulon.domain.model.Progress
import kotlinx.coroutines.flow.StateFlow

interface ProgressRepository {
    val progress: StateFlow<Progress>

    /** Applique [transform] et écrit ; renvoie faux si le système a refusé l'écriture. */
    fun update(transform: (Progress) -> Progress): Boolean

    fun reset()
}

/** Le jour courant, en jours depuis 1970 dans le fuseau du téléphone. */
fun interface Calendar {
    fun today(): Long
}
