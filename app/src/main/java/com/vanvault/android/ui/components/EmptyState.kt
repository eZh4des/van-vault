package com.vanvault.android.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vanvault.android.ui.theme.Dimens

/**
 * Estado vacío reutilizable para cualquier lista/vista de la app.
 *
 * Cumple auditoría Items 02, 12, 15, 17, 18.
 *
 * @param scrollable Si es `true`, ocupa todo el viewport y agrega scroll vertical propio
 *   (para pantallas donde `EmptyState` es hijo directo de un contenedor sin scroll).
 *   Por defecto es `false` para evitar anidar `verticalScroll` dentro de `ScrollableColumn`
 *   o `LazyColumn`, lo que en Compose lanza `IllegalStateException` por altura infinita.
 */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    scrollable: Boolean = false
) {
    val containerModifier = if (scrollable) {
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Dimens.SectionGap)
    } else {
        modifier
            .fillMaxWidth()
            .padding(Dimens.SectionGap)
    }

    Column(
        modifier = containerModifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.size(96.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(Dimens.MinTouchTarget)
                )
            }
        }
        Spacer(Modifier.height(Dimens.SectionGap))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(Dimens.ItemGap))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(Dimens.SectionGap))
            Button(
                onClick = onAction,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.heightIn(min = Dimens.MinTouchTarget)
            ) {
                Text(actionLabel)
            }
        }
    }
}
