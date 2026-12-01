package dev.kevin.kevboulon.game

import dev.kevin.kevboulon.domain.campaign.Feature
import dev.kevin.kevboulon.domain.campaign.Lesson
import dev.kevin.kevboulon.domain.model.GameState
import dev.kevin.kevboulon.domain.model.Preview
import dev.kevin.kevboulon.domain.model.Refusal
import dev.kevin.kevboulon.domain.session.Hint

/** Ce qu'on joue : un niveau de la route, ou l'atelier du jour. */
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
        /** Coups joués : la phrase de victoire nomme la performance. */
        val moves: Int,
        /** Coups de la plus courte victoire (0 si inconnue), pour dire si le chemin était parfait. */
        val par: Int,
        /** Niveaux restants avant le prochain coffre (route seulement). */
        val toChest: Int,
        /** Atelier dont le coffre vient de s'ouvrir, ou -1. */
        val chest: Int,
        /** Nouveauté qui arrive au niveau suivant. */
        val unlocks: Feature?,
        /** Série de jours après l'atelier du jour, ou 0 sur la route. */
        val streak: Int,
    ) : Overlay

    /** Plus aucun trou libre : plus aucun coup possible. */
    data object Lost : Overlay
}

/** Un toucher refusé : l'écran dit pourquoi et montre la planche qui gêne. */
data class BlockedTap(
    val hole: Int,
    val reason: Refusal,
    val plank: Int?,
    /** Change à chaque toucher, pour rejouer l'effet. */
    val stamp: Int,
)

data class GameUiState(
    val mode: GameMode,
    val game: GameState,
    val canUndo: Boolean = false,
    /** Coups joués depuis le début de la partie. */
    val moves: Int = 0,
    /** La position ne peut plus être gagnée : le bouton Annuler se signale. */
    val deadEnd: Boolean = false,
    val hint: Hint? = null,
    val blocked: BlockedTap? = null,
    /** Trou du boulon pris en main, ses trous d'arrivée possibles et l'aperçu de ce qu'il va se passer. */
    val selected: Int? = null,
    val targets: List<Int> = emptyList(),
    val preview: Preview? = null,
    val lesson: Lesson? = null,
    /** Trou montré par la main du tutoriel (le boulon à prendre, puis le trou où le poser). */
    val pointAt: Int? = null,
    val overlay: Overlay = Overlay.None,
    /** Prochaine nouveauté de la route, annoncée sous le plateau. */
    val upcoming: Feature? = null,
)

sealed interface GameEvent {
    /** Toucher d'un trou : prendre le boulon qui y est, ou y poser celui qu'on tient. */
    data class HoleTapped(
        val hole: Int,
    ) : GameEvent

    /** Début d'un glisser sur un boulon : il est pris en main (sans le relâcher s'il l'était déjà). */
    data class BoltPicked(
        val hole: Int,
    ) : GameEvent

    /** Toucher à côté : on repose le boulon tenu. */
    data object SelectionCleared : GameEvent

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
    /** Un boulon est pris en main. */
    fun pick()

    fun unscrew()

    fun screw()

    fun swing()

    /** Une planche tombe ; [step] monte à chaque planche tombée du niveau. */
    fun fall(step: Int)

    fun blocked()

    fun undo()

    fun hint()

    fun win()

    fun lose()

    object Silent : BoardFeedback {
        override fun pick() = Unit

        override fun unscrew() = Unit

        override fun screw() = Unit

        override fun swing() = Unit

        override fun fall(step: Int) = Unit

        override fun blocked() = Unit

        override fun undo() = Unit

        override fun hint() = Unit

        override fun win() = Unit

        override fun lose() = Unit
    }
}
