package dev.kevin.kit.ui.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

/** Langue de l'appareil, notée avant le premier choix manuel (qui change `Locale.getDefault()`). */
private val deviceLocale: Locale by lazy { Locale.getDefault() }

internal actual fun applyPlatformLocale(code: String?) {
    val device = deviceLocale // noter la langue de l'appareil avant de la changer
    val wanted = code?.let { Locale.forLanguageTag(it) } ?: device
    if (Locale.getDefault() != wanted) Locale.setDefault(wanted)
}

internal actual fun deviceLanguageTag(): String? = deviceLocale.toLanguageTag()

@Composable
@Suppress("DEPRECATION")
internal actual fun platformLocaleValues(code: String?): Array<ProvidedValue<*>> {
    val configuration = LocalConfiguration.current
    val wanted = code?.let { Locale.forLanguageTag(it) } ?: deviceLocale
    if (configuration.locales[0] != wanted) {
        configuration.setLocale(wanted)
        configuration.setLayoutDirection(wanted)
        val resources = LocalContext.current.resources
        resources.updateConfiguration(configuration, resources.displayMetrics)
    }
    return arrayOf(LocalConfiguration provides configuration)
}
