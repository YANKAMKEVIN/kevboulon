package dev.kevin.kevboulon.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

/** Thème du jeu : sable clair, encre brune, turquoise pour agir ; Material 3 pour les composants système. */
@Composable
fun GareTheme(content: @Composable () -> Unit) {
    val scheme =
        lightColorScheme(
            primary = GareColors.Action,
            onPrimary = GareColors.White,
            secondary = GareColors.Sun,
            onSecondary = GareColors.Ink,
            background = GareColors.Sand,
            onBackground = GareColors.Ink,
            surface = GareColors.Paper,
            onSurface = GareColors.Ink,
            surfaceVariant = GareColors.SandDeep,
            onSurfaceVariant = GareColors.InkSoft,
            outline = GareColors.SandLine,
            error = GareColors.Danger,
        )
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalGareTypography provides gareTypography(), content = content)
    }
}

/** Accès court aux styles du jeu : `GareTheme.type.title`. */
object GareTheme {
    val type: GareTypography
        @Composable @ReadOnlyComposable
        get() = LocalGareTypography.current
}
