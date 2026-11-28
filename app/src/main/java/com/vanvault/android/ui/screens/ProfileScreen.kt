package com.vanvault.android.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vanvault.android.domain.model.UserRole
import com.vanvault.android.ui.components.ConfirmActionDialog
import com.vanvault.android.ui.components.NavItem
import com.vanvault.android.ui.components.ScrollableColumn
import com.vanvault.android.ui.components.VanVaultBottomNavBar
import com.vanvault.android.ui.i18n.EnglishStrings
import com.vanvault.android.ui.i18n.LocalAppStrings
import com.vanvault.android.ui.theme.Dimens
import com.vanvault.android.ui.util.A11y.merged
import com.vanvault.android.ui.util.minTouchTarget
import com.vanvault.android.ui.viewmodel.ProfileViewModel

/**
 * Pantalla de Ajustes y Perfil.
 *
 * Estructura visual:
 *  - TopAppBar con botón de cierre de sesión (solo icono en esquina superior derecha)
 *  - Grupo 1 (4 tarjetas en cuadrícula 2x2 responsiva): Tu cuenta, Apariencia, Notificaciones, Idioma
 *  - Tarjeta de Ayuda (soporte y preguntas frecuentes)
 *  - Grupo 2 (solo ADMIN): Gestión de usuarios y (solo Super Admin) Transferir permisos
 *
 * Cumple auditoría Items 01-20 (grid 8dp, color roles M3, touch targets >= 48dp,
 * TalkBack merged semantics, reflujo al 200%, ConfirmActionDialog).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    onNavigate: (NavItem) -> Unit,
    onAccountClick: () -> Unit,
    onLogoutClick: () -> Unit,
    onAppearanceClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onLanguageClick: () -> Unit,
    onHelpClick: () -> Unit,
    onUserManagementClick: () -> Unit = {},
    onTransferSuperAdminClick: () -> Unit = {},
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val isEnglish = strings == EnglishStrings
    var showLogoutDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.loggedOut) {
        if (state.loggedOut) {
            onLogoutClick()
            viewModel.onLogoutHandled()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = strings.settingsTitle,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.headlineSmall
                    )
                },
                actions = {
                    IconButton(
                        onClick = { showLogoutDialog = true },
                        modifier = Modifier.size(Dimens.MinTouchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Logout,
                            contentDescription = strings.logout,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(Dimens.IconSize)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    actionIconContentColor = MaterialTheme.colorScheme.error
                )
            )
        },
        bottomBar = {
            VanVaultBottomNavBar(
                currentRoute = NavItem.PROFILE,
                onNavigate = onNavigate,
                userRole = state.userRole
            )
        }
    ) { innerPadding ->
        val fontScale = LocalDensity.current.fontScale

        ScrollableColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                horizontal = Dimens.HorizontalPadding,
                vertical = Dimens.ItemGap
            ),
            verticalArrangement = Arrangement.spacedBy(Dimens.SectionGap)
        ) {
            // === Grupo 1: Cuenta y preferencias (4 tarjetas agrupadas en 2x2 responsivo) ===
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
            ) {
                SettingsSectionLabel(
                    title = if (isEnglish) "Account & preferences" else "Cuenta y preferencias"
                )

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val useTwoColumns = maxWidth >= 300.dp && fontScale < 1.5f
                    val tileWidth: Dp? = if (useTwoColumns) {
                        (maxWidth - Dimens.CardGap - 1.dp) / 2
                    } else {
                        null
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap),
                        verticalArrangement = Arrangement.spacedBy(Dimens.CardGap),
                        maxItemsInEachRow = if (useTwoColumns) 2 else 1
                    ) {
                        SettingsGridCard(
                            icon = Icons.Outlined.Person,
                            title = strings.myAccount,
                            iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            iconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            onClick = onAccountClick,
                            modifier = tileWidth?.let { Modifier.width(it) } ?: Modifier.fillMaxWidth()
                        )
                        SettingsGridCard(
                            icon = Icons.Outlined.Palette,
                            title = strings.appearance,
                            iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            iconContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            onClick = onAppearanceClick,
                            modifier = tileWidth?.let { Modifier.width(it) } ?: Modifier.fillMaxWidth()
                        )
                        SettingsGridCard(
                            icon = Icons.Outlined.Notifications,
                            title = strings.notifications,
                            iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            iconContentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            onClick = onNotificationsClick,
                            modifier = tileWidth?.let { Modifier.width(it) } ?: Modifier.fillMaxWidth()
                        )
                        SettingsGridCard(
                            icon = Icons.Outlined.Language,
                            title = strings.language,
                            iconContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            iconContentColor = MaterialTheme.colorScheme.onSurface,
                            onClick = onLanguageClick,
                            modifier = tileWidth?.let { Modifier.width(it) } ?: Modifier.fillMaxWidth()
                        )
                    }
                }

                // Tarjeta de Ayuda agrupada con las preferencias generales
                SettingsRowCard(
                    icon = Icons.AutoMirrored.Outlined.HelpOutline,
                    title = strings.help,
                    subtitle = strings.faqTitle,
                    iconContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    iconContentColor = MaterialTheme.colorScheme.primary,
                    onClick = onHelpClick
                )
            }

            // === Grupo 2: Administración (solo visible para ADMIN) ===
            if (state.userRole == UserRole.ADMIN) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
                ) {
                    SettingsSectionLabel(
                        title = if (isEnglish) "Administration" else "Administración"
                    )

                    if (state.isSuperAdmin) {
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val useTwoColumns = maxWidth >= 300.dp && fontScale < 1.5f
                            val tileWidth: Dp? = if (useTwoColumns) {
                                (maxWidth - Dimens.CardGap - 1.dp) / 2
                            } else {
                                null
                            }

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap),
                                verticalArrangement = Arrangement.spacedBy(Dimens.CardGap),
                                maxItemsInEachRow = if (useTwoColumns) 2 else 1
                            ) {
                                SettingsGridCard(
                                    icon = Icons.Outlined.ManageAccounts,
                                    title = strings.userManagement,
                                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    iconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    onClick = onUserManagementClick,
                                    modifier = tileWidth?.let { Modifier.width(it) } ?: Modifier.fillMaxWidth()
                                )
                                SettingsGridCard(
                                    icon = Icons.Outlined.AdminPanelSettings,
                                    title = strings.transferPermissions,
                                    iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    iconContentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                    onClick = onTransferSuperAdminClick,
                                    modifier = tileWidth?.let { Modifier.width(it) } ?: Modifier.fillMaxWidth()
                                )
                            }
                        }
                    } else {
                        SettingsRowCard(
                            icon = Icons.Outlined.ManageAccounts,
                            title = strings.userManagement,
                            subtitle = strings.usersDashboardTitle,
                            iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            iconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            onClick = onUserManagementClick
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(Dimens.ItemGap))
        }
    }

    if (showLogoutDialog) {
        ConfirmActionDialog(
            showDialog = true,
            title = strings.logoutConfirmTitle,
            message = strings.logoutConfirmMessage,
            itemName = null,
            confirmLabel = strings.logout,
            dismissLabel = strings.cancel,
            icon = Icons.AutoMirrored.Outlined.Logout,
            isDestructive = true,
            onConfirm = {
                viewModel.onLogout()
                showLogoutDialog = false
            },
            onDismiss = { showLogoutDialog = false }
        )
    }
}

@Composable
private fun SettingsSectionLabel(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = Dimens.MicroGap)
    )
}

@Composable
private fun SettingsGridCard(
    icon: ImageVector,
    title: String,
    iconContainerColor: Color,
    iconContentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier
            .minTouchTarget()
            .heightIn(min = 112.dp)
            .merged(description = title, role = Role.Button),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = iconContainerColor,
                    modifier = Modifier.size(Dimens.AvatarMedium)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconContentColor,
                            modifier = Modifier.size(Dimens.IconSize)
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(Dimens.IconSize)
                )
            }

            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun SettingsRowCard(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    iconContainerColor: Color,
    iconContentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mergedDesc = if (subtitle != null) "$title. $subtitle" else title
    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .minTouchTarget()
            .merged(description = mergedDesc, role = Role.Button),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = iconContainerColor,
                modifier = Modifier.size(Dimens.AvatarMedium)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconContentColor,
                        modifier = Modifier.size(Dimens.IconSize)
                    )
                }
            }
            Spacer(modifier = Modifier.width(Dimens.FieldGap))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.width(Dimens.ItemGap))
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(Dimens.IconSize)
            )
        }
    }
}
