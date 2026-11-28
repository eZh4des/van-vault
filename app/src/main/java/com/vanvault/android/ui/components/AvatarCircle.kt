package com.vanvault.android.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.vanvault.android.ui.theme.Dimens

/**
 * Avatar circular con iniciales — reutilizable.
 *
 * Inspirado en el SVG `screen-settings.svg` (avatar 80dp #FEE2E2).
 *
 * Cumple:
 *  - Item 02: Usa [Dimens.AvatarLarge] por defecto
 *  - Item 03: Tipografía basada exclusivamente en [MaterialTheme.typography] (cero `.sp` hardcodeado)
 *  - Item 16: Alto contraste por defecto (`onPrimaryContainer` sobre `primaryContainer`)
 *  - Item 17: `semantics(mergeDescendants = true)` con `contentDescription` para TalkBack
 *  - WCAG 2.5.8: si el contenedor es focuseable, target >= 48dp
 *
 * @param textStyle Estilo tipográfico explícito de [MaterialTheme.typography]. Si es `null`,
 *   se resuelve automáticamente a partir de [fontSizeSp] manteniendo compatibilidad con llamadores existentes.
 */
@Composable
fun AvatarCircle(
    initials: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = Dimens.AvatarLarge,
    backgroundColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    fontSizeSp: Int = 32,
    textStyle: TextStyle? = null
) {
    val resolvedTextStyle = textStyle ?: when {
        fontSizeSp >= 26 -> MaterialTheme.typography.headlineMedium
        fontSizeSp >= 20 -> MaterialTheme.typography.headlineSmall
        fontSizeSp >= 16 -> MaterialTheme.typography.titleMedium
        else -> MaterialTheme.typography.titleSmall
    }

    Surface(
        shape = CircleShape,
        color = backgroundColor,
        contentColor = contentColor,
        modifier = modifier
            .size(size)
            .semantics(mergeDescendants = true) {
                contentDescription?.let { this.contentDescription = it }
            }
    ) {
        Box(
            modifier = Modifier.size(size),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initials,
                style = resolvedTextStyle,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}
