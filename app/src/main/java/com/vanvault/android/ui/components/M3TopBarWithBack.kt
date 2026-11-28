package com.vanvault.android.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.vanvault.android.ui.i18n.LocalAppStrings
import com.vanvault.android.ui.theme.Dimens

/**
 * TopBar reutilizable con botón back — coincide con todos los SVGs del proyecto.
 *
 * Implementa M3 TopAppBar con:
 *  - windowInsets para Edge-to-Edge correcto
 *  - contentColor del colorScheme
 *  - Botón back con tamaño mínimo 48dp (WCAG 2.5.8)
 *
 * Cumple auditoría:
 *  - Item 02: padding consistente
 *  - Item 09: navegación predecible
 *  - Item 15: touch target 48dp
 *  - Item 20: orden de foco natural
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun M3TopBarWithBack(
    title: String,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val strings = LocalAppStrings.current
    TopAppBar(
        modifier = modifier,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
        },
        navigationIcon = {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier.size(Dimens.MinTouchTarget) // WCAG: 48dp touch target
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = strings.back
                )
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground,
            navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
            actionIconContentColor = MaterialTheme.colorScheme.onBackground
        )
    )
}