package com.vanvault.android.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vanvault.android.domain.model.ColombianPhoneValidator
import com.vanvault.android.domain.model.UserProfile
import com.vanvault.android.domain.model.UserRole
import com.vanvault.android.ui.components.AvatarCircle
import com.vanvault.android.ui.components.ScrollableColumn
import com.vanvault.android.ui.components.SkeletonProfileHeader
import com.vanvault.android.ui.i18n.LocalAppStrings
import com.vanvault.android.ui.theme.Dimens
import com.vanvault.android.ui.theme.successColor
import com.vanvault.android.ui.util.A11y.merged
import com.vanvault.android.ui.util.minTouchTarget
import com.vanvault.android.ui.viewmodel.MyAccountViewModel

/**
 * Pantalla de detalle de cuenta con flujo unidireccional (UDF vía [MyAccountViewModel]),
 * márgenes M3 (Dimens), textos localizados ([LocalAppStrings]), cero colores/.sp hardcodeados
 * y objetivos táctiles >= 48dp.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountDetailsScreen(
    onBackClick: () -> Unit,
    onChangePasswordClick: () -> Unit = {},
    onTwoFactorClick: () -> Unit = {},
    viewModel: MyAccountViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current

    val profile = state.profile
    val name = profile?.displayName.orEmpty()
    val userEmail = profile?.email.orEmpty()
    val phone = when {
        state.isLoading -> strings.loading
        else -> state.effectivePhone
            ?.takeIf { it.isNotBlank() }
            ?.let { ColombianPhoneValidator.formatForDisplay(it).ifBlank { "—" } }
            ?: "—"
    }
    val role = profile?.role ?: UserRole.CLIENT
    val twoFactorEnabled = profile?.twoFactorEnabled ?: false
    val initials = profile?.initials ?: UserProfile.computeInitials(name, userEmail)
    val displayTitle = name.ifBlank { userEmail.substringBefore("@").ifBlank { "—" } }
    val occupationLabel = when (role) {
        UserRole.ADMIN -> strings.roleAdmin
        UserRole.TECHNICIAN -> strings.roleTechnician
        UserRole.CLIENT -> strings.roleClient
    }
    val twoFactorStatus = if (twoFactorEnabled) strings.twoFactorEnabled else strings.twoFactorDisabled

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = strings.myAccount,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.headlineSmall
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
        if (state.isLoading && profile == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = Dimens.HorizontalPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                SkeletonProfileHeader()
            }
        } else {
            ScrollableColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(
                    horizontal = Dimens.HorizontalPadding,
                    vertical = Dimens.FieldGap
                ),
                verticalArrangement = Arrangement.spacedBy(Dimens.SectionGap)
            ) {
                // Encabezado de perfil
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = Dimens.ItemGap),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                ) {
                    AvatarCircle(
                        initials = initials,
                        contentDescription = "${strings.myAccount}: $displayTitle",
                        size = Dimens.AvatarLarge,
                        backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = displayTitle,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = userEmail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                // Card Información personal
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
                            AccountDetailRow(
                                icon = Icons.Outlined.Person,
                                label = strings.fullNameLabel,
                                value = name.ifBlank { "—" }
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            AccountDetailRow(
                                icon = Icons.Outlined.Badge,
                                label = strings.occupationLabel,
                                value = occupationLabel
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            AccountDetailRow(
                                icon = Icons.Outlined.Email,
                                label = strings.emailLabel,
                                value = userEmail.ifBlank { "—" }
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            AccountDetailRow(
                                icon = Icons.Outlined.Phone,
                                label = strings.phoneLabel,
                                value = phone
                            )
                        }
                    }
                }

                // Card Seguridad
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
                            AccountDetailRow(
                                icon = Icons.Outlined.Lock,
                                label = strings.changePassword,
                                value = null,
                                onClick = onChangePasswordClick
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            AccountDetailRow(
                                icon = if (twoFactorEnabled) {
                                    Icons.Filled.VerifiedUser
                                } else {
                                    Icons.Outlined.Shield
                                },
                                iconTint = if (twoFactorEnabled) {
                                    MaterialTheme.successColor
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                label = strings.twoFactorAuth,
                                value = twoFactorStatus,
                                valueColor = if (twoFactorEnabled) {
                                    MaterialTheme.successColor
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                onClick = onTwoFactorClick
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(Dimens.FieldGap))
            }
        }
    }
}

@Composable
private fun AccountDetailRow(
    icon: ImageVector,
    label: String,
    value: String?,
    iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    valueColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onClick: (() -> Unit)? = null
) {
    val description = if (value != null) "$label: $value" else label
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .minTouchTarget()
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
            tint = iconTint,
            modifier = Modifier.size(Dimens.IconSize)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (value != null) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    color = valueColor
                )
            }
        }
        if (onClick != null) {
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(Dimens.IconSize)
            )
        }
    }
}
