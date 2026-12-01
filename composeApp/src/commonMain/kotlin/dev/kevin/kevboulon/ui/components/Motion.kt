package dev.kevin.kevboulon.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf

/** Faux pendant les parcours automatisés : aucune animation sans fin, l'écran est au repos tout de suite. */
val LocalAnimated = staticCompositionLocalOf { true }

/**
 * Battement sans fin entre 0 et 1 (aller-retour), pour attirer l'œil sur ce qu'il faut toucher.
 * Reste à [rest] quand il est inactif ou que les animations sont coupées.
 */
@Composable
fun pulse(
    active: Boolean,
    periodMs: Int = PULSE_MS,
    rest: Float = 0f,
): State<Float> {
    if (!active || !LocalAnimated.current) return remember(rest) { mutableFloatStateOf(rest) }
    return rememberInfiniteTransition(label = "battement").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(periodMs, easing = LinearEasing), RepeatMode.Reverse),
        label = "battement",
    )
}

private const val PULSE_MS = 700
