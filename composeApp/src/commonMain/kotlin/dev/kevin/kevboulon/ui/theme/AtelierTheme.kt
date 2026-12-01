package dev.kevin.kevboulon.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

/** Thème du jeu : sable clair, encre brune, turquoise pour agir ; Material 3 pour les composants système. */
@Composable
fun AtelierTheme(content: @Composable () -> Unit) {
    val scheme =
        lightColorScheme(
            primary = AtelierColors.Action,
            onPrimary = AtelierColors.White,
            secondary = AtelierColors.Sun,
            onSecondary = AtelierColors.Ink,
            background = AtelierColors.Sand,
            onBackground = AtelierColors.Ink,
            surface = AtelierColors.Paper,
            onSurface = AtelierColors.Ink,
            surfaceVariant = AtelierColors.SandDeep,
            onSurfaceVariant = AtelierColors.InkSoft,
            outline = AtelierColors.SandLine,
            error = AtelierColors.Danger,
        )
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalAtelierTypography provides atelierTypography(), content = content)
    }
}

/** Accès court aux styles du jeu : `AtelierTheme.type.title`. */
object AtelierTheme {
    val type: AtelierTypography
        @Composable @ReadOnlyComposable
        get() = LocalAtelierTypography.current
}
