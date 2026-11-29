package com.vanvault.android.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WorkHistory
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vanvault.android.domain.model.GeoPoint
import com.vanvault.android.domain.model.Money
import com.vanvault.android.domain.model.ServiceOrder
import com.vanvault.android.domain.model.ServiceRequestType
import com.vanvault.android.domain.model.ServiceStatus
import com.vanvault.android.domain.model.UserProfile
import com.vanvault.android.domain.model.UserRole
import com.vanvault.android.ui.components.AvatarCircle
import com.vanvault.android.ui.components.ConfirmActionDialog
import com.vanvault.android.ui.components.EmptyState
import com.vanvault.android.ui.components.LocationPinPickerMap
import com.vanvault.android.ui.components.M3TextField
import com.vanvault.android.ui.components.NavItem
import com.vanvault.android.ui.components.OfflineBanner
import com.vanvault.android.ui.components.ScrollableColumn
import com.vanvault.android.ui.components.SkeletonMetricCard
import com.vanvault.android.ui.components.SkeletonUserCard
import com.vanvault.android.ui.components.VanVaultBottomNavBar
import com.vanvault.android.ui.i18n.AppStrings
import com.vanvault.android.ui.i18n.EnglishStrings
import com.vanvault.android.ui.i18n.LocalAppStrings
import com.vanvault.android.ui.theme.Dimens
import com.vanvault.android.ui.theme.onSuccessContainerColor
import com.vanvault.android.ui.theme.onWarningContainerColor
import com.vanvault.android.ui.theme.successColor
import com.vanvault.android.ui.theme.successContainerColor
import com.vanvault.android.ui.theme.warningContainerColor
import com.vanvault.android.ui.util.A11y.merged
import com.vanvault.android.ui.util.minTouchTarget
import com.vanvault.android.ui.util.rememberIsOnline
import com.vanvault.android.ui.viewmodel.DashboardUiState
import com.vanvault.android.ui.viewmodel.DashboardViewModel

/**
 * DashboardScreen — Pantalla de Inicio adaptada al rol del usuario (User A2).
 *
 * Renderiza 3 experiencias dedicadas con Compose Cards agrupadas en pares (2) y quads (4):
 *  - [UserRole.TECHNICIAN]: Resumen 2-cards, trabajos pendientes ordenados con modal de contexto
 *    (Cancelar con confirmación / Aceptar -> Mapa) y lista de trabajos realizados.
 *  - [UserRole.ADMIN]: KPIs 2-cards de usuarios, grid 2×2 CRUD de usuarios, tarjeta de
 *    Transferir Super Admin (si aplica) y vista previa de usuarios recientes.
 *  - [UserRole.CLIENT]: Tarjeta destacada "Trabajos contratados" expandible con historial
 *    ordenado de trabajos pagados y seguimiento en mapa para servicios activos.
 *
 * Cumple auditoría WCAG 2.2 AA & Material Design 3:
 *  - Items 01, 02, 03, 04, 11, 12, 13, 15, 17, 18, 19.
 */
@Composable
fun DashboardScreen(
    onOpenInventory: () -> Unit = {},
    onOpenSold: () -> Unit = {},
    onOpenRoi: () -> Unit = {},
    onOpenAdmin: () -> Unit = {},
    onOpenMap: (String) -> Unit = {},
    onOpenClientRequest: (ServiceRequestType) -> Unit = {},
    onOpenTechQuote: (String) -> Unit = {},
    onOpenTechPos: (String) -> Unit = {},
    onOpenUserManagement: () -> Unit = {},
    onOpenCreateUser: () -> Unit = {},
    onOpenTransferSuperAdmin: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onNavigate: (NavItem) -> Unit = {},
    onSeeAllSales: () -> Unit = {},
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val isOnline by rememberIsOnline()
    val snackbarHostState = remember { SnackbarHostState() }
    var jobPendingCancelConfirm by remember { mutableStateOf<ServiceOrder?>(null) }
    var quotePendingAcceptAddress by remember { mutableStateOf<ServiceOrder?>(null) }
    var quotePendingRejectConfirm by remember { mutableStateOf<ServiceOrder?>(null) }

    LaunchedEffect(state.actionMessage) {
        val message = state.actionMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.onMessageShown()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            VanVaultBottomNavBar(
                currentRoute = NavItem.HOME,
                onNavigate = onNavigate,
                userRole = state.currentRole
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            OfflineBanner(
                isOnline = isOnline,
                modifier = Modifier.padding(
                    horizontal = Dimens.HorizontalPadding,
                    vertical = Dimens.ItemGap
                ),
                onRetry = viewModel::onRefresh
            )

            if (state.isLoading) {
                DashboardLoadingSkeleton(strings = strings)
            } else {
                ScrollableColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = Dimens.HorizontalPadding,
                        vertical = Dimens.ItemGap
                    ),
                    verticalArrangement = Arrangement.spacedBy(Dimens.SectionGap)
                ) {
                    when (state.currentRole) {
                        UserRole.TECHNICIAN -> TechnicianDashboardContent(
                            state = state,
                            strings = strings,
                            onOpenNotifications = onOpenNotifications,
                            onSelectJob = viewModel::onSelectJob,
                            onOpenMap = onOpenMap,
                            onOpenTechQuote = onOpenTechQuote,
                            onOpenTechPos = onOpenTechPos
                        )

                        UserRole.ADMIN -> AdminDashboardContent(
                            state = state,
                            strings = strings,
                            onOpenNotifications = onOpenNotifications,
                            onOpenCreateUser = onOpenCreateUser,
                            onOpenUserManagement = onOpenUserManagement,
                            onOpenTransferSuperAdmin = onOpenTransferSuperAdmin
                        )

                        UserRole.CLIENT -> ClientDashboardContent(
                            state = state,
                            strings = strings,
                            onOpenNotifications = onOpenNotifications,
                            onOpenClientRequest = onOpenClientRequest,
                            onOpenMap = onOpenMap,
                            onRequestAcceptQuote = { quotePendingAcceptAddress = it },
                            onRequestRejectQuote = { quotePendingRejectConfirm = it }
                        )
                    }

                    Spacer(Modifier.height(Dimens.ItemGap))
                }
            }
        }
    }

    // Modal de detalle de trabajo pendiente para el Técnico (Cotizar / Aceptar -> Mapa / Factura POS)
    state.selectedJobForDetail?.let { selectedOrder ->
        TechnicianJobDetailDialog(
            order = selectedOrder,
            isUpdating = state.isUpdatingJob,
            strings = strings,
            onDismiss = viewModel::onDismissJobDetail,
            onRequestCancel = { jobPendingCancelConfirm = selectedOrder },
            onAccept = {
                when (selectedOrder.status) {
                    ServiceStatus.PENDING_QUOTE,
                    ServiceStatus.QUOTED -> {
                        viewModel.onDismissJobDetail()
                        onOpenTechQuote(selectedOrder.id)
                    }
                    ServiceStatus.PENDING -> {
                        viewModel.onAcceptJob(
                            order = selectedOrder,
                            onAcceptedNavigateToMap = onOpenMap
                        )
                    }
                    else -> {
                        viewModel.onDismissJobDetail()
                        onOpenMap(selectedOrder.id)
                    }
                }
            }
        )
    }

    // Modal para que el cliente ingrese dirección y barrio al aceptar una cotización
    quotePendingAcceptAddress?.let { quotedOrder ->
        AcceptQuoteAddressDialog(
            order = quotedOrder,
            isSubmitting = state.isUpdatingJob,
            onDismiss = { quotePendingAcceptAddress = null },
            onConfirm = { addr, hood, clientLoc ->
                quotePendingAcceptAddress = null
                viewModel.onRespondToQuote(
                    order = quotedOrder,
                    accepted = true,
                    address = addr,
                    neighborhood = hood,
                    clientLocation = clientLoc
                )
            }
        )
    }

    // Confirmación para rechazar una cotización recibida
    quotePendingRejectConfirm?.let { quotedOrder ->
        val isEn = strings.isEnglish()
        ConfirmActionDialog(
            showDialog = true,
            title = if (isEn) "Reject quotation?" else "¿Rechazar cotización?",
            message = if (isEn) {
                "This quotation will be cancelled and closed."
            } else {
                "Esta cotización se marcará como rechazada y no se agendará la visita."
            },
            itemName = Money.ofCop(quotedOrder.quotedTotalCop).toDisplayString(),
            confirmLabel = if (isEn) "Yes, reject" else "Sí, rechazar",
            dismissLabel = strings.back,
            icon = Icons.Filled.Cancel,
            isDestructive = true,
            onConfirm = {
                quotePendingRejectConfirm = null
                viewModel.onRespondToQuote(order = quotedOrder, accepted = false)
            },
            onDismiss = { quotePendingRejectConfirm = null }
        )
    }

    // Confirmación destructiva antes de cancelar una orden (Item 13)
    jobPendingCancelConfirm?.let { orderToCancel ->
        val isEn = strings.isEnglish()
        ConfirmActionDialog(
            showDialog = true,
            title = if (isEn) "Cancel job?" else "¿Cancelar trabajo?",
            message = if (isEn) {
                "This service order will be marked as cancelled and removed from your pending queue."
            } else {
                "Esta orden de servicio se marcará como cancelada y saldrá de tu lista de trabajos pendientes."
            },
            itemName = "${orderToCancel.clientName} · ${orderToCancel.problemDescription}",
            confirmLabel = if (isEn) "Yes, cancel" else "Sí, cancelar",
            dismissLabel = strings.back,
            icon = Icons.Filled.Cancel,
            isDestructive = true,
            onConfirm = { viewModel.onCancelJob(orderToCancel) },
            onDismiss = { jobPendingCancelConfirm = null }
        )
    }
}

// ============================================================================
// Loading Skeleton (Item 11)
// ============================================================================

@Composable
private fun DashboardLoadingSkeleton(strings: AppStrings) {
    val isLargeFont = LocalDensity.current.fontScale >= 1.5f
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(Dimens.HorizontalPadding)
            .semantics(mergeDescendants = true) {
                stateDescription = strings.loading
            },
        verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
    ) {
        AdaptiveTwoColumnGroup(
            isLargeFont = isLargeFont,
            first = { mod -> SkeletonMetricCard(modifier = mod) },
            second = { mod -> SkeletonMetricCard(modifier = mod) }
        )
        AdaptiveTwoColumnGroup(
            isLargeFont = isLargeFont,
            first = { mod -> SkeletonMetricCard(modifier = mod) },
            second = { mod -> SkeletonMetricCard(modifier = mod) }
        )
        SkeletonUserCard()
        SkeletonUserCard()
    }
}

@Composable
private fun AdaptiveTwoColumnGroup(
    isLargeFont: Boolean,
    first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier) -> Unit
) {
    if (isLargeFont) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
        ) {
            first(Modifier.fillMaxWidth())
            second(Modifier.fillMaxWidth())
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
        ) {
            first(Modifier.weight(1f))
            second(Modifier.weight(1f))
        }
    }
}

// ============================================================================
// Shared Header & Reusable Role / Status Components
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DashboardRoleHeader(
    profile: UserProfile?,
    roleIcon: ImageVector,
    roleLabel: String,
    roleBadgeContainerColor: Color,
    roleBadgeContentColor: Color,
    isSuperAdmin: Boolean,
    strings: AppStrings,
    onOpenNotifications: () -> Unit
) {
    val isEn = strings.isEnglish()
    val greeting = if (isEn) "Hello," else "Hola,"
    val displayName = profile?.displayName?.takeIf { it.isNotBlank() } ?: roleLabel

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
        ) {
            Text(
                text = greeting,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = displayName,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(Dimens.MicroGap))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
            ) {
                SemanticBadgeChip(
                    icon = roleIcon,
                    label = roleLabel,
                    containerColor = roleBadgeContainerColor,
                    contentColor = roleBadgeContentColor
                )
                if (isSuperAdmin) {
                    SemanticBadgeChip(
                        icon = Icons.Filled.VerifiedUser,
                        label = "Super Admin",
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }

        Spacer(Modifier.width(Dimens.ItemGap))

        IconButton(
            onClick = onOpenNotifications,
            modifier = Modifier.size(Dimens.MinTouchTarget)
        ) {
            Icon(
                imageVector = Icons.Filled.Notifications,
                contentDescription = strings.notifications,
                tint = MaterialTheme.colorScheme.onBackground
            )
        }
    }
}

@Composable
private fun SemanticBadgeChip(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = containerColor,
        contentColor = contentColor
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = Dimens.ItemGap,
                vertical = Dimens.MicroGap
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun SummaryMetricCard(
    label: String,
    value: String,
    icon: ImageVector,
    iconContainerColor: Color,
    iconTint: Color,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: (() -> Unit)? = null
) {
    val a11yLabel = "$label: $value"
    val cardModifier = modifier
        .heightIn(min = 104.dp)
        .then(
            if (onClick != null) {
                Modifier.minTouchTarget()
            } else {
                Modifier
            }
        )
        .merged(description = a11yLabel, role = if (onClick != null) Role.Button else null)

    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = cardModifier,
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            SummaryMetricCardBody(
                label = label,
                value = value,
                icon = icon,
                iconContainerColor = iconContainerColor,
                iconTint = iconTint,
                valueColor = valueColor
            )
        }
    } else {
        Card(
            modifier = cardModifier,
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            SummaryMetricCardBody(
                label = label,
                value = value,
                icon = icon,
                iconContainerColor = iconContainerColor,
                iconTint = iconTint,
                valueColor = valueColor
            )
        }
    }
}

@Composable
private fun SummaryMetricCardBody(
    label: String,
    value: String,
    icon: ImageVector,
    iconContainerColor: Color,
    iconTint: Color,
    valueColor: Color
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(Dimens.CardPadding),
        verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(Dimens.ItemGap))
            Surface(
                shape = CircleShape,
                color = iconContainerColor,
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
    }
}

@Composable
private fun ServiceStatusBadge(
    status: ServiceStatus,
    strings: AppStrings,
    modifier: Modifier = Modifier
) {
    val isEn = strings.isEnglish()
    val (icon, label, containerColor, contentColor) = when (status) {
        ServiceStatus.PENDING -> Quadruple(
            Icons.Filled.Schedule,
            if (isEn) "Pending" else "Pendiente",
            MaterialTheme.warningContainerColor,
            MaterialTheme.onWarningContainerColor
        )

        ServiceStatus.PENDING_QUOTE -> Quadruple(
            Icons.Filled.RequestQuote,
            if (isEn) "Pending quote" else "Por cotizar",
            MaterialTheme.warningContainerColor,
            MaterialTheme.onWarningContainerColor
        )

        ServiceStatus.QUOTED -> Quadruple(
            Icons.Filled.ReceiptLong,
            if (isEn) "Quoted" else "Cotizado",
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer
        )

        ServiceStatus.ACCEPTED -> Quadruple(
            Icons.Filled.Build,
            if (isEn) "Accepted" else "Aceptado",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )

        ServiceStatus.IN_TRANSIT -> Quadruple(
            Icons.Filled.DirectionsCar,
            if (isEn) "On the way" else "En camino",
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer
        )

        ServiceStatus.ARRIVED -> Quadruple(
            Icons.Filled.LocationOn,
            if (isEn) "Arrived" else "En sitio",
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer
        )

        ServiceStatus.COMPLETED -> Quadruple(
            Icons.Filled.CheckCircle,
            if (isEn) "Completed" else "Realizado",
            MaterialTheme.successContainerColor,
            MaterialTheme.onSuccessContainerColor
        )

        ServiceStatus.CANCELLED -> Quadruple(
            Icons.Filled.Cancel,
            if (isEn) "Cancelled" else "Cancelado",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer
        )
    }

    SemanticBadgeChip(
        icon = icon,
        label = label,
        containerColor = containerColor,
        contentColor = contentColor,
        modifier = modifier
    )
}

@Composable
private fun UserRoleBadge(
    role: UserRole,
    strings: AppStrings,
    modifier: Modifier = Modifier
) {
    val (icon, label, containerColor, contentColor) = when (role) {
        UserRole.ADMIN -> Quadruple(
            Icons.Filled.AdminPanelSettings,
            strings.roleAdmin,
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )

        UserRole.TECHNICIAN -> Quadruple(
            Icons.Filled.Build,
            strings.roleTechnician,
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer
        )

        UserRole.CLIENT -> Quadruple(
            Icons.Filled.Person,
            strings.roleClient,
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer
        )
    }

    SemanticBadgeChip(
        icon = icon,
        label = label,
        containerColor = containerColor,
        contentColor = contentColor,
        modifier = modifier
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SectionHeader(
    title: String,
    count: Int? = null,
    countIcon: ImageVector? = null,
    countContainerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    countContentColor: Color = MaterialTheme.colorScheme.onSurface
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
        verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() }
        )
        if (count != null && countIcon != null) {
            SemanticBadgeChip(
                icon = countIcon,
                label = count.toString(),
                containerColor = countContainerColor,
                contentColor = countContentColor
            )
        }
    }
}

// ============================================================================
// A) TECHNICIAN DASHBOARD
// ============================================================================

@Composable
private fun RequestTypeBadge(
    requestType: ServiceRequestType,
    isEn: Boolean,
    modifier: Modifier = Modifier
) {
    val (icon, label, containerColor, contentColor) = when (requestType) {
        ServiceRequestType.MAINTENANCE -> Quadruple(
            Icons.Filled.Build,
            if (isEn) "Maintenance" else "Mantenimiento",
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer
        )
        ServiceRequestType.QUOTATION -> Quadruple(
            Icons.Filled.RequestQuote,
            if (isEn) "Quotation" else "Cotización",
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer
        )
        ServiceRequestType.PRODUCT_SALE -> Quadruple(
            Icons.Filled.ShoppingBag,
            if (isEn) "Product sale" else "Venta de productos",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )
    }

    SemanticBadgeChip(
        icon = icon,
        label = label,
        containerColor = containerColor,
        contentColor = contentColor,
        modifier = modifier
    )
}

@Composable
private fun TechnicianDashboardContent(
    state: DashboardUiState,
    strings: AppStrings,
    onOpenNotifications: () -> Unit,
    onSelectJob: (ServiceOrder) -> Unit,
    onOpenMap: (String) -> Unit,
    onOpenTechQuote: (String) -> Unit,
    onOpenTechPos: (String) -> Unit
) {
    val isEn = strings.isEnglish()
    val isLargeFont = LocalDensity.current.fontScale >= 1.5f
    val completedLabel = if (isEn) strings.completedJobsTitle else "Trabajos realizados"
    val pendingSectionTitle = if (isEn) strings.pendingJobsTitle else "Trabajos pendientes por realizar"

    DashboardRoleHeader(
        profile = state.currentProfile,
        roleIcon = Icons.Filled.Build,
        roleLabel = strings.roleTechnician,
        roleBadgeContainerColor = MaterialTheme.colorScheme.primaryContainer,
        roleBadgeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        isSuperAdmin = false,
        strings = strings,
        onOpenNotifications = onOpenNotifications
    )

    // Grouped 2-Card Summary (stacks vertically at >= 150% font scale — Item 18)
    AdaptiveTwoColumnGroup(
        isLargeFont = isLargeFont,
        first = { mod ->
            SummaryMetricCard(
                label = strings.pendingJobsTitle,
                value = state.pendingJobs.size.toString(),
                icon = Icons.Filled.PendingActions,
                iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                iconTint = MaterialTheme.colorScheme.primary,
                modifier = mod
            )
        },
        second = { mod ->
            SummaryMetricCard(
                label = completedLabel,
                value = state.completedJobs.size.toString(),
                icon = Icons.Filled.TaskAlt,
                iconContainerColor = MaterialTheme.successContainerColor,
                iconTint = MaterialTheme.successColor,
                valueColor = MaterialTheme.successColor,
                modifier = mod
            )
        }
    )

    // Section 1: Trabajos pendientes por realizar
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)) {
        SectionHeader(
            title = pendingSectionTitle,
            count = state.pendingJobs.size,
            countIcon = Icons.Filled.PendingActions,
            countContainerColor = MaterialTheme.warningContainerColor,
            countContentColor = MaterialTheme.onWarningContainerColor
        )

        if (state.pendingJobs.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                EmptyState(
                    icon = Icons.Filled.PendingActions,
                    title = strings.pendingJobsTitle,
                    description = strings.noPendingJobs
                )
            }
        } else {
            state.pendingJobs.forEach { order ->
                TechnicianPendingJobCard(
                    order = order,
                    strings = strings,
                    onClick = { onSelectJob(order) },
                    onOpenMap = { onOpenMap(order.id) },
                    onOpenQuote = { onOpenTechQuote(order.id) },
                    onOpenPos = { onOpenTechPos(order.id) }
                )
            }
        }
    }

    // Section 2: Trabajos realizados
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)) {
        SectionHeader(
            title = completedLabel,
            count = state.completedJobs.size,
            countIcon = Icons.Filled.TaskAlt,
            countContainerColor = MaterialTheme.successContainerColor,
            countContentColor = MaterialTheme.onSuccessContainerColor
        )

        if (state.completedJobs.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                EmptyState(
                    icon = Icons.Filled.TaskAlt,
                    title = completedLabel,
                    description = strings.noCompletedJobs
                )
            }
        } else {
            state.completedJobs.forEach { order ->
                TechnicianCompletedJobCard(
                    order = order,
                    strings = strings
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TechnicianPendingJobCard(
    order: ServiceOrder,
    strings: AppStrings,
    onClick: () -> Unit,
    onOpenMap: () -> Unit,
    onOpenQuote: () -> Unit,
    onOpenPos: () -> Unit
) {
    val isEn = strings.isEnglish()
    val isActiveInRoute = order.status == ServiceStatus.ACCEPTED ||
        order.status == ServiceStatus.IN_TRANSIT ||
        order.status == ServiceStatus.ARRIVED
    val isPendingQuote = order.status == ServiceStatus.PENDING_QUOTE
    val isQuotedWaitingClient = order.status == ServiceStatus.QUOTED
    val tapHint = if (isEn) "View details" else "Ver contexto"
    val addressDisplay = order.fullAddress.ifBlank {
        if (isEn) "Address pending quote approval" else "Dirección pendiente al aprobar cotización"
    }

    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .minTouchTarget()
            .semantics(mergeDescendants = true) {
                contentDescription = "${order.clientName}. ${order.problemDescription}. ${order.address}. ${order.dateLabel}. $tapHint"
            },
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = order.clientName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Dimens.MicroGap),
                    verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                ) {
                    RequestTypeBadge(requestType = order.requestType, isEn = isEn)
                    ServiceStatusBadge(status = order.status, strings = strings)
                }
            }

            Text(
                text = order.problemDescription,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
            ) {
                Icon(
                    imageVector = Icons.Filled.Place,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = addressDisplay,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CalendarToday,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = order.dateLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                ) {
                    Text(
                        text = tapHint,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (isPendingQuote) {
                Button(
                    onClick = onOpenQuote,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Dimens.MinTouchTarget)
                ) {
                    Icon(
                        imageVector = Icons.Filled.RequestQuote,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(Dimens.ItemGap))
                    Text(
                        text = if (isEn) "Build quotation" else "Cotizar solicitud",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else if (isQuotedWaitingClient) {
                OutlinedButton(
                    onClick = onOpenQuote,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Dimens.MinTouchTarget)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ReceiptLong,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(Dimens.ItemGap))
                    Text(
                        text = if (isEn) {
                            "Edit quote · ${Money.ofCop(order.quotedTotalCop).toDisplayString()}"
                        } else {
                            "Editar cotización · ${Money.ofCop(order.quotedTotalCop).toDisplayString()}"
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else if (isActiveInRoute) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                ) {
                    OutlinedButton(
                        onClick = onOpenMap,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Dimens.MinTouchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Map,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(Dimens.ItemGap))
                        Text(text = strings.viewRoute, fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = onOpenPos,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Dimens.MinTouchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ReceiptLong,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(Dimens.ItemGap))
                        Text(
                            text = if (isEn) "POS Invoice & Complete" else "Factura POS y finalizar",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TechnicianCompletedJobCard(
    order: ServiceOrder,
    strings: AppStrings
) {
    val paidText = Money.ofCop(order.paidAmountCop).toDisplayString()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .merged(
                description = "${order.clientName}. ${order.problemDescription}. ${order.dateLabel}. $paidText",
                role = null
            ),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.successColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = order.clientName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                ServiceStatusBadge(status = ServiceStatus.COMPLETED, strings = strings)
            }

            Text(
                text = order.problemDescription,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CalendarToday,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = order.dateLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (order.paidAmountCop > 0L) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Payments,
                            contentDescription = null,
                            tint = MaterialTheme.successColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = paidText,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.successColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TechnicianJobDetailDialog(
    order: ServiceOrder,
    isUpdating: Boolean,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onRequestCancel: () -> Unit,
    onAccept: () -> Unit
) {
    val isEn = strings.isEnglish()
    val scrollState = rememberScrollState()
    val acceptLabel = when (order.status) {
        ServiceStatus.PENDING_QUOTE -> if (isEn) "Quote" else "Cotizar"
        ServiceStatus.QUOTED -> if (isEn) "Edit quote" else "Editar"
        ServiceStatus.PENDING -> strings.accept
        else -> strings.viewRoute
    }

    AlertDialog(
        onDismissRequest = { if (!isUpdating) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.extraLarge,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                ) {
                    Text(
                        text = order.clientName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    ServiceStatusBadge(status = order.status, strings = strings)
                }
                IconButton(
                    onClick = onDismiss,
                    enabled = !isUpdating,
                    modifier = Modifier.size(Dimens.MinTouchTarget)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = strings.close,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
            ) {
                // Contexto completo del problema reportado por el cliente
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(Dimens.CardGap),
                        verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ReportProblem,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = strings.jobProblemContext,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Text(
                            text = order.problemDescription,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (order.quoteItems.isNotEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(Dimens.CardGap),
                            verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                        ) {
                            Text(
                                text = if (isEn) "Requested items (${order.quoteItems.size})" else "Ítems solicitados (${order.quoteItems.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            order.quoteItems.forEach { item ->
                                Text(
                                    text = "• ${item.title}: ${item.summary}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                LabeledIconDetailRow(
                    icon = Icons.Filled.Place,
                    label = strings.addressLabel,
                    value = order.fullAddress.ifBlank {
                        if (isEn) "Pending client quote approval" else "Pendiente al aprobar cotización"
                    }
                )
                LabeledIconDetailRow(
                    icon = Icons.Filled.CalendarToday,
                    label = strings.dateLabel,
                    value = order.dateLabel
                )
                if (order.paidAmountCop > 0L) {
                    LabeledIconDetailRow(
                        icon = Icons.Filled.Payments,
                        label = if (strings.isEnglish()) "Service fee" else "Valor del servicio",
                        value = Money.ofCop(order.paidAmountCop).toDisplayString()
                    )
                }
            }
        },
        confirmButton = {
            val isLargeFont = LocalDensity.current.fontScale >= 1.5f
            AdaptiveTwoColumnGroup(
                isLargeFont = isLargeFont,
                first = { mod ->
                    OutlinedButton(
                        onClick = onRequestCancel,
                        enabled = !isUpdating,
                        modifier = mod.heightIn(min = Dimens.MinTouchTarget),
                        contentPadding = PaddingValues(
                            horizontal = Dimens.ItemGap,
                            vertical = Dimens.ItemGap
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(Dimens.MicroGap))
                        Text(
                            text = strings.cancel,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                },
                second = { mod ->
                    Button(
                        onClick = onAccept,
                        enabled = !isUpdating,
                        modifier = mod.heightIn(min = Dimens.MinTouchTarget),
                        contentPadding = PaddingValues(
                            horizontal = Dimens.ItemGap,
                            vertical = Dimens.ItemGap
                        ),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        if (isUpdating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(
                                imageVector = if (order.status == ServiceStatus.PENDING) {
                                    Icons.Filled.Check
                                } else {
                                    Icons.Filled.Map
                                },
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(Dimens.MicroGap))
                            Text(
                                text = acceptLabel,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            )
        }
    )
}

// ============================================================================
// B) ADMIN DASHBOARD
// ============================================================================

@Composable
private fun AdminDashboardContent(
    state: DashboardUiState,
    strings: AppStrings,
    onOpenNotifications: () -> Unit,
    onOpenCreateUser: () -> Unit,
    onOpenUserManagement: () -> Unit,
    onOpenTransferSuperAdmin: () -> Unit
) {
    val isEn = strings.isEnglish()
    val isLargeFont = LocalDensity.current.fontScale >= 1.5f
    val totalUsersCount = state.allUsers.size
    val activeUsersCount = state.allUsers.count { it.isActive }
    val recentUsers = state.allUsers.take(4)

    DashboardRoleHeader(
        profile = state.currentProfile,
        roleIcon = Icons.Filled.AdminPanelSettings,
        roleLabel = strings.roleAdmin,
        roleBadgeContainerColor = MaterialTheme.colorScheme.primaryContainer,
        roleBadgeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        isSuperAdmin = state.isSuperAdmin,
        strings = strings,
        onOpenNotifications = onOpenNotifications
    )

    // Grouped 2-Card KPI (stacks vertically at >= 150% font scale — Item 18)
    AdaptiveTwoColumnGroup(
        isLargeFont = isLargeFont,
        first = { mod ->
            SummaryMetricCard(
                label = strings.totalUsers,
                value = totalUsersCount.toString(),
                icon = Icons.Filled.Groups,
                iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                iconTint = MaterialTheme.colorScheme.primary,
                modifier = mod,
                onClick = onOpenUserManagement
            )
        },
        second = { mod ->
            SummaryMetricCard(
                label = strings.activeUsers,
                value = activeUsersCount.toString(),
                icon = Icons.Filled.VerifiedUser,
                iconContainerColor = MaterialTheme.successContainerColor,
                iconTint = MaterialTheme.successColor,
                valueColor = MaterialTheme.successColor,
                modifier = mod,
                onClick = onOpenUserManagement
            )
        }
    )

    // Grouped 4-Card User Management Action Grid (2x2 -> 1x4 at >= 150% font scale — Item 18)
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)) {
        SectionHeader(title = strings.usersDashboardTitle)

        AdaptiveTwoColumnGroup(
            isLargeFont = isLargeFont,
            first = { mod ->
                AdminActionCard(
                    title = strings.createUser,
                    subtitle = if (isEn) "Register new account" else "Alta de nuevo perfil",
                    icon = Icons.Filled.PersonAdd,
                    iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    iconTint = MaterialTheme.colorScheme.primary,
                    modifier = mod,
                    onClick = onOpenCreateUser
                )
            },
            second = { mod ->
                AdminActionCard(
                    title = if (isEn) strings.listUsers else "Listar usuarios",
                    subtitle = if (isEn) "Browse directory" else "Consultar directorio",
                    icon = Icons.Filled.Groups,
                    iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = mod,
                    onClick = onOpenUserManagement
                )
            }
        )

        AdaptiveTwoColumnGroup(
            isLargeFont = isLargeFont,
            first = { mod ->
                AdminActionCard(
                    title = if (isEn) strings.editUser else "Actualizar usuario",
                    subtitle = if (isEn) "Roles and details" else "Roles y datos",
                    icon = Icons.Filled.ManageAccounts,
                    iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = mod,
                    onClick = onOpenUserManagement
                )
            },
            second = { mod ->
                AdminActionCard(
                    title = strings.deleteUser,
                    subtitle = if (isEn) "Revoke access" else "Revocar acceso",
                    icon = Icons.Filled.PersonRemove,
                    iconContainerColor = MaterialTheme.colorScheme.errorContainer,
                    iconTint = MaterialTheme.colorScheme.error,
                    modifier = mod,
                    onClick = onOpenUserManagement
                )
            }
        )
    }

    // Dedicated Super Admin Transfer Card (only if isSuperAdmin)
    if (state.isSuperAdmin) {
        Card(
            onClick = onOpenTransferSuperAdmin,
            modifier = Modifier
                .fillMaxWidth()
                .minTouchTarget()
                .semantics(mergeDescendants = true) {
                    contentDescription = strings.transferSuperAdmin
                },
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(Dimens.CardPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(Dimens.AvatarMedium)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.SwapHoriz,
                            contentDescription = null,
                            modifier = Modifier.size(Dimens.IconSize)
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                ) {
                    Text(
                        text = strings.transferSuperAdmin,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isEn) {
                            "Delegate Super Admin ownership to another verified administrator"
                        } else {
                            "Cede los permisos de Super Admin a otro administrador verificado"
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier.size(Dimens.IconSize)
                )
            }
        }
    }

    // Quick Preview List of Recent Users (first 4)
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isEn) "Recent users" else "Usuarios recientes",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() }
            )
            Spacer(Modifier.width(Dimens.ItemGap))
            TextButton(
                onClick = onOpenUserManagement,
                modifier = Modifier.heightIn(min = Dimens.MinTouchTarget)
            ) {
                Text(
                    text = if (isEn) "See all" else "Ver todos",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        if (recentUsers.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                EmptyState(
                    icon = Icons.Filled.Groups,
                    title = strings.listUsers,
                    description = if (isEn) {
                        "No registered users found yet."
                    } else {
                        "Aún no hay usuarios registrados para mostrar."
                    },
                    actionLabel = strings.createUser,
                    onAction = onOpenCreateUser
                )
            }
        } else {
            recentUsers.forEach { user ->
                AdminUserPreviewCard(
                    user = user,
                    strings = strings,
                    onClick = onOpenUserManagement
                )
            }
        }
    }
}

@Composable
private fun AdminActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconContainerColor: Color,
    iconTint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 112.dp)
            .minTouchTarget()
            .semantics(mergeDescendants = true) {
                contentDescription = "$title. $subtitle"
            },
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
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
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminUserPreviewCard(
    user: UserProfile,
    strings: AppStrings,
    onClick: () -> Unit
) {
    val isEn = strings.isEnglish()
    val roleLabel = when (user.role) {
        UserRole.ADMIN -> strings.roleAdmin
        UserRole.TECHNICIAN -> strings.roleTechnician
        UserRole.CLIENT -> strings.roleClient
    }
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .minTouchTarget()
            .semantics(mergeDescendants = true) {
                contentDescription = "${user.displayName}, ${user.email}, $roleLabel"
            },
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardGap),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
        ) {
            AvatarCircle(
                initials = user.initials,
                contentDescription = null,
                size = Dimens.AvatarMedium,
                textStyle = MaterialTheme.typography.titleSmall
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
            ) {
                Text(
                    text = user.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = user.email,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                    verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                ) {
                    UserRoleBadge(role = user.role, strings = strings)
                    if (!user.isActive) {
                        SemanticBadgeChip(
                            icon = Icons.Filled.Cancel,
                            label = if (isEn) "Inactive" else "Inactivo",
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ============================================================================
// C) CLIENT DASHBOARD
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClientDashboardContent(
    state: DashboardUiState,
    strings: AppStrings,
    onOpenNotifications: () -> Unit,
    onOpenClientRequest: (ServiceRequestType) -> Unit,
    onOpenMap: (String) -> Unit,
    onRequestAcceptQuote: (ServiceOrder) -> Unit,
    onRequestRejectQuote: (ServiceOrder) -> Unit
) {
    val isEn = strings.isEnglish()
    val isLargeFont = LocalDensity.current.fontScale >= 1.5f
    var isContractedExpanded by rememberSaveable { mutableStateOf(true) }

    val activeCount = state.contractedJobs.count {
        it.status == ServiceStatus.PENDING ||
            it.status == ServiceStatus.PENDING_QUOTE ||
            it.status == ServiceStatus.QUOTED ||
            it.status == ServiceStatus.ACCEPTED ||
            it.status == ServiceStatus.IN_TRANSIT ||
            it.status == ServiceStatus.ARRIVED
    }
    val completedCount = state.contractedJobs.count { it.status == ServiceStatus.COMPLETED }
    val featuredCardTitle = if (isEn) strings.contractedJobsTitle else "Mis solicitudes y servicios"
    val expandStateDesc = if (isContractedExpanded) {
        if (isEn) "Expanded" else "Expandido"
    } else {
        if (isEn) "Collapsed" else "Contraído"
    }

    DashboardRoleHeader(
        profile = state.currentProfile,
        roleIcon = Icons.Filled.Person,
        roleLabel = strings.roleClient,
        roleBadgeContainerColor = MaterialTheme.colorScheme.secondaryContainer,
        roleBadgeContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        isSuperAdmin = false,
        strings = strings,
        onOpenNotifications = onOpenNotifications
    )

    // Grouped 2-Card Client Summary (stacks vertically at >= 150% font scale — Item 18)
    AdaptiveTwoColumnGroup(
        isLargeFont = isLargeFont,
        first = { mod ->
            SummaryMetricCard(
                label = if (isEn) "Active services" else "En curso",
                value = activeCount.toString(),
                icon = Icons.Filled.DirectionsCar,
                iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                iconTint = MaterialTheme.colorScheme.primary,
                modifier = mod
            )
        },
        second = { mod ->
            SummaryMetricCard(
                label = if (isEn) "Completed" else "Completados",
                value = completedCount.toString(),
                icon = Icons.Filled.CheckCircle,
                iconContainerColor = MaterialTheme.successContainerColor,
                iconTint = MaterialTheme.successColor,
                valueColor = MaterialTheme.successColor,
                modifier = mod
            )
        }
    )

    // Menú principal de 3 categorías para el Cliente: Mantenimiento, Cotización y Venta de productos
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)) {
        SectionHeader(
            title = if (isEn) "Request a service or purchase" else "¿Qué deseas solicitar hoy?"
        )

        ClientQuickMenuCard(
            title = if (isEn) "Maintenance service" else "Servicio de mantenimiento",
            subtitle = if (isEn) {
                "Labor, equipment replacement & materials on site"
            } else {
                "Mano de obra, cambio de equipos/accesorios y materiales"
            },
            icon = Icons.Filled.Build,
            iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
            onClick = { onOpenClientRequest(ServiceRequestType.MAINTENANCE) }
        )

        ClientQuickMenuCard(
            title = if (isEn) "Quotation" else "Cotización",
            subtitle = if (isEn) {
                "Cameras, EZVIZ Wi-Fi, alarms, TP-Link/Hikvision network & LED lamps"
            } else {
                "Cámaras, EZVIZ Wi-Fi, alarmas, red TP-Link/Hikvision y lámparas LED"
            },
            icon = Icons.Filled.RequestQuote,
            iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
            iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
            onClick = { onOpenClientRequest(ServiceRequestType.QUOTATION) }
        )

        ClientQuickMenuCard(
            title = if (isEn) "Product sales" else "Venta de productos",
            subtitle = if (isEn) {
                "WD Purple hard drives (1TB-8TB), cameras, DVRs (1-yr warranty) & more"
            } else {
                "Discos WD Purple (1TB-8TB), cámaras, DVR (garantía 1 año) y más"
            },
            icon = Icons.Filled.ShoppingBag,
            iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
            iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
            onClick = { onOpenClientRequest(ServiceRequestType.PRODUCT_SALE) }
        )
    }

    // Featured Card — Trabajos contratados (toggles full ordered list of paid/contracted jobs)
    Card(
        onClick = { isContractedExpanded = !isContractedExpanded },
        modifier = Modifier
            .fillMaxWidth()
            .minTouchTarget()
            .semantics(mergeDescendants = true) {
                contentDescription = "$featuredCardTitle, ${state.contractedJobs.size}"
                stateDescription = expandStateDesc
            },
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(Dimens.AvatarMedium)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.WorkHistory,
                            contentDescription = null,
                            modifier = Modifier.size(Dimens.IconSize)
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                ) {
                    Text(
                        text = featuredCardTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = strings.contractedJobsSubtitle,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Icon(
                    imageVector = if (isContractedExpanded) {
                        Icons.Filled.ExpandLess
                    } else {
                        Icons.Filled.ExpandMore
                    },
                    contentDescription = null,
                    modifier = Modifier.size(Dimens.IconSize)
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
            ) {
                SemanticBadgeChip(
                    icon = Icons.Filled.ReceiptLong,
                    label = if (isEn) {
                        "${state.contractedJobs.size} paid orders"
                    } else {
                        "${state.contractedJobs.size} trabajos pagados"
                    },
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
                if (activeCount > 0) {
                    SemanticBadgeChip(
                        icon = Icons.Filled.DirectionsCar,
                        label = strings.trackingActive,
                        containerColor = MaterialTheme.successContainerColor,
                        contentColor = MaterialTheme.onSuccessContainerColor
                    )
                }
            }
        }
    }

    // Expandable Ordered List of Paid / Contracted Jobs
    AnimatedVisibility(
        visible = isContractedExpanded,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)) {
            SectionHeader(
                title = strings.paidJobsHistory,
                count = state.contractedJobs.size,
                countIcon = Icons.Filled.ReceiptLong
            )

            if (state.contractedJobs.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    EmptyState(
                        icon = Icons.Filled.ReceiptLong,
                        title = featuredCardTitle,
                        description = strings.noContractedJobs
                    )
                }
            } else {
                state.contractedJobs.forEach { order ->
                    ClientContractedJobCard(
                        order = order,
                        strings = strings,
                        onOpenMap = { onOpenMap(order.id) },
                        onAcceptQuote = { onRequestAcceptQuote(order) },
                        onRejectQuote = { onRequestRejectQuote(order) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ClientQuickMenuCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconContainerColor: Color,
    iconTint: Color,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .minTouchTarget()
            .semantics(mergeDescendants = true) {
                contentDescription = "$title. $subtitle"
            },
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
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
                        tint = iconTint,
                        modifier = Modifier.size(Dimens.IconSize)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClientContractedJobCard(
    order: ServiceOrder,
    strings: AppStrings,
    onOpenMap: () -> Unit,
    onAcceptQuote: () -> Unit,
    onRejectQuote: () -> Unit
) {
    val isEn = strings.isEnglish()
    val isActiveForTracking = order.status == ServiceStatus.ACCEPTED ||
        order.status == ServiceStatus.IN_TRANSIT ||
        order.status == ServiceStatus.ARRIVED
    val isQuotedReadyForDecision = order.status == ServiceStatus.QUOTED

    val technicianDisplay = order.technicianName.ifBlank {
        if (isEn) "Pending assignment" else "Por asignar"
    }
    val mapButtonLabel = if (isEn) strings.trackTechnician else "Ver técnico en mapa"
    val displayedPrice = when {
        order.paidAmountCop > 0L -> order.paidAmountCop
        order.quotedTotalCop > 0L -> order.quotedTotalCop
        else -> 0L
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isQuotedReadyForDecision) 2.dp else 1.dp,
            color = if (isQuotedReadyForDecision) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
        ) {
            // Encabezado: tipo + estado semántico + valor
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Dimens.MicroGap),
                    verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                ) {
                    RequestTypeBadge(requestType = order.requestType, isEn = isEn)
                    ServiceStatusBadge(status = order.status, strings = strings)
                }
                if (displayedPrice > 0L) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Payments,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = Money.ofCop(displayedPrice).toDisplayString(),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Filas ordenadas: Detalle, Dirección (si existe), Fecha, Técnico asignado
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .merged(
                        description = "${strings.problemReportedLabel}: ${order.problemDescription}. " +
                            "${strings.dateLabel}: ${order.dateLabel}. " +
                            "${strings.assignedTechnicianLabel}: $technicianDisplay",
                        role = null
                    ),
                verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
            ) {
                LabeledIconDetailRow(
                    icon = Icons.Filled.ReportProblem,
                    label = if (isEn) strings.problemReportedLabel else "Detalle de la solicitud",
                    value = order.problemDescription.ifBlank { "—" }
                )
                if (order.fullAddress.isNotBlank()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    LabeledIconDetailRow(
                        icon = Icons.Filled.Place,
                        label = strings.addressLabel,
                        value = order.fullAddress
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                LabeledIconDetailRow(
                    icon = Icons.Filled.CalendarToday,
                    label = strings.dateLabel,
                    value = order.dateLabel.ifBlank { "—" }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                LabeledIconDetailRow(
                    icon = Icons.Filled.Engineering,
                    label = strings.assignedTechnicianLabel,
                    value = technicianDisplay
                )
            }

            // Desglose y decisión cuando el técnico ya envió la cotización (QUOTED)
            if (isQuotedReadyForDecision) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(Dimens.CardGap),
                        verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                    ) {
                        Text(
                            text = if (isEn) "Technician quotation ready" else "Cotización lista para tu aprobación",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        order.invoiceItems.forEach { line ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${line.quantity}× ${line.productName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = Money.ofCop(line.lineTotalCop).toDisplayString(),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        if (order.laborCostCop > 0L) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (isEn) "Labor" else "Mano de obra",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = Money.ofCop(order.laborCostCop).toDisplayString(),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        if (order.quoteNotes.isNotBlank()) {
                            Text(
                                text = order.quoteNotes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isEn) "Quoted total" else "Total cotizado",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = Money.ofCop(order.quotedTotalCop).toDisplayString(),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                val isLargeFont = LocalDensity.current.fontScale >= 1.5f
                AdaptiveTwoColumnGroup(
                    isLargeFont = isLargeFont,
                    first = { mod ->
                        OutlinedButton(
                            onClick = onRejectQuote,
                            modifier = mod.heightIn(min = Dimens.MinTouchTarget),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(Dimens.MicroGap))
                            Text(
                                text = if (isEn) "Reject" else "Rechazar",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    },
                    second = { mod ->
                        Button(
                            onClick = onAcceptQuote,
                            modifier = mod.heightIn(min = Dimens.MinTouchTarget)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(Dimens.MicroGap))
                            Text(
                                text = if (isEn) "Accept" else "Aceptar",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                )
            }

            // Botón de seguimiento en mapa si el trabajo está activo
            if (isActiveForTracking) {
                Button(
                    onClick = onOpenMap,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Dimens.MinTouchTarget),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.Map,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(Dimens.ItemGap))
                    Text(
                        text = mapButtonLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun AcceptQuoteAddressDialog(
    order: ServiceOrder,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (address: String, neighborhood: String, clientLocation: GeoPoint?) -> Unit
) {
    var address by remember(order.id) { mutableStateOf(order.address) }
    var neighborhood by remember(order.id) { mutableStateOf(order.neighborhood) }
    var selectedLocation by remember(order.id) {
        mutableStateOf(order.clientLocation.takeIf { it.lat != 0.0 || it.lng != 0.0 })
    }
    var addressError by remember { mutableStateOf<String?>(null) }
    var neighborhoodError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.extraLarge,
        title = {
            Text(
                text = "Aceptar cotización",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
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
                    text = "Total aprobado: ${Money.ofCop(order.quotedTotalCop).toDisplayString()}. " +
                        "Ingresa tu dirección y barrio o condominio para que el mapa trace la ruta de llegada al técnico.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                M3TextField(
                    value = address,
                    onValueChange = {
                        address = it
                        addressError = null
                    },
                    label = "Dirección de residencia",
                    isError = addressError != null,
                    errorMessage = addressError,
                    supportingText = "Ej. Calle 15 #8-24",
                    enabled = !isSubmitting
                )
                M3TextField(
                    value = neighborhood,
                    onValueChange = {
                        neighborhood = it
                        neighborhoodError = null
                    },
                    label = "Barrio o condominio",
                    isError = neighborhoodError != null,
                    errorMessage = neighborhoodError,
                    supportingText = "Ej. Barrio Centro / Conj. Los Robles",
                    enabled = !isSubmitting
                )
                LocationPinPickerMap(
                    selectedLocation = selectedLocation,
                    onLocationSelected = { selectedLocation = it },
                    mapHeight = 190.dp,
                    enabled = !isSubmitting
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val a = address.trim()
                    val n = neighborhood.trim()
                    addressError = if (a.isBlank()) "La dirección es obligatoria." else null
                    neighborhoodError = if (n.isBlank()) "El barrio o condominio es obligatorio." else null
                    if (addressError == null && neighborhoodError == null) {
                        onConfirm(a, n, selectedLocation)
                    }
                },
                enabled = !isSubmitting,
                modifier = Modifier.heightIn(min = Dimens.MinTouchTarget)
            ) {
                Text(text = "Confirmar y enviar", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting,
                modifier = Modifier.heightIn(min = Dimens.MinTouchTarget)
            ) {
                Text(text = "Cancelar")
            }
        }
    )
}

@Composable
private fun LabeledIconDetailRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(top = Dimens.MicroGap)
                .size(18.dp)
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
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

// ============================================================================
// Private Utilities
// ============================================================================

private fun AppStrings.isEnglish(): Boolean = this == EnglishStrings

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
