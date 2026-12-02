package dev.kevin.kit.i18n

import dev.kevin.kit.save.KeyValueStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Langue choisie à la main dans les réglages, gardée à part de la partie : effacer sa progression
 * ne change pas la langue. `null` : suivre la langue de l'appareil.
 *
 * Valeur enregistrée : le code de la langue (`"ar"`). Une valeur inconnue (version future, fichier abîmé)
 * est ignorée et l'on revient à la langue de l'appareil.
 */
class LanguagePreference(
    private val store: KeyValueStore,
) {
    private val choice = MutableStateFlow(read())

    /** Choix du joueur, ou null pour suivre l'appareil. */
    val selected: StateFlow<AppLanguage?> = choice.asStateFlow()

    fun select(language: AppLanguage?) {
        if (language == null) store.remove(KEY) else store.write(KEY, language.code)
        choice.value = language
    }

    private fun read(): AppLanguage? = store.read(KEY)?.let { code -> AppLanguage.entries.firstOrNull { it.code == code } }

    companion object {
        const val KEY = "langue"
    }
}
