package com.vanvault.android.ui.screens.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vanvault.android.domain.model.ColombianPhoneValidator
import com.vanvault.android.domain.model.UserRole
import com.vanvault.android.ui.components.ConfirmActionDialog
import com.vanvault.android.ui.components.LoadingButton
import com.vanvault.android.ui.components.M3TextField
import com.vanvault.android.ui.components.M3TopBarWithBack
import com.vanvault.android.ui.components.ScrollableColumn
import com.vanvault.android.ui.components.VanVaultDialog
import com.vanvault.android.ui.i18n.EnglishStrings
import com.vanvault.android.ui.i18n.LocalAppStrings
import com.vanvault.android.ui.theme.Dimens
import com.vanvault.android.ui.util.A11y.merged
import com.vanvault.android.ui.util.minTouchTarget
import com.vanvault.android.ui.viewmodel.UserManagementViewModel

private val CREATE_USER_EMAIL_REGEX =
    Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

/**
 * Formulario Material 3 para crear un nuevo Técnico o Administrador (Feature 5).
 *
 * Invoca [UserManagementViewModel.onCreateUser] (plan Spark vía instancia secundaria de FirebaseApp),
 * generando una cuenta en Firebase Auth + perfil en RTDB y enviando un enlace por correo
 * para que el nuevo usuario defina su propia contraseña sin cerrar la sesión del admin.
 *
 * Cumple auditoría WCAG 2.2 AA & Material 3:
 *  - Items 02, 04, 05, 06, 10, 11, 13, 15, 17, 18, 19.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateUserScreen(
    onBackClick: () -> Unit,
    onUserCreated: () -> Unit = onBackClick,
    viewModel: UserManagementViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val isEnglish = strings == EnglishStrings
    val focusManager = LocalFocusManager.current
    val isLargeFont = LocalDensity.current.fontScale >= 1.5f

    var fullName by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var selectedRole by rememberSaveable { mutableStateOf(UserRole.TECHNICIAN) }

    var nameError by remember { mutableStateOf<String?>(null) }
    var emailError by remember { mutableStateOf<String?>(null) }
    var phoneError by remember { mutableStateOf<String?>(null) }
    var hasSubmitted by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    val creatableRoles = remember { listOf(UserRole.TECHNICIAN, UserRole.ADMIN) }
    val hasUnsavedChanges = fullName.isNotBlank() || email.isNotBlank() || phone.isNotBlank()

    val attemptNavigateBack: () -> Unit = {
        if (hasUnsavedChanges && !state.isSubmitting) {
            showDiscardDialog = true
        } else {
            onBackClick()
        }
    }

    BackHandler(enabled = hasUnsavedChanges && !state.isSubmitting) {
        showDiscardDialog = true
    }

    LaunchedEffect(state.successMessage, hasSubmitted) {
        if (hasSubmitted && state.successMessage != null) {
            hasSubmitted = false
            viewModel.onClearMessages()
            onUserCreated()
        }
    }

    fun submitForm() {
        focusManager.clearFocus()
        val trimmedName = fullName.trim()
        val trimmedEmail = email.trim().lowercase()

        var valid = true
        if (trimmedName.isBlank()) {
            nameError = if (isEnglish) {
                "Enter the user's full name."
            } else {
                "Ingresa el nombre completo del usuario."
            }
            valid = false
        }
        if (trimmedEmail.isBlank() || !CREATE_USER_EMAIL_REGEX.matches(trimmedEmail)) {
            emailError = if (isEnglish) {
                "Enter a valid email address (e.g. tech@vanvault.com)."
            } else {
                "Ingresa un correo electrónico válido (ej. tecnico@vanvault.com)."
            }
            valid = false
        }
        val phoneValidationError = ColombianPhoneValidator.validateErrorMessage(phone, isEnglish)
        if (phoneValidationError != null) {
            phoneError = phoneValidationError
            valid = false
        }
        if (!valid) return

        hasSubmitted = true
        viewModel.onCreateUser(
            name = trimmedName,
            email = trimmedEmail,
            phone = ColombianPhoneValidator.normalizeOrNull(phone),
            role = selectedRole
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            M3TopBarWithBack(
                title = strings.createUser,
                onBackClick = attemptNavigateBack
            )
        }
    ) { innerPadding ->
        ScrollableColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                horizontal = Dimens.ScreenPadding,
                vertical = Dimens.HorizontalPadding
            ),
            verticalArrangement = Arrangement.spacedBy(Dimens.FieldGap)
        ) {
            Text(
                text = if (isEnglish) {
                    "Register a new team member and assign their platform role."
                } else {
                    "Registra un nuevo integrante del equipo y asigna su rol en la plataforma."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Nombre completo
            M3TextField(
                value = fullName,
                onValueChange = {
                    fullName = it
                    nameError = null
                },
                label = strings.fullNameLabel,
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Next,
                keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                ),
                isError = nameError != null,
                errorMessage = nameError,
                supportingText = if (isEnglish) "e.g. Laura Mendoza" else "Ej. Laura Mendoza",
                enabled = !state.isSubmitting
            )

            // Correo electrónico
            M3TextField(
                value = email,
                onValueChange = {
                    email = it
                    emailError = null
                },
                label = strings.emailLabel,
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next,
                keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                ),
                isError = emailError != null,
                errorMessage = emailError,
                supportingText = if (isEnglish) "e.g. user@vanvault.com" else "Ej. usuario@vanvault.com",
                enabled = !state.isSubmitting
            )

            // Teléfono
            M3TextField(
                value = phone,
                onValueChange = {
                    phone = ColombianPhoneValidator.sanitizeInput(it)
                    phoneError = null
                },
                label = strings.phoneLabel,
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Done,
                keyboardActions = KeyboardActions(
                    onDone = { focusManager.clearFocus() }
                ),
                isError = phoneError != null,
                errorMessage = phoneError,
                supportingText = if (isEnglish) {
                    "Colombia mobile (+57), 10 digits starting with 3 · e.g. 3004582910"
                } else {
                    "Celular Colombia (+57), 10 dígitos iniciando por 3 · Ej. 3004582910"
                },
                enabled = !state.isSubmitting
            )

            // Selector de rol M3 (SingleChoiceSegmentedButtonRow o tarjetas verticales al >= 150% — Item 18)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
            ) {
                Text(
                    text = strings.occupationLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (!isLargeFont) {
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        creatableRoles.forEachIndexed { index, role ->
                            val roleLabel = if (role == UserRole.TECHNICIAN) {
                                strings.roleTechnician
                            } else {
                                strings.roleAdmin
                            }
                            val roleIcon = if (role == UserRole.TECHNICIAN) {
                                Icons.Filled.Build
                            } else {
                                Icons.Filled.AdminPanelSettings
                            }

                            SegmentedButton(
                                selected = selectedRole == role,
                                onClick = { selectedRole = role },
                                enabled = !state.isSubmitting,
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = creatableRoles.size
                                ),
                                icon = {
                                    Icon(
                                        imageVector = roleIcon,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = roleLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.heightIn(min = Dimens.MinTouchTarget)
                            )
                        }
                    }
                } else {
                    // Reflujo vertical de tarjetas M3 seleccionables para escalado >= 150%-200% (Item 18)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectableGroup(),
                        verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                    ) {
                        creatableRoles.forEach { role ->
                            val isSelected = selectedRole == role
                            val roleLabel = if (role == UserRole.TECHNICIAN) {
                                strings.roleTechnician
                            } else {
                                strings.roleAdmin
                            }
                            val roleIcon = if (role == UserRole.TECHNICIAN) {
                                Icons.Filled.Build
                            } else {
                                Icons.Filled.AdminPanelSettings
                            }

                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.medium)
                                    .selectable(
                                        selected = isSelected,
                                        enabled = !state.isSubmitting,
                                        role = Role.RadioButton,
                                        onClick = { selectedRole = role }
                                    )
                                    .minTouchTarget()
                                    .merged(
                                        description = roleLabel,
                                        state = if (isSelected) strings.selected else null,
                                        role = Role.RadioButton
                                    ),
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    },
                                    contentColor = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                ),
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(Dimens.CardPadding),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
                                ) {
                                    Icon(
                                        imageVector = roleIcon,
                                        contentDescription = null,
                                        tint = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(Dimens.IconSize)
                                    )
                                    Text(
                                        text = roleLabel,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(Dimens.IconSize)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Tarjeta informativa sobre el correo de establecimiento de contraseña
            val infoTitle = if (isEnglish) {
                "Password setup via email"
            } else {
                "Configuración de contraseña por correo"
            }
            val infoBody = if (isEnglish) {
                "An automatic email link will be sent to the new user so they can securely set their own password and activate access."
            } else {
                "Se enviará un enlace automático al correo del nuevo usuario para que defina su propia contraseña de forma segura y active su acceso."
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .merged(description = "$infoTitle. $infoBody", role = null),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                ),
                border = BorderStroke(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Dimens.CardPadding),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Filled.MarkEmailRead,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(Dimens.IconSize)
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                    ) {
                        Text(
                            text = infoTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = infoBody,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            Spacer(Modifier.height(Dimens.ItemGap))

            // Botón principal de envío (min 56dp, loading state integrado)
            LoadingButton(
                text = strings.createUser,
                onClick = ::submitForm,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Dimens.ButtonHeight),
                isLoading = state.isSubmitting,
                loadingText = if (isEnglish) "Creating user..." else "Creando usuario..."
            )
        }
    }

    // Diálogo de error conservando todos los campos escritos (Item 10)
    VanVaultDialog(
        showDialog = state.errorMessage != null,
        title = if (isEnglish) "Could not create user" else "No se pudo crear el usuario",
        message = state.errorMessage.orEmpty(),
        onDismiss = {
            hasSubmitted = false
            viewModel.onClearMessages()
        }
    )

    // Prevención de pérdida accidental de datos (Item 13)
    ConfirmActionDialog(
        showDialog = showDiscardDialog,
        title = strings.discardTitle,
        message = strings.discardMessage,
        confirmLabel = strings.discardConfirm,
        dismissLabel = strings.cancel,
        isDestructive = true,
        onConfirm = onBackClick,
        onDismiss = { showDiscardDialog = false }
    )
}
