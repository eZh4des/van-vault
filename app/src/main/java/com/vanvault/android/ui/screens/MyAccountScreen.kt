package com.vanvault.android.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vanvault.android.domain.model.ColombianPhoneValidator
import com.vanvault.android.domain.model.UserProfile
import com.vanvault.android.domain.model.UserRole
import com.vanvault.android.ui.components.AvatarCircle
import com.vanvault.android.ui.components.ConfirmActionDialog
import com.vanvault.android.ui.components.LoadingButton
import com.vanvault.android.ui.components.M3TextField
import com.vanvault.android.ui.components.ScrollableColumn
import com.vanvault.android.ui.components.SkeletonProfileHeader
import com.vanvault.android.ui.i18n.AppStrings
import com.vanvault.android.ui.i18n.EnglishStrings
import com.vanvault.android.ui.i18n.LocalAppStrings
import com.vanvault.android.ui.theme.Dimens
import com.vanvault.android.ui.theme.LightSurface
import com.vanvault.android.ui.theme.onWarningContainerColor
import com.vanvault.android.ui.theme.successColor
import com.vanvault.android.ui.theme.warningContainerColor
import com.vanvault.android.ui.util.A11y.merged
import com.vanvault.android.ui.util.QrCodeGenerator
import com.vanvault.android.ui.util.QrMatrix
import com.vanvault.android.ui.util.minTouchTarget
import com.vanvault.android.ui.viewmodel.MyAccountUiState
import com.vanvault.android.ui.viewmodel.MyAccountViewModel
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.floor

/**
 * MyAccountScreen — pantalla "Tu cuenta" unificada para los 3 roles (Admin, Técnico, Cliente).
 *
 * Estructura visual:
 *  1. TopAppBar con botón volver (>= 48dp)
 *  2. Encabezado: AvatarCircle + nombre completo + badge de ocupación con icono + correo
 *  3. Card 1 — Información personal (4 campos: nombre, ocupación, correo, teléfono)
 *  4. Card 2 — Seguridad (2 opciones: Cambiar contraseña + 2FA real con QR escaneable y TOTP)
 *  5. Botón inferior de ancho completo "Cerrar sesión" con ConfirmActionDialog
 *
 * Cumple auditoría Items 01-20 y requisitos WCAG 2.2 AA.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyAccountScreen(
    onBackClick: () -> Unit,
    onLogout: () -> Unit = {},
    onChangePassword: () -> Unit = {},
    viewModel: MyAccountViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val isEnglish = strings == EnglishStrings
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showDisableTwoFactorDialog by remember { mutableStateOf(false) }
    var showEditPhoneDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.message) {
        val msg = state.message
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.onMessageShown()
        }
    }

    LaunchedEffect(state.loggedOut) {
        if (state.loggedOut) {
            onLogout()
            viewModel.onLogoutHandled()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = strings.myAccount,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.size(Dimens.MinTouchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = strings.back,
                            modifier = Modifier.size(Dimens.IconSize)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { innerPadding ->
        when {
            state.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = Dimens.HorizontalPadding),
                    contentAlignment = Alignment.TopCenter
                ) {
                    SkeletonProfileHeader()
                }
            }

            state.profile == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = Dimens.HorizontalPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isEnglish) "No active session" else "No hay sesión activa",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            else -> {
                val profile = state.profile!!
                MyAccountContent(
                    profile = profile,
                    effectivePhone = state.effectivePhone,
                    isPhonePendingSync = state.isPhonePendingSync,
                    strings = strings,
                    isEnglish = isEnglish,
                    isSigningOut = state.isSigningOut,
                    onEditPhoneClick = { showEditPhoneDialog = true },
                    onChangePassword = onChangePassword,
                    onTwoFactorClick = {
                        if (profile.twoFactorEnabled) {
                            showDisableTwoFactorDialog = true
                        } else {
                            viewModel.onStartTwoFactorSetup()
                        }
                    },
                    onLogoutClick = { showLogoutDialog = true },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }
        }
    }

    if (showEditPhoneDialog) {
        EditColombianPhoneDialog(
            initialPhone = state.effectivePhone.orEmpty(),
            strings = strings,
            isEnglish = isEnglish,
            onSave = { rawPhone ->
                val error = viewModel.onUpdatePhone(rawPhone, isEnglish = isEnglish)
                if (error == null) {
                    showEditPhoneDialog = false
                }
                error
            },
            onDismiss = { showEditPhoneDialog = false }
        )
    }

    if (state.showTwoFactorSetup) {
        TwoFactorSetupDialog(
            state = state,
            strings = strings,
            isEnglish = isEnglish,
            onCodeChange = viewModel::onTotpCodeChange,
            onVerifyAndEnable = {
                viewModel.onVerifyAndEnableTwoFactor(
                    invalidMsg = strings.twoFactorInvalidCode,
                    successMsg = strings.twoFactorActivatedMsg
                )
            },
            onCopiedKey = {
                scope.launch {
                    snackbarHostState.showSnackbar(strings.twoFactorCopied)
                }
            },
            onDismiss = viewModel::onCancelTwoFactorSetup
        )
    }

    if (showDisableTwoFactorDialog) {
        ConfirmActionDialog(
            showDialog = true,
            title = if (isEnglish) "Disable two-factor authentication?" else "¿Desactivar autenticación 2FA?",
            message = if (isEnglish) {
                "Your account will no longer require a 6-digit verification code from Google Authenticator."
            } else {
                "Tu cuenta dejará de solicitar un código de 6 dígitos de Google Authenticator."
            },
            confirmLabel = strings.twoFactorDeactivateButton,
            dismissLabel = strings.cancel,
            icon = Icons.Outlined.Shield,
            isDestructive = true,
            onConfirm = {
                viewModel.onDisableTwoFactor(strings.twoFactorDeactivatedMsg)
                showDisableTwoFactorDialog = false
            },
            onDismiss = { showDisableTwoFactorDialog = false }
        )
    }

    if (showLogoutDialog) {
        ConfirmActionDialog(
            showDialog = true,
            title = strings.logoutConfirmTitle,
            message = strings.logoutConfirmMessage,
            itemName = state.profile?.email,
            confirmLabel = strings.logout,
            dismissLabel = strings.cancel,
            icon = Icons.AutoMirrored.Outlined.Logout,
            isDestructive = true,
            onConfirm = {
                showLogoutDialog = false
                viewModel.onSignOut()
            },
            onDismiss = { showLogoutDialog = false }
        )
    }
}

@Composable
private fun MyAccountContent(
    profile: UserProfile,
    effectivePhone: String?,
    isPhonePendingSync: Boolean,
    strings: AppStrings,
    isEnglish: Boolean,
    isSigningOut: Boolean,
    onEditPhoneClick: () -> Unit,
    onChangePassword: () -> Unit,
    onTwoFactorClick: () -> Unit,
    onLogoutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val occupationLabel = resolveRoleLabel(profile.role, strings)
    val occupationIcon = resolveRoleIcon(profile.role)
    val formattedPhone = effectivePhone
        ?.takeIf { it.isNotBlank() }
        ?.let { ColombianPhoneValidator.formatForDisplay(it).ifBlank { "—" } }
        ?: "—"
    val twoFactorStatusText = if (profile.twoFactorEnabled) {
        strings.twoFactorEnabled
    } else {
        strings.twoFactorDisabled
    }

    ScrollableColumn(
        modifier = modifier,
        contentPadding = PaddingValues(
            horizontal = Dimens.HorizontalPadding,
            vertical = Dimens.FieldGap
        ),
        verticalArrangement = Arrangement.spacedBy(Dimens.SectionGap)
    ) {
        // === Header: Avatar + Nombre + Badge de Ocupación + Email ===
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = Dimens.ItemGap),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
        ) {
            AvatarCircle(
                initials = profile.initials,
                contentDescription = "${strings.myAccount}: ${profile.displayName}",
                size = Dimens.AvatarLarge,
                backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            )

            Text(
                text = profile.displayName,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            RoleBadge(
                icon = occupationIcon,
                label = occupationLabel,
                role = profile.role
            )

            Text(
                text = profile.email,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            if (!profile.isEmailVerified) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.warningContainerColor
                ) {
                    Row(
                        modifier = Modifier.padding(
                            horizontal = Dimens.CardGap,
                            vertical = Dimens.MicroGap
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = MaterialTheme.onWarningContainerColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isEnglish) "Email not verified" else "Correo no verificado",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.onWarningContainerColor,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        // === Card 1: Información personal (4 campos relacionados) ===
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
        ) {
            Text(
                text = strings.personalInfo,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Dimens.MicroGap)
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    PersonalInfoRow(
                        icon = Icons.Outlined.Person,
                        label = strings.fullNameLabel,
                        value = profile.displayName
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    PersonalInfoRow(
                        icon = Icons.Outlined.Badge,
                        label = strings.occupationLabel,
                        value = occupationLabel
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    PersonalInfoRow(
                        icon = Icons.Outlined.Email,
                        label = strings.emailLabel,
                        value = profile.email
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    PersonalInfoRow(
                        icon = Icons.Outlined.Phone,
                        label = strings.phoneLabel,
                        value = formattedPhone,
                        subtitle = if (isPhonePendingSync) {
                            if (isEnglish) "Syncing..." else "Sincronizando..."
                        } else {
                            null
                        },
                        trailingIcon = Icons.Outlined.Edit,
                        onClick = onEditPhoneClick
                    )
                }
            }
        }

        // === Card 2: Seguridad (2 opciones relacionadas) ===
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
        ) {
            Text(
                text = strings.security,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Dimens.MicroGap)
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SecurityActionRow(
                        icon = Icons.Outlined.Lock,
                        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                        title = strings.changePassword,
                        statusText = null,
                        statusColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = onChangePassword
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SecurityActionRow(
                        icon = if (profile.twoFactorEnabled) {
                            Icons.Filled.VerifiedUser
                        } else {
                            Icons.Outlined.Shield
                        },
                        iconTint = if (profile.twoFactorEnabled) {
                            MaterialTheme.successColor
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        title = strings.twoFactorAuth,
                        statusText = twoFactorStatusText,
                        statusColor = if (profile.twoFactorEnabled) {
                            MaterialTheme.successColor
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        onClick = onTwoFactorClick
                    )
                }
            }
        }

        // === Botón Cerrar sesión de ancho completo ===
        OutlinedButton(
            onClick = onLogoutClick,
            enabled = !isSigningOut,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Dimens.ButtonHeight),
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.error
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.Logout,
                contentDescription = null,
                modifier = Modifier.size(Dimens.IconSize)
            )
            Spacer(modifier = Modifier.width(Dimens.ItemGap))
            Text(
                text = strings.logout,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(Dimens.FieldGap))
    }
}

@Composable
private fun RoleBadge(
    icon: ImageVector,
    label: String,
    role: UserRole
) {
    val containerColor = when (role) {
        UserRole.ADMIN -> MaterialTheme.colorScheme.primaryContainer
        UserRole.TECHNICIAN -> MaterialTheme.colorScheme.tertiaryContainer
        UserRole.CLIENT -> MaterialTheme.colorScheme.secondaryContainer
    }
    val contentColor = when (role) {
        UserRole.ADMIN -> MaterialTheme.colorScheme.onPrimaryContainer
        UserRole.TECHNICIAN -> MaterialTheme.colorScheme.onTertiaryContainer
        UserRole.CLIENT -> MaterialTheme.colorScheme.onSecondaryContainer
    }

    Surface(
        shape = CircleShape,
        color = containerColor,
        modifier = Modifier.merged(description = label, role = null)
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = Dimens.CardGap,
                vertical = Dimens.MicroGap
            ),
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

@Composable
private fun PersonalInfoRow(
    icon: ImageVector,
    label: String,
    value: String,
    subtitle: String? = null,
    trailingIcon: ImageVector? = null,
    onClick: (() -> Unit)? = null
) {
    val description = if (subtitle != null) "$label: $value ($subtitle)" else "$label: $value"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier
                        .clickable(onClick = onClick)
                        .minTouchTarget()
                } else {
                    Modifier
                }
            )
            .padding(Dimens.CardPadding)
            .merged(
                description = description,
                role = if (onClick != null) Role.Button else null
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.FieldGap)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(Dimens.IconSize)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        if (trailingIcon != null) {
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(Dimens.IconSize)
            )
        }
    }
}

@Composable
private fun EditColombianPhoneDialog(
    initialPhone: String,
    strings: AppStrings,
    isEnglish: Boolean,
    onSave: (String) -> String?,
    onDismiss: () -> Unit
) {
    var phoneInput by remember(initialPhone) {
        mutableStateOf(ColombianPhoneValidator.sanitizeInput(initialPhone))
    }
    var phoneError by remember { mutableStateOf<String?>(null) }

    val submit = {
        phoneError = onSave(phoneInput)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.extraLarge,
        icon = {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Phone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(Dimens.IconSize)
                    )
                }
            }
        },
        title = {
            Text(
                text = if (isEnglish) "Edit mobile number" else "Editar número de celular",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
            ) {
                Text(
                    text = if (isEnglish) {
                        "Enter your 10-digit Colombian mobile number (+57) for WhatsApp contact."
                    } else {
                        "Ingresa tu número de celular de Colombia (+57) de 10 dígitos para contacto por WhatsApp."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                M3TextField(
                    value = phoneInput,
                    onValueChange = { raw ->
                        phoneInput = ColombianPhoneValidator.sanitizeInput(raw)
                        phoneError = null
                    },
                    label = if (isEnglish) "Colombian mobile (+57)" else "Celular Colombia (+57)",
                    keyboardType = KeyboardType.Phone,
                    imeAction = ImeAction.Done,
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    isError = phoneError != null,
                    errorMessage = phoneError,
                    supportingText = if (isEnglish) {
                        "Colombia (+57) · 10 digits starting with 3 · ${phoneInput.length}/${ColombianPhoneValidator.REQUIRED_DIGITS}"
                    } else {
                        "Colombia (+57) · 10 dígitos iniciando por 3 · ${phoneInput.length}/${ColombianPhoneValidator.REQUIRED_DIGITS}"
                    }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = submit,
                modifier = Modifier.heightIn(min = Dimens.MinTouchTarget)
            ) {
                Text(
                    text = strings.save,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = Dimens.MinTouchTarget)
            ) {
                Text(text = strings.cancel)
            }
        }
    )
}

@Composable
private fun SecurityActionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    statusText: String?,
    statusColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .minTouchTarget()
            .padding(Dimens.CardPadding)
            .merged(
                description = title,
                state = statusText,
                role = Role.Button
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.FieldGap)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(Dimens.IconSize)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (statusText != null) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = statusColor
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
}

@Suppress("DEPRECATION")
@Composable
private fun TwoFactorSetupDialog(
    state: MyAccountUiState,
    strings: AppStrings,
    isEnglish: Boolean,
    onCodeChange: (String) -> Unit,
    onVerifyAndEnable: () -> Unit,
    onCopiedKey: () -> Unit,
    onDismiss: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    var copiedFeedback by remember(state.pendingSecret) { mutableStateOf(false) }

    val qrMatrix: QrMatrix? = remember(state.pendingOtpAuthUri) {
        if (state.pendingOtpAuthUri.isBlank()) {
            null
        } else {
            runCatching { QrCodeGenerator.encode(state.pendingOtpAuthUri) }.getOrNull()
        }
    }

    val formattedSecret = remember(state.pendingSecret) {
        state.pendingSecret.chunked(4).joinToString(" ")
    }

    Dialog(
        onDismissRequest = {
            if (!state.isSavingTwoFactor) onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.HorizontalPadding, vertical = Dimens.SectionGap),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            ScrollableColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(Dimens.ScreenPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.FieldGap)
            ) {
                // Encabezado del diálogo
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = strings.twoFactorSetupTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { if (!state.isSavingTwoFactor) onDismiss() },
                        modifier = Modifier.size(Dimens.MinTouchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = strings.close,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    text = strings.twoFactorScanQrHint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Código QR escaneable (200dp x 200dp) con zona tranquila de alto contraste
                if (qrMatrix != null) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        QrCodeCanvas(
                            matrix = qrMatrix,
                            description = if (isEnglish) {
                                "Two-factor authentication QR code for Google Authenticator"
                            } else {
                                "Código QR de autenticación en dos pasos para Google Authenticator"
                            }
                        )
                    }
                }

                // Clave secreta Base32 formateada + botón copiar (>= 48dp)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                ) {
                    Text(
                        text = strings.twoFactorSecretKeyLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = Dimens.CardPadding,
                                    top = Dimens.ItemGap,
                                    bottom = Dimens.ItemGap,
                                    end = Dimens.ItemGap
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                        ) {
                            Text(
                                text = formattedSecret,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = FontFamily.Monospace
                                ),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(state.pendingSecret))
                                    copiedFeedback = true
                                    onCopiedKey()
                                },
                                modifier = Modifier.size(Dimens.MinTouchTarget)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = strings.twoFactorCopyKey,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    if (copiedFeedback) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.successColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = strings.twoFactorCopied,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.successColor
                            )
                        }
                    }
                }

                // Entrada del código TOTP de 6 dígitos
                M3TextField(
                    value = state.totpCodeInput,
                    onValueChange = onCodeChange,
                    label = strings.twoFactorCodeInputLabel,
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                    keyboardActions = KeyboardActions(
                        onDone = { onVerifyAndEnable() }
                    ),
                    isError = state.totpError != null,
                    errorMessage = state.totpError,
                    enabled = !state.isSavingTwoFactor
                )

                // Botón principal Activar 2FA
                LoadingButton(
                    text = strings.twoFactorActivateButton,
                    loadingText = strings.loading,
                    isLoading = state.isSavingTwoFactor,
                    enabled = state.totpCodeInput.length == 6 && !state.isSavingTwoFactor,
                    onClick = onVerifyAndEnable,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Dimens.ButtonHeight)
                )

                TextButton(
                    onClick = onDismiss,
                    enabled = !state.isSavingTwoFactor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Dimens.MinTouchTarget)
                ) {
                    Text(text = strings.cancel)
                }
            }
        }
    }
}

@Composable
private fun QrCodeCanvas(
    matrix: QrMatrix,
    description: String
) {
    val qrBackground = LightSurface
    val qrForeground = MaterialTheme.colorScheme.scrim

    Surface(
        shape = MaterialTheme.shapes.large,
        color = qrBackground,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Canvas(
            modifier = Modifier
                .size(200.dp)
                .semantics {
                    contentDescription = description
                }
        ) {
            val quietZoneModules = 4
            val totalModules = matrix.size + quietZoneModules * 2
            val cellSize = size.minDimension / totalModules
            val offsetX = (size.width - cellSize * totalModules) / 2f
            val offsetY = (size.height - cellSize * totalModules) / 2f

            drawRect(color = qrBackground)

            for (y in 0 until matrix.size) {
                val top = floor(offsetY + (y + quietZoneModules) * cellSize)
                val bottom = ceil(offsetY + (y + quietZoneModules + 1) * cellSize)
                for (x in 0 until matrix.size) {
                    if (matrix[x, y]) {
                        val left = floor(offsetX + (x + quietZoneModules) * cellSize)
                        val right = ceil(offsetX + (x + quietZoneModules + 1) * cellSize)
                        drawRect(
                            color = qrForeground,
                            topLeft = Offset(left, top),
                            size = Size(right - left, bottom - top)
                        )
                    }
                }
            }
        }
    }
}

private fun resolveRoleLabel(role: UserRole, strings: AppStrings): String = when (role) {
    UserRole.ADMIN -> strings.roleAdmin
    UserRole.TECHNICIAN -> strings.roleTechnician
    UserRole.CLIENT -> strings.roleClient
}

private fun resolveRoleIcon(role: UserRole): ImageVector = when (role) {
    UserRole.ADMIN -> Icons.Outlined.AdminPanelSettings
    UserRole.TECHNICIAN -> Icons.Outlined.Build
    UserRole.CLIENT -> Icons.Outlined.Person
}
