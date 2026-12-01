package dev.kevin.kevboulon.presentation.feedback

import dev.kevin.kevboulon.domain.model.GameSettings
import dev.kevin.kevboulon.game.BoardFeedback
import dev.kevin.kit.ui.Haptics
import dev.kevin.kit.ui.SoundPlayer

/** Noms des sons de la banque (synthétisés par `outils/sons.py`). */
object Sounds {
    const val FALL_STEPS = 6
    const val MUSIC = "musique"
    const val PICK = "prise"
    const val UNSCREW = "devisse"
    const val SCREW = "visse"
    const val SWING = "pivote"
    const val BLOCKED = "bloque"
    const val UNDO = "annuler"
    const val HINT = "indice"
    const val UI = "interface"
    const val VICTORY = "victoire"
    const val DEFEAT = "echec"
    const val CHEST = "coffre"

    fun fall(step: Int) = "chute_$step"

    fun star(i: Int) = "etoile_$i"

    val ALL: List<String> =
        (0 until FALL_STEPS).map(::fall) +
            listOf(MUSIC, PICK, UNSCREW, SCREW, SWING, BLOCKED, UNDO, HINT, UI, VICTORY, DEFEAT, CHEST) +
            (0..2).map(::star)
}

/** Sons et vibrations du jeu, selon les réglages du joueur. */
class GameFeedback(
    private val sounds: SoundPlayer,
    private val haptics: Haptics,
    private val settings: () -> GameSettings,
) : BoardFeedback {
    private val sfx: Float get() = settings().sfx.toFloat()
    private val hapticsOn: Boolean get() = settings().haptics

    override fun pick() {
        sounds.play(Sounds.PICK, sfx)
        if (hapticsOn) haptics.tick()
    }

    override fun unscrew() {
        sounds.play(Sounds.UNSCREW, sfx)
        if (hapticsOn) haptics.click()
    }

    override fun screw() {
        sounds.play(Sounds.SCREW, sfx)
        if (hapticsOn) haptics.click()
    }

    override fun swing() {
        sounds.play(Sounds.SWING, sfx)
        if (hapticsOn) haptics.tick()
    }

    /** Chaque planche qui tombe sonne un cran plus haut que la précédente. */
    override fun fall(step: Int) {
        sounds.play(Sounds.fall(step.coerceIn(0, Sounds.FALL_STEPS - 1)), sfx)
        if (hapticsOn) haptics.thud(FALL_THUD)
    }

    override fun blocked() {
        sounds.play(Sounds.BLOCKED, sfx)
        if (hapticsOn) haptics.thud(BLOCKED_THUD)
    }

    override fun undo() {
        sounds.play(Sounds.UNDO, sfx)
        if (hapticsOn) haptics.tick()
    }

    override fun hint() {
        sounds.play(Sounds.HINT, sfx)
        if (hapticsOn) haptics.tick()
    }

    override fun win() {
        sounds.play(Sounds.VICTORY, sfx)
        if (hapticsOn) haptics.success()
    }

    override fun lose() {
        sounds.play(Sounds.DEFEAT, sfx)
        if (hapticsOn) haptics.failure()
    }

    fun ui() {
        sounds.play(Sounds.UI, sfx)
        if (hapticsOn) haptics.tick()
    }

    fun star(i: Int) {
        sounds.play(Sounds.star(i.coerceIn(0, 2)), sfx)
        if (hapticsOn) haptics.click()
    }

    fun chest() {
        sounds.play(Sounds.CHEST, sfx)
        if (hapticsOn) haptics.success()
    }

    /** Musique d'ambiance (coupée si le volume est nul). */
    fun music() {
        val v = settings().music.toFloat()
        if (v <= 0f) sounds.stopLoop() else sounds.loop(Sounds.MUSIC, v)
    }

    fun suspend(background: Boolean) = sounds.suspendAll(background)

    private companion object {
        const val FALL_THUD = 0.5f
        const val BLOCKED_THUD = 0.8f
    }
}
