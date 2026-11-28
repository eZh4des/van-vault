package com.vanvault.android.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.vanvault.android.domain.model.Product
import com.vanvault.android.domain.model.StockStatus
import com.vanvault.android.ui.components.ConfirmActionDialog
import com.vanvault.android.ui.components.LoadingButton
import com.vanvault.android.ui.components.M3TextField
import com.vanvault.android.ui.components.M3TopBarWithBack
import com.vanvault.android.ui.components.ScrollableColumn
import com.vanvault.android.ui.components.VanVaultDialog
import com.vanvault.android.ui.i18n.AppStrings
import com.vanvault.android.ui.i18n.EnglishStrings
import com.vanvault.android.ui.i18n.LocalAppStrings
import com.vanvault.android.ui.theme.Dimens
import com.vanvault.android.ui.theme.successColor
import com.vanvault.android.ui.theme.warningColor
import com.vanvault.android.ui.util.A11y.merged
import com.vanvault.android.ui.util.minTouchTarget
import com.vanvault.android.ui.viewmodel.EditProductViewModel

/**
 * Pantalla "Editar Producto" (UDF + M3 + WCAG 2.2 AA).
 *
 * - Cuerpo único scrollable con [ScrollableColumn] sin listas anidadas (Ítem 18).
 * - Navegación de foco con [FocusRequester] + [KeyboardActions] (`Search`, `Next -> Done`) (Ítems 06, 20).
 * - Botón destructivo de eliminación con confirmación obligatoria [ConfirmActionDialog] (Decisión A3 / Ítem 13).
 * - Manejo exhaustivo de efectos ([EditProductViewModel.EditProductEffect.Deleted] con Snackbar).
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun EditProductScreen(
    navController: NavController,
    onBackClick: () -> Unit,
    productId: String? = null,
    viewModel: EditProductViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val currentStrings by rememberUpdatedState(strings)
    val isEnglish = strings == EnglishStrings
    val keyboardController = LocalSoftwareKeyboardController.current

    val searchFocus = remember { FocusRequester() }
    val nameFocus = remember { FocusRequester() }
    val modelFocus = remember { FocusRequester() }
    val quantityFocus = remember { FocusRequester() }
    val priceFocus = remember { FocusRequester() }

    val snackbarHostState = remember { SnackbarHostState() }
    var showNotFoundDialog by remember { mutableStateOf(false) }
    var showErrorDialog by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    val handleBack: () -> Unit = {
        if (state.hasUnsavedChanges && !state.isSaving && !state.isDeleting) {
            showDiscardDialog = true
        } else {
            onBackClick()
        }
    }

    BackHandler(enabled = state.hasUnsavedChanges && !state.isSaving && !state.isDeleting) {
        showDiscardDialog = true
    }

    LaunchedEffect(productId) {
        if (!productId.isNullOrBlank()) {
            viewModel.loadProductById(productId)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                EditProductViewModel.EditProductEffect.Saved -> onBackClick()
                is EditProductViewModel.EditProductEffect.Deleted -> {
                    val result = snackbarHostState.showSnackbar(
                        message = "${currentStrings.productDeleted}: ${effect.productName}",
                        actionLabel = currentStrings.undo,
                        withDismissAction = true,
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.onRestoreProduct(effect.product)
                    }
                }
                EditProductViewModel.EditProductEffect.NotFound -> showNotFoundDialog = true
                is EditProductViewModel.EditProductEffect.Error -> {
                    errorMessage = effect.message
                    showErrorDialog = true
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            M3TopBarWithBack(
                title = strings.editProduct,
                onBackClick = handleBack
            )
        }
    ) { innerPadding ->
        ScrollableColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                horizontal = Dimens.ScreenPadding,
                vertical = Dimens.FieldGap
            ),
            verticalArrangement = Arrangement.spacedBy(Dimens.FieldGap)
        ) {
            Text(
                text = if (isEnglish) {
                    "Search by product name or SKU:"
                } else {
                    "Busca por nombre de producto o coincidencia:"
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )

            M3TextField(
                value = state.searchQuery,
                onValueChange = viewModel::onQueryChange,
                label = strings.searchProductHint,
                modifier = Modifier.focusRequester(searchFocus),
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Search,
                keyboardActions = KeyboardActions(
                    onSearch = {
                        keyboardController?.hide()
                        viewModel.onSearch()
                    }
                ),
                trailingIcon = {
                    IconButton(
                        onClick = {
                            keyboardController?.hide()
                            viewModel.onSearch()
                        },
                        modifier = Modifier.size(Dimens.MinTouchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = strings.search,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )

            if (state.isSearching) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                )
            }

            // Resultados de búsqueda sin scroll anidado (Ítem 18 — reflow 200%)
            if (state.searchResults.isNotEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                ) {
                    state.searchResults.take(10).forEach { product ->
                        EditSearchResultCard(
                            product = product,
                            strings = strings,
                            onSelect = {
                                keyboardController?.hide()
                                viewModel.onSelectFromList(product)
                            }
                        )
                    }
                }
            }

            if (state.isEditing) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                M3TextField(
                    value = state.name,
                    onValueChange = viewModel::onNameChange,
                    label = if (isEnglish) "Product name" else "Nombre del producto",
                    modifier = Modifier.focusRequester(nameFocus),
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next,
                    keyboardActions = KeyboardActions(
                        onNext = { modelFocus.requestFocus() }
                    ),
                    isError = state.nameError != null,
                    errorMessage = state.nameError,
                    enabled = !state.isSaving && !state.isDeleting
                )

                M3TextField(
                    value = state.modelOrBarcode,
                    onValueChange = viewModel::onModelChange,
                    label = if (isEnglish) "Model / EAN-13" else "Modelo / EAN-13",
                    modifier = Modifier.focusRequester(modelFocus),
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next,
                    keyboardActions = KeyboardActions(
                        onNext = { quantityFocus.requestFocus() }
                    ),
                    enabled = !state.isSaving && !state.isDeleting
                )

                M3TextField(
                    value = state.quantity,
                    onValueChange = viewModel::onQuantityChange,
                    label = if (isEnglish) "Inventory quantity" else "Cantidad en inventario",
                    modifier = Modifier.focusRequester(quantityFocus),
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Next,
                    keyboardActions = KeyboardActions(
                        onNext = { priceFocus.requestFocus() }
                    ),
                    isError = state.quantityError != null,
                    errorMessage = state.quantityError,
                    enabled = !state.isSaving && !state.isDeleting
                )

                M3TextField(
                    value = state.unitPrice,
                    onValueChange = viewModel::onPriceChange,
                    label = "${strings.unitPriceLabel} (COP)",
                    modifier = Modifier.focusRequester(priceFocus),
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done,
                    keyboardActions = KeyboardActions(
                        onDone = {
                            keyboardController?.hide()
                            viewModel.onSave()
                        }
                    ),
                    isError = state.priceError != null,
                    errorMessage = state.priceError,
                    enabled = !state.isSaving && !state.isDeleting
                )

                Spacer(modifier = Modifier.height(Dimens.ItemGap))

                LoadingButton(
                    text = strings.save,
                    onClick = { viewModel.onSave() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Dimens.ButtonHeight),
                    isLoading = state.isSaving,
                    enabled = state.canSubmit,
                    loadingText = strings.loading
                )

                OutlinedButton(
                    onClick = { showDeleteDialog = true },
                    enabled = !state.isSaving && !state.isDeleting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Dimens.ButtonHeight),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (!state.isSaving && !state.isDeleting) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                        disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    )
                ) {
                    if (state.isDeleting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.error,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(Dimens.ItemGap))
                        Text(
                            text = strings.loading,
                            style = MaterialTheme.typography.labelLarge
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(Dimens.IconSize)
                        )
                        Spacer(modifier = Modifier.width(Dimens.ItemGap))
                        Text(
                            text = strings.deleteProduct,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            } else if (!state.isSearching && state.searchResults.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = Dimens.SectionGap),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(Dimens.MinTouchTarget)
                    )
                    Text(
                        text = if (isEnglish) {
                            "Search for a product to start editing"
                        } else {
                            "Busca un producto para empezar a editar"
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }

    VanVaultDialog(
        showDialog = showNotFoundDialog,
        title = strings.noResultsTitle,
        message = if (isEnglish) {
            "This product is not registered yet. Go to Add product to create it."
        } else {
            "El producto no se encuentra agregado. Por favor dirígete a la pantalla Agregar producto."
        },
        onDismiss = { showNotFoundDialog = false }
    )

    VanVaultDialog(
        showDialog = showErrorDialog,
        title = if (isEnglish) "Error" else "Error",
        message = errorMessage,
        onDismiss = { showErrorDialog = false }
    )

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

    ConfirmActionDialog(
        showDialog = showDeleteDialog,
        title = strings.confirmDeleteProductTitle,
        message = strings.confirmDeleteProductMsg,
        confirmLabel = strings.delete,
        dismissLabel = strings.cancel,
        icon = Icons.Filled.Delete,
        itemName = state.name.trim().ifEmpty { null },
        isDestructive = true,
        onConfirm = { viewModel.onDelete() },
        onDismiss = { showDeleteDialog = false }
    )
}

private data class EditStockVisual(
    val label: String,
    val color: Color,
    val icon: ImageVector
)

@Composable
private fun editStockVisualFor(product: Product, strings: AppStrings): EditStockVisual =
    when (product.stockStatus) {
        StockStatus.AVAILABLE -> EditStockVisual(
            label = strings.statusAvailable,
            color = MaterialTheme.successColor,
            icon = Icons.Filled.CheckCircle
        )
        StockStatus.LOW_STOCK -> EditStockVisual(
            label = strings.statusLowStock,
            color = MaterialTheme.warningColor,
            icon = Icons.Filled.Warning
        )
        StockStatus.OUT_OF_STOCK -> EditStockVisual(
            label = strings.statusOutOfStock,
            color = MaterialTheme.colorScheme.error,
            icon = Icons.Filled.Cancel
        )
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditSearchResultCard(
    product: Product,
    strings: AppStrings,
    onSelect: () -> Unit
) {
    val visual = editStockVisualFor(product, strings)
    val quantityText = "${product.quantity} ${strings.unitsSuffix}"
    val priceText = product.unitPrice.toDisplayString()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .minTouchTarget()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onSelect)
            .merged(
                description = "${product.name}, SKU ${product.modelOrBarcode}, ${visual.label}, $quantityText, $priceText",
                state = visual.label,
                role = Role.Button
            ),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardPadding),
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
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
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
                        color = visual.color,
                        fontWeight = FontWeight.Medium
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
    }
}
