package com.vanvault.android.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vanvault.android.domain.model.Product
import com.vanvault.android.domain.model.StockStatus
import com.vanvault.android.domain.model.UserRole
import com.vanvault.android.ui.components.ConfirmActionDialog
import com.vanvault.android.ui.components.EmptyState
import com.vanvault.android.ui.components.NavItem
import com.vanvault.android.ui.components.OfflineBanner
import com.vanvault.android.ui.components.RoleGate
import com.vanvault.android.ui.components.SkeletonProductList
import com.vanvault.android.ui.components.VanVaultBottomNavBar
import com.vanvault.android.ui.i18n.AppStrings
import com.vanvault.android.ui.i18n.LocalAppStrings
import com.vanvault.android.ui.theme.Dimens
import com.vanvault.android.ui.theme.onSuccessColor
import com.vanvault.android.ui.theme.onSuccessContainerColor
import com.vanvault.android.ui.theme.onWarningColor
import com.vanvault.android.ui.theme.onWarningContainerColor
import com.vanvault.android.ui.theme.successColor
import com.vanvault.android.ui.theme.successContainerColor
import com.vanvault.android.ui.theme.warningColor
import com.vanvault.android.ui.theme.warningContainerColor
import com.vanvault.android.ui.util.A11y.merged
import com.vanvault.android.ui.util.rememberIsOnline
import com.vanvault.android.ui.viewmodel.InventoryEffect
import com.vanvault.android.ui.viewmodel.InventoryViewModel
import com.vanvault.android.ui.viewmodel.StockFilter

/**
 * Pantalla de Inventario (Material Design 3 + RBAC + WCAG 2.2 AA).
 *
 * - Control de acceso basado en rol vía [RoleGate] (solo ADMIN y TECHNICIAN
 *   ven el FAB de gestión y pueden editar o eliminar productos).
 * - Filtros de stock con [FilterChip] nativo de M3 e íconos semánticos (Ítem 19).
 * - Tarjetas de producto con icono + texto + color semántico (independencia del color)
 *   y soporte para long-press -> [ConfirmActionDialog] -> Snackbar Undo (Ítem 13).
 * - Layout adaptable al 200% de fuente con [LazyColumn] y [FlowRow] (Ítem 18).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InventoryScreen(
    onNavigate: (NavItem) -> Unit = {},
    onAddProductClick: () -> Unit = {},
    onEditProductClick: () -> Unit = {},
    onDeleteProductClick: () -> Unit = {},
    onEditProductById: (String) -> Unit = { onEditProductClick() },
    viewModel: InventoryViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val currentStrings by rememberUpdatedState(strings)
    val keyboardController = LocalSoftwareKeyboardController.current
    val searchFocusRequester = remember { FocusRequester() }

    var fabExpanded by remember { mutableStateOf(false) }
    val isOnline by rememberIsOnline()

    val snackbarHostState = remember { SnackbarHostState() }
    var productPendingDelete by remember { mutableStateOf<Product?>(null) }

    LaunchedEffect(state.isSearchActive) {
        if (state.isSearchActive) {
            searchFocusRequester.requestFocus()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is InventoryEffect.Deleted -> {
                    val result = snackbarHostState.showSnackbar(
                        message = "${currentStrings.productDeleted}: ${effect.product.name}",
                        actionLabel = currentStrings.undo,
                        withDismissAction = true,
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.onRestoreProduct(effect.product)
                    }
                }
                is InventoryEffect.MigrationCompleted -> {
                    snackbarHostState.showSnackbar(
                        message = "Inventario normalizado (${effect.normalizedNamesCount} textos) y ${effect.totalProducts} productos actualizados a 10 und.",
                        withDismissAction = true,
                        duration = SnackbarDuration.Long
                    )
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            if (state.isSearchActive) {
                TopAppBar(
                    title = {
                        TextField(
                            value = state.searchQuery,
                            onValueChange = viewModel::onSearchQueryChange,
                            placeholder = {
                                Text(
                                    text = strings.searchProductHint,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(searchFocusRequester),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = { keyboardController?.hide() }
                            ),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.background,
                                unfocusedContainerColor = MaterialTheme.colorScheme.background,
                                focusedIndicatorColor = MaterialTheme.colorScheme.background,
                                unfocusedIndicatorColor = MaterialTheme.colorScheme.background
                            )
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                keyboardController?.hide()
                                viewModel.onSearchActiveChange(false)
                            },
                            modifier = Modifier.size(Dimens.MinTouchTarget)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = strings.back
                            )
                        }
                    },
                    actions = {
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
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                        actionIconContentColor = MaterialTheme.colorScheme.onBackground
                    )
                )
            } else {
                TopAppBar(
                    title = {
                        Text(
                            text = strings.inventoryTitle,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.headlineSmall
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = { viewModel.onSearchActiveChange(true) },
                            modifier = Modifier.size(Dimens.MinTouchTarget)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = strings.search
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                        actionIconContentColor = MaterialTheme.colorScheme.onBackground
                    )
                )
            }
        },
        bottomBar = {
            VanVaultBottomNavBar(
                currentRoute = NavItem.INVENTORY,
                onNavigate = onNavigate,
                userRole = state.currentRole
            )
        },
        floatingActionButton = {
            RoleGate(
                allowedRoles = setOf(UserRole.ADMIN, UserRole.TECHNICIAN),
                currentRole = state.currentRole
            ) {
                Column(horizontalAlignment = Alignment.End) {
                    AnimatedVisibility(
                        visible = fabExpanded,
                        enter = fadeIn() + slideInVertically(initialOffsetY = { 50 }),
                        exit = fadeOut() + slideOutVertically(targetOffsetY = { 50 })
                    ) {
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(Dimens.CardGap),
                            modifier = Modifier.padding(bottom = Dimens.FieldGap)
                        ) {
                            FabOption(
                                text = strings.addProduct,
                                icon = Icons.Filled.Add,
                                onClick = {
                                    fabExpanded = false
                                    onAddProductClick()
                                }
                            )
                            FabOption(
                                text = strings.editProduct,
                                icon = Icons.Filled.Edit,
                                onClick = {
                                    fabExpanded = false
                                    onEditProductClick()
                                }
                            )
                            FabOption(
                                text = strings.deleteProduct,
                                icon = Icons.Filled.Delete,
                                onClick = {
                                    fabExpanded = false
                                    onDeleteProductClick()
                                }
                            )
                        }
                    }

                    FloatingActionButton(
                        onClick = { fabExpanded = !fabExpanded },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = MaterialTheme.shapes.large
                    ) {
                        Icon(
                            imageVector = if (fabExpanded) Icons.Filled.Close else Icons.Filled.Add,
                            contentDescription = if (fabExpanded) strings.close else strings.addProduct,
                            modifier = Modifier.size(Dimens.IconSize)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (state.isSearching && !state.isLoading) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(Dimens.MicroGap),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                )
            }

            when {
                state.isLoading || state.isSearching -> {
                    SkeletonProductList(
                        modifier = Modifier.padding(Dimens.HorizontalPadding),
                        itemCount = 5
                    )
                }

                state.allProducts.isEmpty() && !state.isSearchActive -> {
                    val canManage = state.currentRole.canManageInventory
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(Dimens.HorizontalPadding),
                        verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
                    ) {
                        item(key = "empty_offline_banner") {
                            OfflineBanner(
                                isOnline = isOnline,
                                onRetry = viewModel::onRefresh
                            )
                        }
                        item(key = "empty_inventory_state") {
                            if (state.loadTimedOut) {
                                EmptyState(
                                    icon = Icons.Filled.Close,
                                    title = strings.loadErrorTitle,
                                    description = strings.offlineSubtitle,
                                    actionLabel = strings.retry,
                                    onAction = viewModel::onRefresh
                                )
                            } else {
                                EmptyState(
                                    icon = Icons.Filled.Inventory2,
                                    title = strings.emptyInventoryTitle,
                                    description = strings.emptyInventoryDesc,
                                    actionLabel = if (canManage) strings.addProduct else null,
                                    onAction = if (canManage) onAddProductClick else null
                                )
                            }
                        }
                    }
                }

                else -> {
                    val canManage = state.currentRole.canManageInventory
                    PullToRefreshBox(
                        isRefreshing = state.isRefreshing,
                        onRefresh = { viewModel.onRefresh() },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(Dimens.HorizontalPadding),
                            verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
                        ) {
                            item(key = "offline_banner") {
                                OfflineBanner(
                                    isOnline = isOnline,
                                    modifier = Modifier.padding(bottom = Dimens.MicroGap),
                                    onRetry = viewModel::onRefresh
                                )
                            }

                            if (!state.isSearchActive) {
                                item(key = "filter_chips") {
                                    FlowRow(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = Dimens.MicroGap),
                                        horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                                        verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                                    ) {
                                        StockFilterChip(
                                            filter = StockFilter.AVAILABLE,
                                            currentFilter = state.filter,
                                            count = state.countFor(StockStatus.AVAILABLE),
                                            onClick = { viewModel.onFilterChange(StockFilter.AVAILABLE) }
                                        )
                                        StockFilterChip(
                                            filter = StockFilter.LOW_STOCK,
                                            currentFilter = state.filter,
                                            count = state.countFor(StockStatus.LOW_STOCK),
                                            onClick = { viewModel.onFilterChange(StockFilter.LOW_STOCK) }
                                        )
                                        StockFilterChip(
                                            filter = StockFilter.OUT_OF_STOCK,
                                            currentFilter = state.filter,
                                            count = state.countFor(StockStatus.OUT_OF_STOCK),
                                            onClick = { viewModel.onFilterChange(StockFilter.OUT_OF_STOCK) }
                                        )
                                        StockFilterChip(
                                            filter = StockFilter.ALL,
                                            currentFilter = state.filter,
                                            count = state.allProducts.size,
                                            onClick = { viewModel.onFilterChange(StockFilter.ALL) }
                                        )
                                    }
                                }
                            }

                            if (state.visibleProducts.isEmpty()) {
                                item(key = "empty_filtered") {
                                    val isSearchEmpty = state.isSearchActive && state.searchQuery.isNotBlank()
                                    if (isSearchEmpty) {
                                        EmptyState(
                                            icon = Icons.Filled.Search,
                                            title = strings.noResultsTitle,
                                            description = "\"${state.searchQuery}\"",
                                            actionLabel = strings.close,
                                            onAction = { viewModel.onSearchQueryChange("") }
                                        )
                                    } else {
                                        EmptyState(
                                            icon = Icons.Filled.Inventory2,
                                            title = strings.noResultsTitle,
                                            description = strings.emptyInventoryDesc,
                                            actionLabel = strings.filterAll,
                                            onAction = { viewModel.onFilterChange(StockFilter.ALL) }
                                        )
                                    }
                                }
                            } else {
                                items(state.visibleProducts, key = { it.id }) { product ->
                                    val statusVisual = statusVisualFor(product, strings)
                                    val formattedPrice = product.unitPrice.toDisplayString()

                                    InventoryItemCard(
                                        title = product.name,
                                        subtitle = "SKU: ${product.modelOrBarcode}",
                                        statusLabel = statusVisual.label,
                                        statusIcon = statusVisual.icon,
                                        quantity = "${product.quantity} ${strings.unitsSuffix}",
                                        quantityColor = statusVisual.color,
                                        priceLabel = strings.unitPriceLabel,
                                        price = formattedPrice,
                                        canInteract = canManage,
                                        onClick = {
                                            if (state.currentRole.canManageInventory) {
                                                onEditProductById(product.id)
                                            }
                                        },
                                        onLongClick = if (canManage) {
                                            { productPendingDelete = product }
                                        } else {
                                            null
                                        }
                                    )
                                }
                                item(key = "bottom_spacer") {
                                    Spacer(modifier = Modifier.height(96.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        val toDelete = productPendingDelete
        if (toDelete != null) {
            ConfirmActionDialog(
                showDialog = true,
                title = strings.confirmDeleteProductTitle,
                message = strings.confirmDeleteProductMsg,
                confirmLabel = strings.delete,
                dismissLabel = strings.cancel,
                icon = Icons.Filled.Delete,
                itemName = toDelete.name,
                isDestructive = true,
                onConfirm = {
                    viewModel.onDeleteWithUndo(toDelete)
                    productPendingDelete = null
                },
                onDismiss = { productPendingDelete = null }
            )
        }
    }
}

private data class ProductStatusVisual(
    val label: String,
    val color: Color,
    val icon: ImageVector
)

@Composable
private fun statusVisualFor(product: Product, strings: AppStrings): ProductStatusVisual =
    when (product.stockStatus) {
        StockStatus.AVAILABLE -> ProductStatusVisual(
            label = strings.statusAvailable,
            color = MaterialTheme.successColor,
            icon = Icons.Filled.CheckCircle
        )
        StockStatus.LOW_STOCK -> ProductStatusVisual(
            label = strings.statusLowStock,
            color = MaterialTheme.warningColor,
            icon = Icons.Filled.Warning
        )
        StockStatus.OUT_OF_STOCK -> ProductStatusVisual(
            label = strings.statusOutOfStock,
            color = MaterialTheme.colorScheme.error,
            icon = Icons.Filled.Cancel
        )
    }

@Composable
fun FabOption(
    text: String,
    onClick: () -> Unit,
    icon: ImageVector? = null
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shadowElevation = 4.dp,
        modifier = Modifier
            .heightIn(min = Dimens.MinTouchTarget)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = Dimens.HorizontalPadding,
                vertical = Dimens.CardGap
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(Dimens.IconSize)
                )
            }
            Text(
                text = text,
                fontWeight = FontWeight.Medium,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

/**
 * Card de producto — soporta tap (editar) y long-press (eliminar) cuando el rol lo permite.
 *
 * Cumple:
 *  - Ítem 15: objetivo táctil >= 48dp
 *  - Ítem 17: TalkBack anuncia la card completa como una unidad con [merged]
 *  - Ítem 18: [FlowRow] para reflujo al 200% de tamaño de fuente
 *  - Ítem 19: color emparejado con ícono semántico ([statusIcon]) y etiqueta ([statusLabel])
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun InventoryItemCard(
    title: String,
    subtitle: String,
    statusLabel: String,
    quantity: String,
    quantityColor: Color,
    priceLabel: String,
    price: String,
    statusIcon: ImageVector = Icons.Filled.CheckCircle,
    canInteract: Boolean = true,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.MinTouchTarget)
            .clip(MaterialTheme.shapes.large)
            .combinedClickable(
                enabled = canInteract,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .merged(
                description = "$title, $subtitle, $statusLabel, $quantity, $priceLabel $price",
                state = statusLabel,
                role = if (canInteract) Role.Button else null
            ),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardPadding)
        ) {
            Text(
                text = title,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(Dimens.MicroGap))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(Dimens.FieldGap))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                    ) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = null,
                            tint = quantityColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = quantityColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.height(Dimens.MicroGap))
                    Text(
                        text = quantity,
                        color = quantityColor,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = priceLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Normal
                    )
                    Spacer(modifier = Modifier.height(Dimens.MicroGap))
                    Text(
                        text = price,
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/**
 * Chip nativo Material 3 [FilterChip] para filtrar stock con ícono semántico y contador.
 *
 * Cumple:
 *  - Bug 3: reemplaza `Box` manual por componente nativo M3 [FilterChip]
 *  - Ítem 15: altura mínima >= 48dp ([Dimens.MinTouchTarget])
 *  - Ítem 17: semántica TalkBack con etiqueta, contador y estado seleccionado
 *  - Ítem 19: independencia del color (ícono semántico + etiqueta + badge numérico)
 */
@Composable
private fun StockFilterChip(
    filter: StockFilter,
    currentFilter: StockFilter,
    count: Int,
    onClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    val isSelected = filter == currentFilter

    val filterLabel = when (filter) {
        StockFilter.AVAILABLE -> strings.filterAvailable
        StockFilter.LOW_STOCK -> strings.filterLowStock
        StockFilter.OUT_OF_STOCK -> strings.filterOutOfStock
        StockFilter.ALL -> strings.filterAll
    }

    val leadingIcon = when (filter) {
        StockFilter.AVAILABLE -> Icons.Filled.CheckCircle
        StockFilter.LOW_STOCK -> Icons.Filled.Warning
        StockFilter.OUT_OF_STOCK -> Icons.Filled.Cancel
        StockFilter.ALL -> Icons.Filled.Apps
    }

    val accentColor = when (filter) {
        StockFilter.AVAILABLE -> MaterialTheme.successColor
        StockFilter.LOW_STOCK -> MaterialTheme.warningColor
        StockFilter.OUT_OF_STOCK -> MaterialTheme.colorScheme.error
        StockFilter.ALL -> MaterialTheme.colorScheme.primary
    }

    val selectedContainerColor = when (filter) {
        StockFilter.AVAILABLE -> MaterialTheme.successContainerColor
        StockFilter.LOW_STOCK -> MaterialTheme.warningContainerColor
        StockFilter.OUT_OF_STOCK -> MaterialTheme.colorScheme.errorContainer
        StockFilter.ALL -> MaterialTheme.colorScheme.primaryContainer
    }

    val selectedContentColor = when (filter) {
        StockFilter.AVAILABLE -> MaterialTheme.onSuccessContainerColor
        StockFilter.LOW_STOCK -> MaterialTheme.onWarningContainerColor
        StockFilter.OUT_OF_STOCK -> MaterialTheme.colorScheme.onErrorContainer
        StockFilter.ALL -> MaterialTheme.colorScheme.onPrimaryContainer
    }

    val badgeContainerColor = when {
        !isSelected -> MaterialTheme.colorScheme.surfaceContainerHighest
        filter == StockFilter.AVAILABLE -> MaterialTheme.successColor
        filter == StockFilter.LOW_STOCK -> MaterialTheme.warningColor
        filter == StockFilter.OUT_OF_STOCK -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }

    val badgeContentColor = when {
        !isSelected -> MaterialTheme.colorScheme.onSurfaceVariant
        filter == StockFilter.AVAILABLE -> MaterialTheme.onSuccessColor
        filter == StockFilter.LOW_STOCK -> MaterialTheme.onWarningColor
        filter == StockFilter.OUT_OF_STOCK -> MaterialTheme.colorScheme.onError
        else -> MaterialTheme.colorScheme.onPrimary
    }

    FilterChip(
        selected = isSelected,
        onClick = onClick,
        label = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
            ) {
                Text(
                    text = filterLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    shape = CircleShape,
                    color = badgeContainerColor
                ) {
                    Text(
                        text = "$count",
                        color = badgeContentColor,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(
                            horizontal = Dimens.ItemGap,
                            vertical = Dimens.MicroGap
                        )
                    )
                }
            }
        },
        leadingIcon = {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(FilterChipDefaults.IconSize)
            )
        },
        modifier = Modifier
            .heightIn(min = Dimens.MinTouchTarget)
            .semantics {
                contentDescription = "$filterLabel, $count"
                if (isSelected) {
                    stateDescription = strings.selected
                }
            },
        shape = MaterialTheme.shapes.small,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            iconColor = accentColor,
            selectedContainerColor = selectedContainerColor,
            selectedLabelColor = selectedContentColor,
            selectedLeadingIconColor = selectedContentColor
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = isSelected,
            borderColor = MaterialTheme.colorScheme.outlineVariant,
            selectedBorderColor = accentColor,
            borderWidth = 1.dp,
            selectedBorderWidth = 1.dp
        )
    )
}
