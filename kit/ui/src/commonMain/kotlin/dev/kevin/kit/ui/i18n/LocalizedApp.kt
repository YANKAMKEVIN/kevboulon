package dev.kevin.kit.ui.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.LayoutDirection
import dev.kevin.kit.i18n.AppLanguage
import dev.kevin.kit.i18n.LanguagePreference

/** Langue affichée en ce moment (choix du joueur, sinon appareil, sinon français). */
val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.DEFAULT }

/** Préférence de langue, pour l'écran des réglages ; absente dans les tests d'un écran isolé. */
val LocalLanguagePreference = staticCompositionLocalOf<LanguagePreference?> { null }

/**
 * Enveloppe tout le jeu : fixe la langue des ressources, le sens de lecture (miroir pour l'arabe et
 * l'ourdou) et recompose l'arbre quand le joueur change de langue, sans perdre la partie (l'état vit
 * dans les ViewModels et la navigation, hors composition).
 */
@Composable
fun LocalizedApp(
    preference: LanguagePreference,
    content: @Composable () -> Unit,
) {
    val choice by preference.selected.collectAsState()
    applyPlatformLocale(choice?.code)
    val language = AppLanguage.resolve(choice, deviceLanguageTag())
    CompositionLocalProvider(
        *platformLocaleValues(choice?.code),
        LocalAppLanguage provides language,
        LocalLanguagePreference provides preference,
        LocalLayoutDirection provides if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
    ) {
        key(language) { content() }
    }
}

/**
 * Police du jeu pour les langues en écriture latine ; police du système ailleurs (chinois, hindi,
 * bengali, arabe, ourdou, russe), qui couvre ces écritures sans alourdir l'appli de polices de plusieurs Mo.
 */
@Composable
fun scriptAware(family: FontFamily): FontFamily = if (LocalAppLanguage.current.usesLatinScript) family else FontFamily.Default
