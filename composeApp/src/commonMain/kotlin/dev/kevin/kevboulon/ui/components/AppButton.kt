package dev.kevin.kevboulon.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import dev.kevin.kevboulon.ui.theme.AtelierColors
import dev.kevin.kevboulon.ui.theme.AtelierTheme
import dev.kevin.kevboulon.ui.theme.Dimens
import dev.kevin.kevboulon.ui.theme.Spacing

/** Les trois rangs de bouton : l'action (turquoise, une seule par écran), le secondaire, le discret. */
enum class ButtonStyle { PRIMARY, SECONDARY, GHOST }

/**
 * Bouton en pilule « bonbon » : une lèvre plus sombre dessous donne le relief, il s'enfonce sous le doigt,
 * joue le son d'interface et un effleurement haptique. Le texte du bouton d'action est blanc à contour sombre.
 */
@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ButtonStyle = ButtonStyle.SECONDARY,
    enabled: Boolean = true,
    small: Boolean = false,
) {
    val feedback = LocalUiFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) PRESSED_SCALE else 1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
    val lip =
        when (style) {
            ButtonStyle.PRIMARY -> AtelierColors.ActionDeep
            ButtonStyle.SECONDARY -> AtelierColors.SandLine
            ButtonStyle.GHOST -> Color.Transparent
        }
    val face =
        when (style) {
            ButtonStyle.PRIMARY -> Brush.verticalGradient(listOf(AtelierColors.ActionLight, AtelierColors.Action))
            ButtonStyle.SECONDARY -> Brush.verticalGradient(listOf(AtelierColors.Paper, AtelierColors.Paper))
            ButtonStyle.GHOST -> Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
        }
    val height = if (small) Dimens.buttonHeightSmall else Dimens.buttonHeight
    Box(
        modifier =
            modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }.alpha(if (enabled) 1f else DISABLED_ALPHA)
                .clip(CircleShape)
                .background(lip)
                .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button) {
                    feedback()
                    onClick()
                }.padding(bottom = if (style == ButtonStyle.GHOST) Spacing.xxs else Dimens.buttonLip)
                .clip(CircleShape)
                .background(face)
                .then(if (style == ButtonStyle.SECONDARY) Modifier.border(Dimens.border, AtelierColors.SandLine, CircleShape) else Modifier)
                .defaultMinSize(minHeight = height - Dimens.buttonLip)
                .padding(horizontal = Spacing.xl, vertical = Spacing.s),
        contentAlignment = Alignment.Center,
    ) {
        if (style == ButtonStyle.PRIMARY) {
            OutlinedText(text, AtelierTheme.type.button, AtelierColors.ActionDeep, maxLines = 1)
        } else {
            Text(
                text,
                style = AtelierTheme.type.button.copy(color = if (style == ButtonStyle.GHOST) AtelierColors.InkSoft else AtelierColors.Ink),
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

private const val PRESSED_SCALE = 0.95f
private const val DISABLED_ALPHA = 0.45f
