package dev.kevin.kit.ui.i18n

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import dev.kevin.kit.i18n.AppLanguage

/**
 * Liste des langues des réglages : « langue de l'appareil » puis chaque langue écrite dans sa propre
 * écriture. Un toucher change la langue tout de suite. Rien ne s'affiche hors du jeu complet
 * (aucune [LocalLanguagePreference]).
 */
@Composable
fun LanguageChoices(
    deviceLabel: String,
    style: TextStyle,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val preference = LocalLanguagePreference.current ?: return
    val selected by preference.selected.collectAsState()
    Column(modifier.selectableGroup().testTag("langues"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        LanguageRow(deviceLabel, style, selected == null, accent, "langue-appareil") { preference.select(null) }
        AppLanguage.entries.forEach { language ->
            val shown = if (language.usesLatinScript) style else style.copy(fontFamily = FontFamily.Default)
            LanguageRow(language.nativeName, shown, selected == language, accent, "langue-${language.code}") {
                preference.select(language)
            }
        }
    }
}

@Composable
private fun LanguageRow(
    label: String,
    style: TextStyle,
    isSelected: Boolean,
    accent: Color,
    tag: String,
    onSelect: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(isSelected, role = Role.RadioButton, onClick = onSelect)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Canvas(Modifier.size(22.dp)) {
            val r = size.minDimension / 2
            drawCircle(accent, radius = r - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
            if (isSelected) drawCircle(accent, radius = r * 0.5f, center = Offset(size.width / 2, size.height / 2))
        }
        BasicText(label, style = style, modifier = Modifier.weight(1f))
    }
}
