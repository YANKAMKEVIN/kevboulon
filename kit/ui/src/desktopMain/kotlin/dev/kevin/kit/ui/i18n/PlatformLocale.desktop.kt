package dev.kevin.kit.ui.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue
import java.util.Locale

/** Langue du système, notée avant le premier choix manuel (qui change `Locale.getDefault()`). */
private val deviceLocale: Locale by lazy { Locale.getDefault() }

internal actual fun applyPlatformLocale(code: String?) {
    val device = deviceLocale // noter la langue du système avant de la changer
    val wanted = code?.let { Locale.forLanguageTag(it) } ?: device
    if (Locale.getDefault() != wanted) Locale.setDefault(wanted)
}

internal actual fun deviceLanguageTag(): String? = deviceLocale.toLanguageTag()

@Composable
internal actual fun platformLocaleValues(code: String?): Array<ProvidedValue<*>> = emptyArray()
