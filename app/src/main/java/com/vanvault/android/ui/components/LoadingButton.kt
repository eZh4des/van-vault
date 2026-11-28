package com.vanvault.android.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.vanvault.android.ui.i18n.LocalAppStrings
import com.vanvault.android.ui.theme.Dimens

/**
 * Botón M3 con estado de carga integrado.
 *
 * - Retroalimentación visual inmediata: el texto se reemplaza por un spinner + [loadingText].
 * - Altura mínima de [Dimens.ButtonHeight] (`56.dp`) con `heightIn` para crecer sin recortes al 200% de fuente.
 * - Forma predeterminada `MaterialTheme.shapes.medium` (`12.dp`).
 * - Estados diferenciados (`enabled` / `disabled` / `loading`) con contraste AA.
 * - Anuncio semántico en TalkBack mediante `stateDescription` durante la carga.
 *
 * Cumple auditoría:
 *  - Item 02: Retícula 8dp (`Dimens.ButtonHeight`, `Dimens.ItemGap`, `shapes.medium`)
 *  - Item 05: Estados visuales diferenciados (`enabled` / `disabled` / `loading`)
 *  - Item 11: Retroalimentación de carga en operaciones asíncronas
 *  - Item 15: Objetivo táctil >= 48dp (`56.dp` min)
 *  - Item 17: Anuncio TalkBack del estado de carga
 *  - Item 18: Escalado de fuente al 200% sin recortar texto (`heightIn`)
 */
@Composable
fun LoadingButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    enabled: Boolean = true,
    loadingText: String = LocalAppStrings.current.loading,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    shape: Shape = MaterialTheme.shapes.medium
) {
    val strings = LocalAppStrings.current
    val isEnabled = enabled && !isLoading

    Button(
        onClick = onClick,
        enabled = isEnabled,
        shape = shape,
        modifier = modifier
            .heightIn(min = Dimens.ButtonHeight)
            .semantics {
                if (isLoading) {
                    stateDescription = strings.loading
                }
            },
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = if (isLoading) {
                containerColor.copy(alpha = 0.85f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerHighest
            },
            disabledContentColor = if (isLoading) {
                contentColor
            } else {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            }
        )
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = contentColor,
                strokeWidth = 2.dp
            )
            Spacer(Modifier.width(Dimens.ItemGap))
            Text(
                text = loadingText,
                style = MaterialTheme.typography.labelLarge
            )
        } else {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}
