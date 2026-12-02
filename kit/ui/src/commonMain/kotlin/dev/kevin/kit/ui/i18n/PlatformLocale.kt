package dev.kevin.kit.ui.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue

/**
 * Applique une langue au système de la plateforme, pour que les ressources Compose (`values-xx`)
 * la suivent ; `null` rend la langue de l'appareil. Sans effet si rien ne change.
 */
internal expect fun applyPlatformLocale(code: String?)

/** Langue de l'appareil, hors choix manuel dans le jeu (`fr-FR`, `pt_BR`…). */
internal expect fun deviceLanguageTag(): String?

/** Valeurs de composition à fournir pour que la plateforme relise la langue (configuration Android). */
@Composable
internal expect fun platformLocaleValues(code: String?): Array<ProvidedValue<*>>
