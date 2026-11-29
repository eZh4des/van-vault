package com.vanvault.android.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.vanvault.android.domain.model.ColombianPhoneValidator
import com.vanvault.android.ui.i18n.EnglishStrings
import com.vanvault.android.ui.i18n.LocalAppStrings
import com.vanvault.android.ui.theme.Dimens

/**
 * Modal Material 3 que solicita al usuario registrar un número celular colombiano válido (+57)
 * cuando su perfil aún no cuenta con uno.
 *
 * - No descartable por toque externo ni botón atrás hasta guardar un número válido de 10 dígitos.
 * - Al enviar un número válido se cierra de inmediato sin bloquear al usuario (incluso offline),
 *   guardando localmente y sincronizando en segundo plano.
 */
@Composable
fun MissingColombianPhoneDialog(
    showDialog: Boolean,
    displayName: String,
    phoneInput: String,
    phoneError: String?,
    onPhoneChange: (String) -> Unit,
    onConfirm: () -> Unit
) {
    if (!showDialog) return

    val strings = LocalAppStrings.current
    val isEnglish = strings == EnglishStrings

    val title = if (isEnglish) "Add your mobile number" else "Agrega tu número de celular"
    val body = if (isEnglish) {
        val greeting = displayName.trim().takeIf { it.isNotEmpty() }?.let { "Hi, $it. " }.orEmpty()
        "${greeting}We need your Colombian mobile number (+57) to enable direct WhatsApp contact between technician and client. If you're offline, it will be saved locally and synced automatically in the background."
    } else {
        val greeting = displayName.trim().takeIf { it.isNotEmpty() }?.let { "Hola, $it. " }.orEmpty()
        "${greeting}Necesitamos tu número de celular de Colombia (+57) para facilitar el contacto por WhatsApp entre técnico y cliente. Si no tienes conexión, se guardará en tu dispositivo y se sincronizará automáticamente en segundo plano."
    }
    val fieldLabel = if (isEnglish) "Colombian mobile (+57)" else "Celular Colombia (+57)"
    val supportingText = if (isEnglish) {
        "Colombia (+57) · 10 digits starting with 3 · ${phoneInput.length}/${ColombianPhoneValidator.REQUIRED_DIGITS}"
    } else {
        "Colombia (+57) · 10 dígitos iniciando por 3 · ${phoneInput.length}/${ColombianPhoneValidator.REQUIRED_DIGITS}"
    }
    val confirmLabel = if (isEnglish) "Save number" else "Guardar número"

    Dialog(
        onDismissRequest = { /* No descartable hasta guardar un número colombiano válido */ },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.ScreenPadding),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(Dimens.ScreenPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Dimens.FieldGap)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Phone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                M3TextField(
                    value = phoneInput,
                    onValueChange = onPhoneChange,
                    label = fieldLabel,
                    keyboardType = KeyboardType.Phone,
                    imeAction = ImeAction.Done,
                    keyboardActions = KeyboardActions(
                        onDone = { onConfirm() }
                    ),
                    isError = phoneError != null,
                    errorMessage = phoneError,
                    supportingText = supportingText
                )

                Button(
                    onClick = onConfirm,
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
                        text = confirmLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
