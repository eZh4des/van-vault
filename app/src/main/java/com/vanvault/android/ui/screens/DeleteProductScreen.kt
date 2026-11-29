package com.vanvault.android.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vanvault.android.domain.model.Product
import com.vanvault.android.domain.model.StockStatus
import com.vanvault.android.ui.components.ConfirmActionDialog
import com.vanvault.android.ui.components.EmptyState
import com.vanvault.android.ui.components.M3TextField
import com.vanvault.android.ui.components.M3TopBarWithBack
import com.vanvault.android.ui.components.OfflineBanner
import com.vanvault.android.ui.components.SkeletonProductList
import com.vanvault.android.ui.i18n.AppStrings
import com.vanvault.android.ui.i18n.LocalAppStrings
import com.vanvault.android.ui.theme.Dimens
import com.vanvault.android.ui.theme.successColor
import com.vanvault.android.ui.theme.warningColor
import com.vanvault.android.ui.util.A11y.merged
import com.vanvault.android.ui.util.rememberIsOnline
import com.vanvault.android.ui.viewmodel.InventoryEffect
import com.vanvault.android.ui.viewmodel.InventoryViewModel

/**
 * Pantalla dedicada para eliminar productos del inventario (Bug 1 / Decisión A3).
 *
 * - Buscador en vivo sobre [InventoryUiState.allProducts] (nombre o SKU).
 * - Cada tarjeta combina estado de stock con ícono semántico + color + texto (Ítem 19)
 *   y botón eliminar de 48dp (Ítem 15).
 * - Confirmación previa obligatoria vía [ConfirmActionDialog] (Ítem 13) + Snackbar Undo.
 * - Un solo [LazyColumn] con [imePadding] para reflujo al 200% de fuente (Ítem 18).
 */
@Composable
fun DeleteProductScreen(
    onBackClick: () -> Unit,
    viewModel: InventoryViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val currentStrings by rememberUpdatedState(strings)
    val keyboardController = LocalSoftwareKeyboardController.current
    val isOnline by rememberIsOnline()

    var query by rememberSaveable { mutableStateOf("") }
    var productPendingDelete by remember { mutableStateOf<Product?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    val filteredProducts = remember(state.allProducts, query) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) {
            state.allProducts
        } else {
            state.allProducts.filter { product ->
                product.name.contains(trimmed, ignoreCase = true) ||
                    product.modelOrBarcode.contains(trimmed, ignoreCase = true)
            }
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
                is InventoryEffect.MigrationCompleted -> Unit
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            M3TopBarWithBack(
                title = strings.deleteProduct,
                onBackClick = onBackClick
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentPadding = PaddingValues(
                horizontal = Dimens.HorizontalPadding,
                vertical = Dimens.FieldGap
            ),
            verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
        ) {
            item(key = "offline_banner") {
                OfflineBanner(
                    isOnline = isOnline,
                    onRetry = viewModel::onRefresh
                )
            }

            item(key = "search_field") {
                M3TextField(
                    value = query,
                    onValueChange = { query = it },
                    label = strings.searchProductHint,
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Search,
                    keyboardActions = KeyboardActions(
                        onSearch = { keyboardController?.hide() }
                    ),
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(
                                onClick = { query = "" },
                                modifier = Modifier.size(Dimens.MinTouchTarget)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = strings.close,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(Dimens.IconSize)
                            )
                        }
                    }
                )
            }

            when {
                state.isLoading -> {
                    item(key = "skeleton_loading") {
                        SkeletonProductList(itemCount = 5)
                    }
                }

                state.allProducts.isEmpty() -> {
                    item(key = "empty_inventory") {
                        EmptyState(
                            icon = Icons.Filled.Inventory2,
                            title = strings.emptyInventoryTitle,
                            description = strings.emptyInventoryDesc
                        )
                    }
                }

                filteredProducts.isEmpty() -> {
                    item(key = "empty_search") {
                        EmptyState(
                            icon = Icons.Filled.Search,
                            title = strings.noResultsTitle,
                            description = "\"$query\"",
                            actionLabel = strings.filterAll,
                            onAction = { query = "" }
                        )
                    }
                }

                else -> {
                    items(filteredProducts, key = { it.id }) { product ->
                        DeleteProductCard(
                            product = product,
                            strings = strings,
                            onRequestDelete = { productPendingDelete = product }
                        )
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

private data class DeleteStockVisual(
    val label: String,
    val color: Color,
    val icon: ImageVector
)

@Composable
private fun deleteStockVisualFor(product: Product, strings: AppStrings): DeleteStockVisual =
    when (product.stockStatus) {
        StockStatus.AVAILABLE -> DeleteStockVisual(
            label = strings.statusAvailable,
            color = MaterialTheme.successColor,
            icon = Icons.Filled.CheckCircle
        )
        StockStatus.LOW_STOCK -> DeleteStockVisual(
            label = strings.statusLowStock,
            color = MaterialTheme.warningColor,
            icon = Icons.Filled.Warning
        )
        StockStatus.OUT_OF_STOCK -> DeleteStockVisual(
            label = strings.statusOutOfStock,
            color = MaterialTheme.colorScheme.error,
            icon = Icons.Filled.Cancel
        )
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeleteProductCard(
    product: Product,
    strings: AppStrings,
    onRequestDelete: () -> Unit
) {
    val visual = deleteStockVisualFor(product, strings)
    val quantityText = "${product.quantity} ${strings.unitsSuffix}"
    val priceText = product.unitPrice.toDisplayString()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.MinTouchTarget),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .merged(
                        description = "${product.name}, SKU ${product.modelOrBarcode}, ${visual.label}, $quantityText, $priceText",
                        state = visual.label,
                        role = null
                    ),
                verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
            ) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "SKU: ${product.modelOrBarcode}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(Dimens.MicroGap))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap),
                    verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                    ) {
                        Icon(
                            imageVector = visual.icon,
                            contentDescription = null,
                            tint = visual.color,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${visual.label} · $quantityText",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = visual.color
                        )
                    }
                    Text(
                        text = priceText,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            IconButton(
                onClick = onRequestDelete,
                modifier = Modifier.size(Dimens.MinTouchTarget)
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "${strings.delete} ${product.name}",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(Dimens.IconSize)
                )
            }
        }
    }
}
