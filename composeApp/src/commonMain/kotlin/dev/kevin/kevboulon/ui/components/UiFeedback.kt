package dev.kevin.kevboulon.ui.components

import androidx.compose.runtime.staticCompositionLocalOf

/** Son et vibration d'un bouton d'interface (fournis par l'appli, muets dans les aperçus). */
val LocalUiFeedback = staticCompositionLocalOf<() -> Unit> { {} }
