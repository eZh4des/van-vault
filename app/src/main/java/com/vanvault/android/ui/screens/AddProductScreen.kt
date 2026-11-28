package com.vanvault.android.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.vanvault.android.ui.components.ConfirmActionDialog
import com.vanvault.android.ui.components.LoadingButton
import com.vanvault.android.ui.components.M3TextField
import com.vanvault.android.ui.components.M3TopBarWithBack
import com.vanvault.android.ui.components.ScrollableColumn
import com.vanvault.android.ui.i18n.EnglishStrings
import com.vanvault.android.ui.i18n.LocalAppStrings
import com.vanvault.android.ui.theme.Dimens
import com.vanvault.android.ui.viewmodel.AddProductViewModel

/**
 * Pantalla "Agregar Producto" (UDF + M3 + WCAG 2.2 AA).
 *
 * - Formulario scrollable con [ScrollableColumn] adaptable al 200% de fuente (Ítem 18).
 * - Flujo de teclado contextual y orden de foco `Next -> Next -> Next -> Done`
 *   vía [FocusRequester] + [KeyboardActions] (Ítems 06, 20).
 * - Protección contra pérdida de datos con [ConfirmActionDialog] (Ítem 13).
 */
@Composable
fun AddProductScreen(
    navController: NavController,
    onBackClick: () -> Unit,
    onScannerClick: () -> Unit,
    viewModel: AddProductViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val isEnglish = strings == EnglishStrings
    val keyboardController = LocalSoftwareKeyboardController.current

    val nameFocus = remember { FocusRequester() }
    val modelFocus = remember { FocusRequester() }
    val quantityFocus = remember { FocusRequester() }
    val priceFocus = remember { FocusRequester() }

    val snackbarHostState = remember { SnackbarHostState() }
    var showDiscardDialog by remember { mutableStateOf(false) }

    val handleBack: () -> Unit = {
        if (state.hasUnsavedChanges && !state.isSaving) {
            showDiscardDialog = true
        } else {
            onBackClick()
        }
    }

    BackHandler(enabled = state.hasUnsavedChanges && !state.isSaving) {
        showDiscardDialog = true
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                AddProductViewModel.AddProductEffect.Saved -> onBackClick()
                is AddProductViewModel.AddProductEffect.Error -> {
                    snackbarHostState.showSnackbar(
                        message = effect.message,
                        withDismissAction = true,
                        duration = SnackbarDuration.Short
                    )
                }
            }
        }
    }

    val scannedBarcode = navController.currentBackStackEntry
        ?.savedStateHandle
        ?.getLiveData<String>("scanned_barcode")
        ?.observeAsState()

    LaunchedEffect(scannedBarcode?.value) {
        scannedBarcode?.value?.let { barcode ->
            viewModel.onBarcodeScanned(barcode)
            navController.currentBackStackEntry?.savedStateHandle?.remove<String>("scanned_barcode")
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            M3TopBarWithBack(
                title = strings.addProduct,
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
                enabled = !state.isSaving
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
            ) {
                M3TextField(
                    value = state.modelOrBarcode,
                    onValueChange = viewModel::onModelChange,
                    label = if (isEnglish) "Model / EAN-13" else "Modelo / EAN-13",
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(modelFocus),
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next,
                    keyboardActions = KeyboardActions(
                        onNext = { quantityFocus.requestFocus() }
                    ),
                    enabled = !state.isSaving
                )

                FilledIconButton(
                    onClick = onScannerClick,
                    enabled = !state.isSaving,
                    modifier = Modifier.size(Dimens.ButtonHeight),
                    shape = MaterialTheme.shapes.medium,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.QrCodeScanner,
                        contentDescription = if (isEnglish) {
                            "Scan barcode"
                        } else {
                            "Escanear código de barras"
                        },
                        modifier = Modifier.size(Dimens.IconSize)
                    )
                }
            }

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
                enabled = !state.isSaving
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
                enabled = !state.isSaving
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
        }
    }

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
