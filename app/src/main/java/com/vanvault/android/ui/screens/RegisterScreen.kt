package com.vanvault.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vanvault.android.ui.components.LoadingButton
import com.vanvault.android.ui.components.M3TextField
import com.vanvault.android.ui.components.ScrollableColumn
import com.vanvault.android.ui.components.VanVaultDialog
import com.vanvault.android.ui.i18n.EnglishStrings
import com.vanvault.android.ui.i18n.LocalAppStrings
import com.vanvault.android.ui.theme.Dimens
import com.vanvault.android.ui.theme.VanVaultTheme
import com.vanvault.android.ui.theme.successColor
import com.vanvault.android.ui.theme.successContainerColor
import com.vanvault.android.ui.viewmodel.RegisterEffect
import com.vanvault.android.ui.viewmodel.RegisterViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RegisterScreen(
    onBackClick: () -> Unit = {},
    onLoginClick: () -> Unit = {},
    viewModel: RegisterViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val isEnglish = strings === EnglishStrings
    val focusManager = LocalFocusManager.current

    val phoneFocusRequester = remember { FocusRequester() }
    val emailFocusRequester = remember { FocusRequester() }
    val passwordFocusRequester = remember { FocusRequester() }
    val confirmPasswordFocusRequester = remember { FocusRequester() }

    var passwordVisible by remember { mutableStateOf(false) }
    var showSuccess by remember { mutableStateOf(false) }
    var registeredEmail by remember { mutableStateOf("") }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is RegisterEffect.Success -> {
                    registeredEmail = effect.email
                    showSuccess = true
                    viewModel.onErrorShown()
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = strings.createAccountTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.size(Dimens.MinTouchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.back
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.surface
    ) { innerPadding ->
        ScrollableColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = Dimens.ScreenPadding),
            verticalArrangement = Arrangement.Top,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(Dimens.FieldGap))

            if (showSuccess) {
                Box(
                    modifier = Modifier
                        .size(Dimens.AvatarLarge)
                        .background(MaterialTheme.successContainerColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.successColor,
                        modifier = Modifier.size(Dimens.AvatarMedium)
                    )
                }

                Spacer(modifier = Modifier.height(Dimens.SectionGap))

                Text(
                    text = strings.registerSuccessTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(Dimens.FieldGap))

                Text(
                    text = if (isEnglish) {
                        "We sent a verification link to $registeredEmail. Please check your inbox (and spam folder) and tap the link to verify your account."
                    } else {
                        "Hemos enviado un enlace de validación a $registeredEmail. Por favor, revisa tu correo (y bandeja de spam) y haz clic en el enlace para verificar tu cuenta."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(Dimens.SectionGap))

                Button(
                    onClick = onLoginClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Dimens.ButtonHeight),
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(
                        text = strings.backToLogin,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            } else {
                M3TextField(
                    value = state.name,
                    onValueChange = viewModel::onNameChange,
                    label = strings.fullNameLabel,
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next,
                    keyboardActions = KeyboardActions(
                        onNext = { phoneFocusRequester.requestFocus() }
                    ),
                    isError = state.nameError != null,
                    errorMessage = state.nameError,
                    supportingText = if (isEnglish) "e.g. Jane Doe" else "Ej. Juan Pérez"
                )

                Spacer(modifier = Modifier.height(Dimens.FieldGap))

                M3TextField(
                    value = state.phone,
                    onValueChange = viewModel::onPhoneChange,
                    label = strings.phoneLabel,
                    modifier = Modifier.focusRequester(phoneFocusRequester),
                    keyboardType = KeyboardType.Phone,
                    imeAction = ImeAction.Next,
                    keyboardActions = KeyboardActions(
                        onNext = { emailFocusRequester.requestFocus() }
                    ),
                    isError = state.phoneError != null,
                    errorMessage = state.phoneError,
                    supportingText = if (isEnglish) {
                        "Colombia mobile (+57), 10 digits starting with 3 · e.g. 3004582910"
                    } else {
                        "Celular Colombia (+57), 10 dígitos iniciando por 3 · Ej. 3004582910"
                    }
                )

                Spacer(modifier = Modifier.height(Dimens.FieldGap))

                M3TextField(
                    value = state.email,
                    onValueChange = viewModel::onEmailChange,
                    label = strings.emailLabel,
                    modifier = Modifier.focusRequester(emailFocusRequester),
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next,
                    keyboardActions = KeyboardActions(
                        onNext = { passwordFocusRequester.requestFocus() }
                    ),
                    isError = state.emailError != null,
                    errorMessage = state.emailError,
                    supportingText = if (isEnglish) "e.g. name@example.com" else "Ej. correo@ejemplo.com"
                )

                Spacer(modifier = Modifier.height(Dimens.FieldGap))

                M3TextField(
                    value = state.password,
                    onValueChange = viewModel::onPasswordChange,
                    label = strings.passwordLabel,
                    modifier = Modifier.focusRequester(passwordFocusRequester),
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Next,
                    keyboardActions = KeyboardActions(
                        onNext = { confirmPasswordFocusRequester.requestFocus() }
                    ),
                    isPassword = true,
                    passwordVisible = passwordVisible,
                    onTogglePasswordVisibility = { passwordVisible = !passwordVisible },
                    isError = state.passwordError != null,
                    errorMessage = state.passwordError,
                    supportingText = if (isEnglish) {
                        "Min. 8 chars, uppercase, lowercase and number"
                    } else {
                        "Mín. 8 caracteres, mayúscula, minúscula y número"
                    }
                )

                Spacer(modifier = Modifier.height(Dimens.FieldGap))

                M3TextField(
                    value = state.confirmPassword,
                    onValueChange = viewModel::onConfirmPasswordChange,
                    label = strings.confirmPasswordLabel,
                    modifier = Modifier.focusRequester(confirmPasswordFocusRequester),
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                    keyboardActions = KeyboardActions(
                        onDone = {
                            focusManager.clearFocus()
                            viewModel.onRegister()
                        }
                    ),
                    isPassword = true,
                    passwordVisible = passwordVisible,
                    onTogglePasswordVisibility = { passwordVisible = !passwordVisible },
                    isError = state.confirmPasswordError != null,
                    errorMessage = state.confirmPasswordError
                )

                Spacer(modifier = Modifier.height(Dimens.SectionGap))

                LoadingButton(
                    text = strings.registerButton,
                    onClick = {
                        focusManager.clearFocus()
                        viewModel.onRegister()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    isLoading = state.isSubmitting,
                    loadingText = strings.creatingAccount,
                    shape = MaterialTheme.shapes.medium
                )
            }

            if (!showSuccess) {
                Spacer(modifier = Modifier.height(Dimens.SectionGap))

                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = Dimens.SectionGap),
                    horizontalArrangement = Arrangement.spacedBy(
                        Dimens.MicroGap,
                        Alignment.CenterHorizontally
                    ),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = strings.haveAccount,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                    TextButton(
                        onClick = onLoginClick,
                        modifier = Modifier.heightIn(min = Dimens.MinTouchTarget)
                    ) {
                        Text(
                            text = strings.loginLink,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }

    VanVaultDialog(
        showDialog = state.errorMessage != null,
        title = if (isEnglish) "Security notice" else "Aviso de seguridad",
        message = state.errorMessage.orEmpty(),
        onDismiss = { viewModel.onErrorShown() }
    )
}

@Preview(showBackground = true)
@Composable
fun RegisterScreenPreview() {
    VanVaultTheme {
        RegisterScreen()
    }
}
