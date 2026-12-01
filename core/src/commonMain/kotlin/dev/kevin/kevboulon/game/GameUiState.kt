package dev.kevin.kevboulon.game

import dev.kevin.kevboulon.domain.campaign.Feature
import dev.kevin.kevboulon.domain.campaign.Lesson
import dev.kevin.kevboulon.domain.model.Blocker
import dev.kevin.kevboulon.domain.model.GameState
import dev.kevin.kevboulon.domain.model.LossReason
import dev.kevin.kevboulon.domain.session.Hint

/** Ce qu'on joue : un niveau de la route, ou le départ du jour. */
sealed interface GameMode {
    data class Route(
        val number: Int,
    ) : GameMode

    data class Daily(
        val day: Long,
    ) : GameMode
}

/** Fenêtre affichée par-dessus le plateau (le plateau ne bouge jamais). */
sealed interface Overlay {
    data object None : Overlay

    data object Pause : Overlay

    data class Won(
        val stars: Int,
        /** Numéro du titre de victoire (ils changent à chaque fois). */
        val title: Int,
        /** Niveaux restants avant le prochain coffre (route seulement). */
        val toChest: Int,
        /** Gare dont le coffre vient de s'ouvrir, ou -1. */
        val chest: Int,
        /** Nouveauté qui arrive au niveau suivant. */
        val unlocks: Feature?,
        /** Série de jours après ce départ du jour, ou 0 sur la route. */
        val streak: Int,
    ) : Overlay

    data class Lost(
        val reason: LossReason,
    ) : Overlay
}

/** Un minibus touché alors qu'il est bloqué : l'écran montre par quoi. */
data class BlockedTap(
    val busId: Int,
    val by: Blocker,
    /** Change à chaque toucher, pour rejouer l'effet. */
    val stamp: Int,
)

data class GameUiState(
    val mode: GameMode,
    val game: GameState,
    val canUndo: Boolean = false,
    /** La position ne peut plus être gagnée : le bouton Annuler se signale. */
    val deadEnd: Boolean = false,
    val hint: Hint? = null,
    val blocked: BlockedTap? = null,
    val lesson: Lesson? = null,
    /** Minibus montré par la main du tutoriel. */
    val pointAt: Int? = null,
    val overlay: Overlay = Overlay.None,
    /** Prochaine nouveauté de la route, annoncée sous le plateau. */
    val upcoming: Feature? = null,
)

sealed interface GameEvent {
    data class BusTapped(
        val busId: Int,
    ) : GameEvent

    data object UndoClicked : GameEvent

    data object HintClicked : GameEvent

    data object RestartClicked : GameEvent

    data object PauseClicked : GameEvent

    data object ResumeClicked : GameEvent

    data object HintDismissed : GameEvent

    /** Gérés par l'écran (navigation) : niveau suivant et retour à l'accueil. */
    data object NextClicked : GameEvent

    data object HomeClicked : GameEvent
}

/** Sons et vibrations du plateau (fournis par l'appli, muets en test). */
interface BoardFeedback {
    fun exit()

    /** Un voyageur s'assoit ; [step] monte à chaque voyageur du même minibus. */
    fun hop(step: Int)

    fun depart()

    fun blocked()

    fun undo()

    fun hint()

    fun win()

    fun lose()

    object Silent : BoardFeedback {
        override fun exit() = Unit

        override fun hop(step: Int) = Unit

        override fun depart() = Unit

        override fun blocked() = Unit

        override fun undo() = Unit

        override fun hint() = Unit

        override fun win() = Unit

        override fun lose() = Unit
    }
}
