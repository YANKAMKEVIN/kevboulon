package dev.kevin.kit.ui.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue
import platform.Foundation.NSLocale
import platform.Foundation.NSUserDefaults
import platform.Foundation.preferredLanguages

/** Clé iOS de la langue propre à l'appli (aussi réglable dans Réglages > l'appli > Langue). */
private const val APPLE_LANGUAGES = "AppleLanguages"

/** Dernier choix appliqué par le jeu : on ne touche pas à la clé si le joueur n'a rien choisi dans le jeu. */
private var applied: String? = null

internal actual fun applyPlatformLocale(code: String?) {
    val defaults = NSUserDefaults.standardUserDefaults
    when {
        code != null && code != applied -> defaults.setObject(listOf(code), APPLE_LANGUAGES)
        code == null && applied != null -> defaults.removeObjectForKey(APPLE_LANGUAGES)
    }
    applied = code
}

internal actual fun deviceLanguageTag(): String? = NSLocale.preferredLanguages.firstOrNull() as? String

@Composable
internal actual fun platformLocaleValues(code: String?): Array<ProvidedValue<*>> = emptyArray()
