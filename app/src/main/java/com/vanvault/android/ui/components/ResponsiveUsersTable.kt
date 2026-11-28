package com.vanvault.android.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vanvault.android.domain.model.AdminUser
import com.vanvault.android.domain.model.UserRole
import com.vanvault.android.ui.i18n.AppStrings
import com.vanvault.android.ui.i18n.EnglishStrings
import com.vanvault.android.ui.i18n.LocalAppStrings
import com.vanvault.android.ui.theme.Dimens
import com.vanvault.android.ui.theme.successColor
import com.vanvault.android.ui.util.A11y.merged

/**
 * Tabla responsive de usuarios con distinción visual y semántica de los 3 roles
 * ([UserRole.ADMIN], [UserRole.TECHNICIAN], [UserRole.CLIENT]).
 *
 * **Adaptabilidad** (Item 02 — múltiples factores de forma):
 *  - Compact (`< 480.dp`): tarjeta apilada con avatar, correo, badge de rol y estado activo
 *  - Medium (`480.dp..720.dp`): filas con 3 columnas (usuario, correo, rol)
 *  - Expanded (`>= 720.dp`): filas con `FlowRow` de 4 columnas (usuario, correo, rol, estado)
 *
 * **Accesibilidad**:
 *  - Cada fila mide >= 64.dp (WCAG 2.5.8) y agrupa sus metadatos con [merged] (Item 17)
 *  - Independencia del color (Item 19): rol y estado activo siempre combinan color + ícono + texto
 */
@Composable
fun ResponsiveUsersTable(
    users: List<AdminUser>,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val isEnglish = strings == EnglishStrings

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        when {
            maxWidth < 480.dp -> CompactUsersList(users, strings, isEnglish)
            maxWidth < 720.dp -> MediumUsersTable(users, strings, isEnglish)
            else -> ExpandedUsersTable(users, strings, isEnglish)
        }
    }
}

@Composable
private fun CompactUsersList(
    users: List<AdminUser>,
    strings: AppStrings,
    isEnglish: Boolean
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = Dimens.ItemGap),
        verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
    ) {
        items(items = users, key = { it.id }) { user ->
            CompactUserRow(user, strings, isEnglish)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CompactUserRow(
    user: AdminUser,
    strings: AppStrings,
    isEnglish: Boolean
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .merged(
                description = userCardDescription(user, strings, isEnglish),
                role = null
            ),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(Dimens.CardGap),
            verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
            ) {
                UserAvatar(
                    initials = user.initials,
                    role = user.role,
                    size = Dimens.AvatarMedium
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user.fullName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = user.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // FlowRow para evitar recorte al 200% de tamaño de fuente (Item 18)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
            ) {
                RoleBadge(role = user.role, strings = strings, compact = true)
                ActiveIndicator(isActive = user.isActive, isEnglish = isEnglish)
            }
        }
    }
}

@Composable
private fun MediumUsersTable(
    users: List<AdminUser>,
    strings: AppStrings,
    isEnglish: Boolean
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.HorizontalPadding, vertical = Dimens.CardGap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TableHeaderCell(
                    text = if (isEnglish) "User" else "Usuario",
                    modifier = Modifier.weight(2f)
                )
                TableHeaderCell(
                    text = strings.emailLabel,
                    modifier = Modifier.weight(2f)
                )
                TableHeaderCell(
                    text = strings.occupationLabel,
                    modifier = Modifier.weight(1.2f),
                    textAlign = TextAlign.End
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = Dimens.MicroGap)
        ) {
            items(items = users, key = { it.id }) { user ->
                MediumUserRow(user, strings, isEnglish)
            }
        }
    }
}

@Composable
private fun MediumUserRow(
    user: AdminUser,
    strings: AppStrings,
    isEnglish: Boolean
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .merged(
                description = userCardDescription(user, strings, isEnglish),
                role = null
            ),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.HorizontalPadding, vertical = Dimens.CardGap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(2f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
                ) {
                    UserAvatar(
                        initials = user.initials,
                        role = user.role,
                        size = Dimens.AvatarMedium
                    )
                    Text(
                        text = user.fullName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = user.email,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(2f)
                )
                Row(
                    modifier = Modifier.weight(1.2f),
                    horizontalArrangement = Arrangement.End
                ) {
                    RoleBadge(role = user.role, strings = strings)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        }
    }
}

@Composable
private fun ExpandedUsersTable(
    users: List<AdminUser>,
    strings: AppStrings,
    isEnglish: Boolean
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.CardGap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TableHeaderCell(
                    text = strings.fullNameLabel,
                    modifier = Modifier.weight(2.4f)
                )
                TableHeaderCell(
                    text = strings.emailLabel,
                    modifier = Modifier.weight(2.2f)
                )
                TableHeaderCell(
                    text = strings.occupationLabel,
                    modifier = Modifier.weight(1.2f)
                )
                TableHeaderCell(
                    text = if (isEnglish) "Status" else "Estado",
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.End
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = Dimens.MicroGap)
        ) {
            items(items = users, key = { it.id }) { user ->
                ExpandedUserRow(user, strings, isEnglish)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpandedUserRow(
    user: AdminUser,
    strings: AppStrings,
    isEnglish: Boolean
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .merged(
                description = userCardDescription(user, strings, isEnglish),
                role = null
            ),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column {
            // FlowRow: al 200% de fuente las celdas fluyen en múltiples líneas (WCAG 1.4.10)
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.CardGap),
                verticalArrangement = Arrangement.spacedBy(Dimens.CardGap),
                maxItemsInEachRow = 4
            ) {
                Row(
                    modifier = Modifier.weight(2.4f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
                ) {
                    UserAvatar(
                        initials = user.initials,
                        role = user.role,
                        size = Dimens.AvatarMedium
                    )
                    Column {
                        Text(
                            text = user.fullName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "@" + user.email.substringBefore("@"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = user.email,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(2.2f)
                )
                Box(modifier = Modifier.weight(1.2f)) {
                    RoleBadge(role = user.role, strings = strings)
                }
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    ActiveIndicator(isActive = user.isActive, isEnglish = isEnglish)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        }
    }
}

@Composable
private fun TableHeaderCell(
    text: String,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Start
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = textAlign,
        modifier = modifier
    )
}

@Composable
private fun UserAvatar(
    initials: String,
    role: UserRole,
    size: Dp = Dimens.AvatarMedium
) {
    val style = roleVisualStyle(role)
    Box(modifier = Modifier.size(size)) {
        Surface(
            shape = CircleShape,
            color = style.containerColor,
            modifier = Modifier.fillMaxSize()
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = style.contentColor
                )
            }
        }
        // Distintivo de ícono semántico de rol en esquina inferior (Item 19)
        Surface(
            shape = CircleShape,
            color = style.accentColor,
            contentColor = style.onAccentColor,
            modifier = Modifier
                .size(18.dp)
                .align(Alignment.BottomEnd)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = style.icon,
                    contentDescription = null,
                    tint = style.onAccentColor,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

@Composable
private fun RoleBadge(
    role: UserRole,
    strings: AppStrings,
    compact: Boolean = false
) {
    val style = roleVisualStyle(role)
    val label = when (role) {
        UserRole.ADMIN -> if (compact) role.shortLabel else strings.roleAdmin
        UserRole.TECHNICIAN -> strings.roleTechnician
        UserRole.CLIENT -> strings.roleClient
    }

    Surface(
        shape = MaterialTheme.shapes.small,
        color = style.containerColor,
        contentColor = style.contentColor
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) Dimens.ItemGap else Dimens.CardGap,
                vertical = Dimens.MicroGap
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
        ) {
            Icon(
                imageVector = style.icon,
                contentDescription = null,
                tint = style.contentColor,
                modifier = Modifier.size(if (compact) 14.dp else 16.dp)
            )
            Text(
                text = label,
                style = if (compact) {
                    MaterialTheme.typography.labelSmall
                } else {
                    MaterialTheme.typography.labelMedium
                },
                fontWeight = if (role == UserRole.ADMIN) FontWeight.Bold else FontWeight.Medium,
                color = style.contentColor
            )
        }
    }
}

@Composable
private fun ActiveIndicator(
    isActive: Boolean,
    isEnglish: Boolean
) {
    val icon = if (isActive) Icons.Filled.CheckCircle else Icons.Filled.Cancel
    val tint = if (isActive) MaterialTheme.successColor else MaterialTheme.colorScheme.error
    val label = when {
        isActive && isEnglish -> "Active"
        isActive -> "Activo"
        isEnglish -> "Inactive"
        else -> "Inactivo"
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = tint
        )
    }
}

private data class RoleVisualStyle(
    val icon: ImageVector,
    val containerColor: Color,
    val contentColor: Color,
    val accentColor: Color,
    val onAccentColor: Color
)

@Composable
private fun roleVisualStyle(role: UserRole): RoleVisualStyle = when (role) {
    UserRole.ADMIN -> RoleVisualStyle(
        icon = Icons.Filled.AdminPanelSettings,
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        accentColor = MaterialTheme.colorScheme.primary,
        onAccentColor = MaterialTheme.colorScheme.onPrimary
    )
    UserRole.TECHNICIAN -> RoleVisualStyle(
        icon = Icons.Filled.Build,
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        accentColor = MaterialTheme.colorScheme.secondary,
        onAccentColor = MaterialTheme.colorScheme.onSecondary
    )
    UserRole.CLIENT -> RoleVisualStyle(
        icon = Icons.Filled.Person,
        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        accentColor = MaterialTheme.colorScheme.tertiary,
        onAccentColor = MaterialTheme.colorScheme.onTertiary
    )
}

private fun userCardDescription(
    user: AdminUser,
    strings: AppStrings,
    isEnglish: Boolean
): String {
    val roleLabel = when (user.role) {
        UserRole.ADMIN -> strings.roleAdmin
        UserRole.TECHNICIAN -> strings.roleTechnician
        UserRole.CLIENT -> strings.roleClient
    }
    val statusLabel = when {
        user.isActive && isEnglish -> "Active"
        user.isActive -> "Activo"
        isEnglish -> "Inactive"
        else -> "Inactivo"
    }
    return "${user.fullName}, ${user.email}, $roleLabel, $statusLabel"
}
