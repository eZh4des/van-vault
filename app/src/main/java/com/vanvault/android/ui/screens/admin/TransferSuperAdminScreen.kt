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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vanvault.android.domain.model.UserProfile
import com.vanvault.android.ui.components.ConfirmActionDialog
import com.vanvault.android.ui.components.EmptyState
import com.vanvault.android.ui.components.LoadingButton
import com.vanvault.android.ui.components.M3TextField
import com.vanvault.android.ui.components.M3TopBarWithBack
import com.vanvault.android.ui.components.ScrollableColumn
import com.vanvault.android.ui.components.SkeletonUserCard
import com.vanvault.android.ui.components.VanVaultDialog
import com.vanvault.android.ui.i18n.AppStrings
import com.vanvault.android.ui.i18n.EnglishStrings
import com.vanvault.android.ui.i18n.LocalAppStrings
import com.vanvault.android.ui.theme.Dimens
import com.vanvault.android.ui.theme.onSuccessContainerColor
import com.vanvault.android.ui.theme.onWarningContainerColor
import com.vanvault.android.ui.theme.successColor
import com.vanvault.android.ui.theme.successContainerColor
import com.vanvault.android.ui.theme.warningColor
import com.vanvault.android.ui.theme.warningContainerColor
import com.vanvault.android.ui.util.A11y.merged
import com.vanvault.android.ui.viewmodel.UserManagementViewModel

/**
 * Pantalla del flujo en 4 pasos para transferir el rol de Super Admin (Feature 5):
 *  1. Selección de un administrador destino elegible (creado por el Super Admin actual).
 *  2. Inicio de solicitud (`requestSuperAdminTransfer`) que envía verificación a ambas partes.
 *  3. Verificación bilateral de estado (`fromConfirmed`, `toConfirmed`) + re-autenticación
 *     con contraseña actual vía Firebase Auth.
 *  4. Confirmación explícita (`ConfirmActionDialog`) y traspaso atómico de `/superAdmin/uid`
 *     validado en el servidor mediante `database.rules.json` (100% Firebase Spark).
 *
 * Cumple auditoría WCAG 2.2 AA & Material 3:
 *  - Items 02, 04, 05, 06, 10, 11, 12, 13, 15, 17, 18, 19.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransferSuperAdminScreen(
    onBackClick: () -> Unit,
    onCreateAdminClick: (() -> Unit)? = null,
    viewModel: UserManagementViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val isEnglish = strings == EnglishStrings
    val focusManager = LocalFocusManager.current
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTargetUid by rememberSaveable { mutableStateOf<String?>(null) }
    var currentPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var showConfirmTransferDialog by remember { mutableStateOf(false) }

    val currentUid = state.currentProfile?.uid
    val pending = state.pendingTransfer
    val transferId = (pending?.get("transferId") as? String).orEmpty()
    val fromUid = (pending?.get("fromUid") as? String).orEmpty()
    val toUid = (pending?.get("toUid") as? String).orEmpty()
    val fromEmail = (pending?.get("fromEmail") as? String).orEmpty()
    val toEmail = (pending?.get("toEmail") as? String).orEmpty()
    val fromConfirmed = (pending?.get("fromConfirmed") as? Boolean) == true
    val toConfirmed = (pending?.get("toConfirmed") as? Boolean) == true

    val isFromParty = currentUid != null && currentUid == fromUid
    val isToParty = currentUid != null && currentUid == toUid
    val hasActiveTransferForCurrentUser =
        pending != null && transferId.isNotBlank() && (isFromParty || isToParty)
    val hasCurrentPartyConfirmed = (isFromParty && fromConfirmed) || (isToParty && toConfirmed)

    // Mantiene la selección sincronizada si la lista de elegibles cambia
    LaunchedEffect(state.eligibleSuperAdminTargets) {
        if (selectedTargetUid != null &&
            state.eligibleSuperAdminTargets.none { it.uid == selectedTargetUid }
        ) {
            selectedTargetUid = null
        }
    }

    LaunchedEffect(state.successMessage) {
        val message = state.successMessage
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
                title = strings.transferSuperAdmin,
                onBackClick = onBackClick
            )
        }
    ) { innerPadding ->
        when {
            state.isLoading -> {
                ScrollableColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(Dimens.HorizontalPadding),
                    verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
                ) {
                    repeat(3) {
                        SkeletonUserCard()
                    }
                }
            }

            hasActiveTransferForCurrentUser -> {
                ScrollableColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(
                        horizontal = Dimens.HorizontalPadding,
                        vertical = Dimens.HorizontalPadding
                    ),
                    verticalArrangement = Arrangement.spacedBy(Dimens.FieldGap)
                ) {
                    PendingTransferVerificationCard(
                        fromEmail = fromEmail.ifBlank { fromUid },
                        toEmail = toEmail.ifBlank { toUid },
                        fromConfirmed = fromConfirmed,
                        toConfirmed = toConfirmed,
                        isFromParty = isFromParty,
                        hasCurrentPartyConfirmed = hasCurrentPartyConfirmed,
                        currentPassword = currentPassword,
                        onPasswordChange = {
                            currentPassword = it
                            passwordError = null
                        },
                        passwordVisible = passwordVisible,
                        onTogglePasswordVisibility = { passwordVisible = !passwordVisible },
                        passwordError = passwordError,
                        isSubmitting = state.isSubmitting,
                        strings = strings,
                        isEnglish = isEnglish,
                        onConfirmClick = {
                            focusManager.clearFocus()
                            if (currentPassword.isBlank()) {
                                passwordError = if (isEnglish) {
                                    "Enter your current password to verify your identity."
                                } else {
                                    "Ingresa tu contraseña actual para verificar tu identidad."
                                }
                            } else {
                                showConfirmTransferDialog = true
                            }
                        }
                    )
                }
            }

            !state.isCurrentUserSuperAdmin -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    EmptyState(
                        icon = Icons.Filled.Lock,
                        title = if (isEnglish) {
                            "Super Admin access required"
                        } else {
                            "Acceso exclusivo de Super Admin"
                        },
                        description = if (isEnglish) {
                            "Only the current Super Admin can initiate a permission transfer. If you are invited to receive Super Admin permissions, the confirmation form will appear here."
                        } else {
                            "Solo el Super Admin actual puede iniciar una transferencia de permisos. Si recibes una solicitud de traspaso, aquí aparecerá el panel de confirmación."
                        },
                        scrollable = true
                    )
                }
            }

            state.eligibleSuperAdminTargets.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    EmptyState(
                        icon = Icons.Filled.AdminPanelSettings,
                        title = if (isEnglish) {
                            "No eligible administrators"
                        } else {
                            "No hay administradores elegibles"
                        },
                        description = if (isEnglish) {
                            "To transfer Super Admin permissions, you must first create at least one active Administrator account."
                        } else {
                            "Para transferir los permisos de Super Admin, primero debes crear al menos una cuenta activa con rol de Administrador."
                        },
                        actionLabel = if (onCreateAdminClick != null) strings.createUser else null,
                        onAction = onCreateAdminClick,
                        scrollable = true
                    )
                }
            }

            else -> {
                ScrollableColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(
                        horizontal = Dimens.HorizontalPadding,
                        vertical = Dimens.HorizontalPadding
                    ),
                    verticalArrangement = Arrangement.spacedBy(Dimens.FieldGap)
                ) {
                    // Tarjeta explicativa del proceso seguro de transferencia
                    TransferProcessOverviewCard(isEnglish = isEnglish)

                    Text(
                        text = if (isEnglish) {
                            "Select destination administrator"
                        } else {
                            "Selecciona el administrador destino"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectableGroup(),
                        verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
                    ) {
                        state.eligibleSuperAdminTargets.forEach { admin ->
                            EligibleAdminCard(
                                admin = admin,
                                selected = selectedTargetUid == admin.uid,
                                enabled = !state.isSubmitting,
                                strings = strings,
                                onSelect = { selectedTargetUid = admin.uid }
                            )
                        }
                    }

                    Spacer(Modifier.height(Dimens.ItemGap))

                    LoadingButton(
                        text = if (isEnglish) "Initiate transfer" else "Iniciar transferencia",
                        onClick = {
                            val targetUid = selectedTargetUid ?: return@LoadingButton
                            viewModel.onRequestSuperAdminTransfer(targetUid)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Dimens.ButtonHeight),
                        enabled = selectedTargetUid != null,
                        isLoading = state.isSubmitting,
                        loadingText = if (isEnglish) "Sending request..." else "Enviando solicitud..."
                    )
                }
            }
        }
    }

    // Confirmación irreversible antes de ejecutar confirmSuperAdminTransfer (Item 13)
    ConfirmActionDialog(
        showDialog = showConfirmTransferDialog,
        title = if (isEnglish) {
            "Confirm Super Admin transfer?"
        } else {
            "¿Confirmar traspaso de Super Admin?"
        },
        message = if (isEnglish) {
            "This action verifies your identity with Firebase Auth. Once both administrators confirm, Super Admin permissions will be permanently transferred and cannot be undone."
        } else {
            "Esta acción validará tu identidad con Firebase Auth. Cuando ambos administradores confirmen, los permisos de Super Admin se transferirán de forma permanente e irreversible."
        },
        itemName = toEmail.ifBlank { toUid }.takeIf { it.isNotBlank() },
        confirmLabel = if (isEnglish) "Confirm transfer" else "Confirmar traspaso",
        dismissLabel = strings.cancel,
        isDestructive = true,
        onConfirm = {
            val passwordToSubmit = currentPassword
            currentPassword = ""
            viewModel.onConfirmSuperAdminTransfer(transferId, passwordToSubmit)
        },
        onDismiss = { showConfirmTransferDialog = false }
    )

    VanVaultDialog(
        showDialog = state.errorMessage != null,
        title = if (isEnglish) "Transfer notice" else "Aviso de transferencia",
        message = state.errorMessage.orEmpty(),
        onDismiss = { viewModel.onClearMessages() }
    )
}

@Composable
private fun TransferProcessOverviewCard(isEnglish: Boolean) {
    val title = if (isEnglish) {
        "Bilateral Super Admin transfer"
    } else {
        "Transferencia bilateral de Super Admin"
    }
    val description = if (isEnglish) {
        "1. Select an eligible administrator created by you.\n" +
            "2. Initiate the request to send a Firebase Auth verification link.\n" +
            "3. Both current and destination admins confirm using their password.\n" +
            "4. Super Admin privileges switch atomically once both confirm."
    } else {
        "1. Selecciona un administrador elegible creado por ti.\n" +
            "2. Inicia la solicitud para enviar el enlace de verificación de Firebase Auth.\n" +
            "3. Ambos administradores confirman el traspaso re-autenticando su contraseña.\n" +
            "4. Los permisos de Super Admin cambian de forma atómica al completarse ambas confirmaciones."
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .merged(description = "$title. $description", role = null),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardPadding),
            horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Filled.Security,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(Dimens.IconSize)
            )
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
    }
}

@Composable
private fun EligibleAdminCard(
    admin: UserProfile,
    selected: Boolean,
    enabled: Boolean,
    strings: AppStrings,
    onSelect: () -> Unit
) {
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.MinTouchTarget)
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onSelect
            )
            .merged(
                description = "${admin.displayName}, ${admin.email}, ${strings.roleAdmin}",
                state = if (selected) strings.selected else null,
                role = Role.RadioButton
            ),
        shape = MaterialTheme.shapes.large,
        color = containerColor,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = borderColor
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
        ) {
            RadioButton(
                selected = selected,
                onClick = null,
                enabled = enabled
            )

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(Dimens.AvatarMedium)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = admin.initials,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
            ) {
                Text(
                    text = admin.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = admin.email,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (selected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(Dimens.IconSize)
                )
            }
        }
    }
}

@Composable
private fun PendingTransferVerificationCard(
    fromEmail: String,
    toEmail: String,
    fromConfirmed: Boolean,
    toConfirmed: Boolean,
    isFromParty: Boolean,
    hasCurrentPartyConfirmed: Boolean,
    currentPassword: String,
    onPasswordChange: (String) -> Unit,
    passwordVisible: Boolean,
    onTogglePasswordVisibility: () -> Unit,
    passwordError: String?,
    isSubmitting: Boolean,
    strings: AppStrings,
    isEnglish: Boolean,
    onConfirmClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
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
            verticalArrangement = Arrangement.spacedBy(Dimens.FieldGap)
        ) {
            // Encabezado con ícono semántico
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.warningContainerColor,
                    modifier = Modifier.size(Dimens.AvatarMedium)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.SwapHoriz,
                            contentDescription = null,
                            tint = MaterialTheme.onWarningContainerColor,
                            modifier = Modifier.size(Dimens.IconSize)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isEnglish) {
                            "Pending Super Admin transfer"
                        } else {
                            "Traspaso de Super Admin pendiente"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isFromParty) {
                            if (isEnglish) {
                                "You initiated this transfer as current Super Admin."
                            } else {
                                "Iniciaste esta solicitud como Super Admin actual."
                            }
                        } else {
                            if (isEnglish) {
                                "You have been selected to become the new Super Admin."
                            } else {
                                "Has sido seleccionado para recibir el rol de Super Admin."
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Estado de confirmación de ambas partes (ícono + color + texto — Item 19)
            TransferPartyStatusRow(
                roleIcon = Icons.Filled.Stars,
                partyTitle = if (isEnglish) "Current Super Admin" else "Super Admin actual",
                partyEmail = fromEmail,
                confirmed = fromConfirmed,
                isEnglish = isEnglish
            )

            TransferPartyStatusRow(
                roleIcon = Icons.Filled.AdminPanelSettings,
                partyTitle = if (isEnglish) "Destination Admin" else "Administrador destino",
                partyEmail = toEmail,
                confirmed = toConfirmed,
                isEnglish = isEnglish
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (hasCurrentPartyConfirmed) {
                val waitingText = if (isEnglish) {
                    "Your confirmation is recorded. Waiting for the other administrator to confirm so the transfer completes automatically."
                } else {
                    "Tu confirmación ya fue registrada. Esperando a que el otro administrador confirme para completar el traspaso automáticamente."
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .merged(description = waitingText, role = null),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.successContainerColor
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(Dimens.CardPadding),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.HourglassTop,
                            contentDescription = null,
                            tint = MaterialTheme.onSuccessContainerColor,
                            modifier = Modifier.size(Dimens.IconSize)
                        )
                        Text(
                            text = waitingText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.onSuccessContainerColor
                        )
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                ) {
                    Icon(
                        imageVector = Icons.Filled.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (isEnglish) {
                            "Re-authenticate with your current password to confirm the transfer."
                        } else {
                            "Re-autentícate con tu contraseña actual para confirmar el traspaso."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                M3TextField(
                    value = currentPassword,
                    onValueChange = onPasswordChange,
                    label = strings.passwordLabel,
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                    keyboardActions = KeyboardActions(onDone = { onConfirmClick() }),
                    isPassword = true,
                    passwordVisible = passwordVisible,
                    onTogglePasswordVisibility = onTogglePasswordVisibility,
                    isError = passwordError != null,
                    errorMessage = passwordError,
                    enabled = !isSubmitting
                )

                LoadingButton(
                    text = if (isEnglish) "Confirm transfer" else "Confirmar traspaso",
                    onClick = onConfirmClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Dimens.ButtonHeight),
                    isLoading = isSubmitting,
                    loadingText = if (isEnglish) "Confirming..." else "Confirmando..."
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TransferPartyStatusRow(
    roleIcon: ImageVector,
    partyTitle: String,
    partyEmail: String,
    confirmed: Boolean,
    isEnglish: Boolean
) {
    val statusLabel = when {
        confirmed && isEnglish -> "Confirmed"
        confirmed -> "Confirmado"
        isEnglish -> "Pending"
        else -> "Pendiente"
    }
    val statusIcon = if (confirmed) Icons.Filled.CheckCircle else Icons.Filled.Schedule
    val statusBg = if (confirmed) MaterialTheme.successContainerColor else MaterialTheme.warningContainerColor
    val statusFg = if (confirmed) MaterialTheme.onSuccessContainerColor else MaterialTheme.onWarningContainerColor
    val iconTint = if (confirmed) MaterialTheme.successColor else MaterialTheme.warningColor

    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .merged(
                description = "$partyTitle, $partyEmail, $statusLabel",
                role = null
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
        ) {
            Icon(
                imageVector = roleIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)) {
                Text(
                    text = partyTitle,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = partyEmail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Surface(
            shape = MaterialTheme.shapes.small,
            color = statusBg,
            contentColor = statusFg
        ) {
            Row(
                modifier = Modifier.padding(horizontal = Dimens.ItemGap, vertical = Dimens.MicroGap),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
            ) {
                Icon(
                    imageVector = statusIcon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = statusFg
                )
            }
        }
    }
}
