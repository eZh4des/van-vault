package com.vanvault.android.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PeopleOutline
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vanvault.android.domain.model.ColombianPhoneValidator
import com.vanvault.android.domain.model.UserProfile
import com.vanvault.android.domain.model.UserRole
import com.vanvault.android.ui.components.ConfirmActionDialog
import com.vanvault.android.ui.components.EmptyState
import com.vanvault.android.ui.components.M3TextField
import com.vanvault.android.ui.components.M3TopBarWithBack
import com.vanvault.android.ui.components.OfflineBanner
import com.vanvault.android.ui.components.SkeletonUserCard
import com.vanvault.android.ui.i18n.AppStrings
import com.vanvault.android.ui.i18n.EnglishStrings
import com.vanvault.android.ui.i18n.LocalAppStrings
import com.vanvault.android.ui.theme.Dimens
import com.vanvault.android.ui.theme.onWarningContainerColor
import com.vanvault.android.ui.theme.successColor
import com.vanvault.android.ui.theme.warningContainerColor
import com.vanvault.android.ui.util.A11y.merged
import com.vanvault.android.ui.util.rememberIsOnline
import com.vanvault.android.ui.viewmodel.UserManagementViewModel

/**
 * Pantalla CRUD de gestión de usuarios para Administradores (Feature 5).
 *
 * Funcionalidades:
 *  - Listar usuarios en tiempo real desde RTDB (`/users`)
 *  - Buscar por nombre, correo, teléfono o rol
 *  - Filtrar por rol mediante M3 `FilterChip` con íconos semánticos (`FlowRow`)
 *  - Crear usuario mediante FAB (`onCreateUserClick`)
 *  - Editar nombre, teléfono y rol en diálogo modal M3
 *  - Eliminar usuario mediante `ConfirmActionDialog` (bloqueando al Super Admin y cuenta propia)
 *
 * Cumple auditoría WCAG 2.2 AA & Material 3:
 *  - Items 02, 04, 05, 06, 10, 11, 12, 13, 15, 17, 18, 19.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UserManagementScreen(
    onBackClick: () -> Unit,
    onCreateUserClick: () -> Unit,
    onTransferSuperAdminClick: (() -> Unit)? = null,
    viewModel: UserManagementViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val isEnglish = strings == EnglishStrings
    val isOnline by rememberIsOnline()
    val focusManager = LocalFocusManager.current
    val snackbarHostState = remember { SnackbarHostState() }

    var userBeingEdited by remember { mutableStateOf<UserProfile?>(null) }
    var userPendingDelete by remember { mutableStateOf<UserProfile?>(null) }

    val currentUid = state.currentProfile?.uid
    val isInvolvedInTransfer = remember(state.pendingTransfer, currentUid) {
        val transfer = state.pendingTransfer ?: return@remember false
        currentUid != null && (transfer["fromUid"] == currentUid || transfer["toUid"] == currentUid)
    }

    LaunchedEffect(state.successMessage, state.errorMessage) {
        val message = state.successMessage ?: state.errorMessage
        if (message != null) {
            snackbarHostState.showSnackbar(
                message = message,
                withDismissAction = true,
                duration = SnackbarDuration.Short
            )
            viewModel.onClearMessages()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            M3TopBarWithBack(
                title = strings.userManagement,
                onBackClick = onBackClick,
                actions = {
                    if (onTransferSuperAdminClick != null &&
                        (state.isCurrentUserSuperAdmin || isInvolvedInTransfer)
                    ) {
                        IconButton(
                            onClick = onTransferSuperAdminClick,
                            modifier = Modifier.size(Dimens.MinTouchTarget)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SwapHoriz,
                                contentDescription = strings.transferSuperAdmin
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreateUserClick,
                icon = {
                    Icon(
                        imageVector = Icons.Filled.PersonAdd,
                        contentDescription = null
                    )
                },
                text = {
                    Text(
                        text = strings.createUser,
                        style = MaterialTheme.typography.labelLarge
                    )
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.heightIn(min = Dimens.ButtonHeight)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (state.isSubmitting) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = Dimens.HorizontalPadding,
                    end = Dimens.HorizontalPadding,
                    top = Dimens.ItemGap,
                    bottom = 96.dp
                ),
                verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
            ) {
                item(key = "offline_banner") {
                    OfflineBanner(isOnline = isOnline)
                }

                item(key = "search_bar") {
                    M3TextField(
                        value = state.searchQuery,
                        onValueChange = viewModel::onSearchQueryChange,
                        label = if (isEnglish) "Search by name, email or phone" else "Buscar por nombre, correo o teléfono",
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Search,
                        keyboardActions = KeyboardActions(
                            onSearch = { focusManager.clearFocus() }
                        ),
                        trailingIcon = {
                            if (state.searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { viewModel.onSearchQueryChange("") },
                                    modifier = Modifier.size(Dimens.MinTouchTarget)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = strings.close
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    )
                }

                item(key = "role_filters") {
                    // Filtros por rol con FlowRow (WCAG 1.4.10 Reflow al 200%)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                        verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                    ) {
                        RoleFilterChip(
                            label = strings.filterAll,
                            icon = Icons.Filled.People,
                            selected = state.selectedRoleFilter == null,
                            onClick = { viewModel.onRoleFilterChange(null) }
                        )
                        RoleFilterChip(
                            label = strings.roleAdmin,
                            icon = Icons.Filled.AdminPanelSettings,
                            selected = state.selectedRoleFilter == UserRole.ADMIN,
                            onClick = { viewModel.onRoleFilterChange(UserRole.ADMIN) }
                        )
                        RoleFilterChip(
                            label = strings.roleTechnician,
                            icon = Icons.Filled.Build,
                            selected = state.selectedRoleFilter == UserRole.TECHNICIAN,
                            onClick = { viewModel.onRoleFilterChange(UserRole.TECHNICIAN) }
                        )
                        RoleFilterChip(
                            label = strings.roleClient,
                            icon = Icons.Filled.Person,
                            selected = state.selectedRoleFilter == UserRole.CLIENT,
                            onClick = { viewModel.onRoleFilterChange(UserRole.CLIENT) }
                        )
                    }
                }

                when {
                    state.isLoading -> {
                        items(count = 5, key = { "skeleton_$it" }) {
                            SkeletonUserCard()
                        }
                    }

                    state.filteredUsers.isEmpty() -> {
                        item(key = "empty_state") {
                            val hasActiveFilters = state.searchQuery.isNotBlank() || state.selectedRoleFilter != null
                            if (hasActiveFilters) {
                                EmptyState(
                                    icon = Icons.Filled.SearchOff,
                                    title = strings.noResultsTitle,
                                    description = if (isEnglish) {
                                        "No users match the current search or role filter."
                                    } else {
                                        "Ningún usuario coincide con la búsqueda o el filtro de rol seleccionado."
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = Dimens.SectionGap),
                                    actionLabel = if (isEnglish) "Clear filters" else "Limpiar filtros",
                                    onAction = {
                                        viewModel.onSearchQueryChange("")
                                        viewModel.onRoleFilterChange(null)
                                    }
                                )
                            } else {
                                EmptyState(
                                    icon = Icons.Filled.PeopleOutline,
                                    title = if (isEnglish) "No users registered" else "No hay usuarios registrados",
                                    description = if (isEnglish) {
                                        "Create your first technician or administrator account to manage the team."
                                    } else {
                                        "Crea tu primer técnico o administrador para comenzar a gestionar el equipo."
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = Dimens.SectionGap),
                                    actionLabel = strings.createUser,
                                    onAction = onCreateUserClick
                                )
                            }
                        }
                    }

                    else -> {
                        item(key = "results_count") {
                            Text(
                                text = if (isEnglish) {
                                    "${state.filteredUsers.size} of ${state.users.size} users"
                                } else {
                                    "${state.filteredUsers.size} de ${state.users.size} usuarios"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        items(
                            items = state.filteredUsers,
                            key = { it.uid }
                        ) { user ->
                            val isSuperAdmin = state.isSuperAdmin(user.uid)
                            val isCurrentUser = user.uid == currentUid
                            UserManagementCard(
                                user = user,
                                isSuperAdmin = isSuperAdmin,
                                isCurrentUser = isCurrentUser,
                                isSubmitting = state.isSubmitting,
                                strings = strings,
                                isEnglish = isEnglish,
                                onEditClick = { userBeingEdited = user },
                                onDeleteClick = { userPendingDelete = user }
                            )
                        }
                    }
                }
            }
        }
    }

    // Modal de edición de usuario
    val editingUser = userBeingEdited
    if (editingUser != null) {
        EditUserDialog(
            user = editingUser,
            isSuperAdmin = state.isSuperAdmin(editingUser.uid),
            isSubmitting = state.isSubmitting,
            strings = strings,
            isEnglish = isEnglish,
            onDismiss = { userBeingEdited = null },
            onSave = { name, phone, role ->
                viewModel.onUpdateUser(
                    uid = editingUser.uid,
                    name = name,
                    phone = phone,
                    role = role
                )
                userBeingEdited = null
            }
        )
    }

    // Confirmación destructiva de eliminación (Item 13)
    val deletingUser = userPendingDelete
    if (deletingUser != null) {
        ConfirmActionDialog(
            showDialog = true,
            title = if (isEnglish) "Delete user?" else "¿Eliminar usuario?",
            message = if (isEnglish) {
                "This action permanently removes the user's account and access from VanVault. It cannot be undone."
            } else {
                "Esta acción eliminará permanentemente la cuenta y el acceso del usuario en VanVault. No se puede deshacer."
            },
            itemName = "${deletingUser.displayName} (${deletingUser.email})",
            confirmLabel = strings.delete,
            dismissLabel = strings.cancel,
            isDestructive = true,
            onConfirm = { viewModel.onDeleteUser(deletingUser.uid) },
            onDismiss = { userPendingDelete = null }
        )
    }
}

@Composable
private fun RoleFilterChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge
            )
        },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        },
        trailingIcon = if (selected) {
            {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
        } else {
            null
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedTrailingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        modifier = Modifier.heightIn(min = Dimens.MinTouchTarget)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UserManagementCard(
    user: UserProfile,
    isSuperAdmin: Boolean,
    isCurrentUser: Boolean,
    isSubmitting: Boolean,
    strings: AppStrings,
    isEnglish: Boolean,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val roleLabel = localizedRoleLabel(user.role, strings)
    val roleIcon = roleIconFor(user.role)
    val (roleBg, roleFg) = roleColorsFor(user.role)
    val activeLabel = when {
        user.isActive && isEnglish -> "Active"
        user.isActive -> "Activo"
        isEnglish -> "Inactive"
        else -> "Inactivo"
    }
    val canDelete = !isSuperAdmin && !isCurrentUser && !isSubmitting

    val summaryDescription = buildString {
        append(user.displayName)
        append(", ")
        append(user.email)
        append(", ")
        append(roleLabel)
        if (isSuperAdmin) {
            append(", Super Admin")
        }
        append(", ")
        append(activeLabel)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
        ) {
            // Bloque informativo agrupado para TalkBack (sin absorber los botones de acción)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .merged(description = summaryDescription, role = null),
                verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = roleBg,
                        modifier = Modifier.size(Dimens.AvatarMedium)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = user.initials,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = roleFg
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                    ) {
                        Text(
                            text = user.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = user.email,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!user.phone.isNullOrBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Phone,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = user.phone,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Badges de rol, Super Admin y estado activo con ícono + texto (Item 19 + Item 18)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                    verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                ) {
                    SemanticBadge(
                        icon = roleIcon,
                        label = roleLabel,
                        containerColor = roleBg,
                        contentColor = roleFg
                    )

                    if (isSuperAdmin) {
                        SemanticBadge(
                            icon = Icons.Filled.Stars,
                            label = "Super Admin",
                            containerColor = MaterialTheme.warningContainerColor,
                            contentColor = MaterialTheme.onWarningContainerColor
                        )
                    }

                    SemanticBadge(
                        icon = if (user.isActive) Icons.Filled.CheckCircle else Icons.Filled.Cancel,
                        label = activeLabel,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = if (user.isActive) {
                            MaterialTheme.successColor
                        } else {
                            MaterialTheme.colorScheme.error
                        }
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Controles de acción con áreas táctiles >= 48dp y separación >= 8dp (Item 15 & 17)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onEditClick,
                    enabled = !isSubmitting,
                    modifier = Modifier.size(Dimens.MinTouchTarget)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "${strings.editUser}: ${user.displayName}",
                        tint = if (!isSubmitting) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                        }
                    )
                }

                Spacer(Modifier.width(Dimens.ItemGap))

                val deleteContentDescription = when {
                    isSuperAdmin && isEnglish -> "Super Admin protected, cannot delete ${user.displayName}"
                    isSuperAdmin -> "Super Admin protegido, no se puede eliminar a ${user.displayName}"
                    isCurrentUser && isEnglish -> "Cannot delete your own account"
                    isCurrentUser -> "No puedes eliminar tu propia cuenta"
                    else -> "${strings.deleteUser}: ${user.displayName}"
                }

                IconButton(
                    onClick = onDeleteClick,
                    enabled = canDelete,
                    modifier = Modifier.size(Dimens.MinTouchTarget)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = deleteContentDescription,
                        tint = if (canDelete) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SemanticBadge(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = containerColor,
        contentColor = contentColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Dimens.ItemGap, vertical = Dimens.MicroGap),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = contentColor
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditUserDialog(
    user: UserProfile,
    isSuperAdmin: Boolean,
    isSubmitting: Boolean,
    strings: AppStrings,
    isEnglish: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, phone: String?, role: UserRole) -> Unit
) {
    var name by remember(user.uid) { mutableStateOf(user.displayName) }
    var phone by remember(user.uid) {
        mutableStateOf(ColombianPhoneValidator.sanitizeInput(user.phone.orEmpty()))
    }
    var selectedRole by remember(user.uid) { mutableStateOf(user.role) }
    var nameError by remember { mutableStateOf<String?>(null) }
    var phoneError by remember { mutableStateOf<String?>(null) }
    val focusManager = LocalFocusManager.current
    val phoneFocusRequester = remember { FocusRequester() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.extraLarge,
        title = {
            Text(
                text = strings.editUser,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Dimens.FieldGap)
            ) {
                Text(
                    text = user.email,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                M3TextField(
                    value = name,
                    onValueChange = {
                        name = it
                        nameError = null
                    },
                    label = strings.fullNameLabel,
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next,
                    keyboardActions = KeyboardActions(
                        onNext = { phoneFocusRequester.requestFocus() }
                    ),
                    isError = nameError != null,
                    errorMessage = nameError,
                    enabled = !isSubmitting
                )

                M3TextField(
                    value = phone,
                    onValueChange = {
                        phone = ColombianPhoneValidator.sanitizeInput(it)
                        phoneError = null
                    },
                    label = strings.phoneLabel,
                    modifier = Modifier.focusRequester(phoneFocusRequester),
                    keyboardType = KeyboardType.Phone,
                    imeAction = ImeAction.Done,
                    keyboardActions = KeyboardActions(
                        onDone = { focusManager.clearFocus() }
                    ),
                    isError = phoneError != null,
                    errorMessage = phoneError,
                    supportingText = if (isEnglish) {
                        "Colombia mobile (+57), 10 digits · e.g. 3004582910"
                    } else {
                        "Celular Colombia (+57), 10 dígitos · Ej. 3004582910"
                    },
                    enabled = !isSubmitting
                )

                Column(verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)) {
                    Text(
                        text = strings.occupationLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                        verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                    ) {
                        UserRole.entries.forEach { role ->
                            val roleEnabled = !isSubmitting && (!isSuperAdmin || role == UserRole.ADMIN)
                            FilterChip(
                                selected = selectedRole == role,
                                enabled = roleEnabled,
                                onClick = { selectedRole = role },
                                label = {
                                    Text(
                                        text = localizedRoleLabel(role, strings),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = roleIconFor(role),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                modifier = Modifier.heightIn(min = Dimens.MinTouchTarget)
                            )
                        }
                    }

                    if (isSuperAdmin) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isEnglish) {
                                    "Super Admin role cannot be changed until permissions are transferred."
                                } else {
                                    "El rol del Super Admin no puede cambiarse hasta transferir sus permisos."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedName = name.trim()
                    val nameValidationError = if (trimmedName.isBlank()) {
                        if (isEnglish) {
                            "Full name is required."
                        } else {
                            "El nombre completo es obligatorio."
                        }
                    } else {
                        null
                    }
                    val phoneValidationError = ColombianPhoneValidator.validateErrorMessage(phone, isEnglish)
                    if (nameValidationError != null || phoneValidationError != null) {
                        nameError = nameValidationError
                        phoneError = phoneValidationError
                        return@Button
                    }
                    onSave(trimmedName, ColombianPhoneValidator.normalizeOrNull(phone), selectedRole)
                },
                enabled = !isSubmitting,
                modifier = Modifier.heightIn(min = Dimens.MinTouchTarget)
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting,
                modifier = Modifier.heightIn(min = Dimens.MinTouchTarget)
            ) {
                Text(strings.cancel)
            }
        }
    )
}

internal fun roleIconFor(role: UserRole): ImageVector = when (role) {
    UserRole.ADMIN -> Icons.Filled.AdminPanelSettings
    UserRole.TECHNICIAN -> Icons.Filled.Build
    UserRole.CLIENT -> Icons.Filled.Person
}

@Composable
internal fun roleColorsFor(role: UserRole): Pair<Color, Color> = when (role) {
    UserRole.ADMIN -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    UserRole.TECHNICIAN -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    UserRole.CLIENT -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
}

internal fun localizedRoleLabel(role: UserRole, strings: AppStrings): String = when (role) {
    UserRole.ADMIN -> strings.roleAdmin
    UserRole.TECHNICIAN -> strings.roleTechnician
    UserRole.CLIENT -> strings.roleClient
}
