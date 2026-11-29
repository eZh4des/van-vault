package com.vanvault.android.ui.screens.technician

import android.content.ActivityNotFoundException
import android.util.Patterns
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vanvault.android.domain.model.InvoiceLineItem
import com.vanvault.android.domain.model.Money
import com.vanvault.android.domain.model.Product
import com.vanvault.android.domain.model.QuoteCartItem
import com.vanvault.android.domain.model.QuoteOptionCategory
import com.vanvault.android.domain.model.ServiceOrder
import com.vanvault.android.domain.model.ServiceRequestType
import com.vanvault.android.domain.model.StorePricingPolicy
import com.vanvault.android.ui.components.ConfirmActionDialog
import com.vanvault.android.ui.components.EmptyState
import com.vanvault.android.ui.components.LoadingButton
import com.vanvault.android.ui.components.M3TextField
import com.vanvault.android.ui.components.M3TopBarWithBack
import com.vanvault.android.ui.components.OfflineBanner
import com.vanvault.android.ui.i18n.AppStrings
import com.vanvault.android.ui.i18n.EnglishStrings
import com.vanvault.android.ui.i18n.LocalAppStrings
import com.vanvault.android.ui.theme.Dimens
import com.vanvault.android.ui.theme.onSuccessContainerColor
import com.vanvault.android.ui.theme.onWarningContainerColor
import com.vanvault.android.ui.theme.successColor
import com.vanvault.android.ui.theme.successContainerColor
import com.vanvault.android.ui.theme.warningColor
import com.vanvault.android.ui.theme.warningContainerColor
import com.vanvault.android.ui.util.PosInvoicePdfData
import com.vanvault.android.ui.util.PosInvoicePdfGenerator
import com.vanvault.android.ui.util.rememberIsOnline
import com.vanvault.android.ui.viewmodel.BillingMode
import com.vanvault.android.ui.viewmodel.TechnicianBillingEffect
import com.vanvault.android.ui.viewmodel.TechnicianOrderBillingUiState
import com.vanvault.android.ui.viewmodel.TechnicianOrderBillingViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Normalizer
import java.util.Locale

private val COLOMBIA_LOCALE = Locale("es", "CO")
private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")

/**
 * Pantalla dual de cotización técnica ([BillingMode.QUOTE]) y facturación POS / cierre de trabajo
 * ([BillingMode.POS_INVOICE]).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TechnicianQuoteAndPosScreen(
    serviceId: String,
    mode: BillingMode,
    onBackClick: () -> Unit,
    onCompleted: () -> Unit,
    viewModel: TechnicianOrderBillingViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val isEnglish = strings == EnglishStrings
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val isOnline by rememberIsOnline()

    var showInventoryPicker by remember { mutableStateOf(false) }
    var showExternalItemDialog by remember { mutableStateOf(false) }
    var editingLineIndex by remember { mutableStateOf<Int?>(null) }
    var showFinalizeConfirmDialog by remember { mutableStateOf(false) }
    var emailInputError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(serviceId, mode) {
        viewModel.loadOrder(serviceId = serviceId, mode = mode)
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is TechnicianBillingEffect.ShowMessage -> {
                    snackbarHostState.showSnackbar(
                        message = effect.message,
                        duration = SnackbarDuration.Short
                    )
                }

                is TechnicianBillingEffect.QuoteSent -> {
                    launch {
                        snackbarHostState.showSnackbar(
                            message = effect.message,
                            duration = SnackbarDuration.Short
                        )
                    }
                    delay(950L)
                    onCompleted()
                }

                is TechnicianBillingEffect.PosSaleFinalized -> {
                    snackbarHostState.showSnackbar(
                        message = effect.message,
                        duration = SnackbarDuration.Short
                    )
                }
            }
        }
    }

    val sendPosPdfByEmail: () -> Unit = {
        val trimmedEmail = state.recipientEmail.trim()
        if (trimmedEmail.isNotBlank() && !Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches()) {
            emailInputError = if (isEnglish) {
                "Enter a valid email address."
            } else {
                "Ingresa un correo electrónico válido."
            }
        } else {
            emailInputError = null
            val pdfData = viewModel.buildPosInvoicePdfData(isEnglish = isEnglish)
            if (pdfData == null || pdfData.totalCop <= 0L) {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(
                        if (isEnglish) {
                            "Add products or labor cost before generating the PDF."
                        } else {
                            "Agrega productos o mano de obra antes de generar el PDF."
                        }
                    )
                }
            } else {
                coroutineScope.launch {
                    viewModel.setGeneratingPdf(true)
                    val pdfResult = withContext(Dispatchers.IO) {
                        PosInvoicePdfGenerator.generatePdf(context, pdfData)
                    }
                    viewModel.setGeneratingPdf(false)

                    pdfResult.onSuccess { pdfFile ->
                        val clientLabel = pdfData.clientName.ifBlank {
                            if (isEnglish) "Client" else "Cliente"
                        }
                        val subject = if (isEnglish) {
                            "VanVault POS Invoice ${pdfData.invoiceNumber} — $clientLabel"
                        } else {
                            "Factura POS VanVault ${pdfData.invoiceNumber} — $clientLabel"
                        }
                        val body = buildPosEmailBody(
                            pdfData = pdfData,
                            formattedTotal = formatCop(pdfData.totalCop),
                            isEnglish = isEnglish
                        )
                        try {
                            val intent = PosInvoicePdfGenerator.buildEmailIntent(
                                context = context,
                                pdfFile = pdfFile,
                                recipientEmail = trimmedEmail,
                                subject = subject,
                                body = body
                            )
                            context.startActivity(intent)
                        } catch (_: ActivityNotFoundException) {
                            snackbarHostState.showSnackbar(
                                if (isEnglish) {
                                    "No email application was found on this device to send the PDF."
                                } else {
                                    "No se encontró una aplicación de correo instalada para enviar el PDF."
                                }
                            )
                        } catch (e: Exception) {
                            snackbarHostState.showSnackbar(
                                e.localizedMessage ?: if (isEnglish) {
                                    "Could not open email app with the POS invoice PDF."
                                } else {
                                    "No se pudo abrir el correo con la factura POS en PDF."
                                }
                            )
                        }
                    }.onFailure { error ->
                        snackbarHostState.showSnackbar(
                            error.localizedMessage ?: if (isEnglish) {
                                "Could not generate the POS invoice PDF."
                            } else {
                                "No se pudo generar el archivo PDF de la factura POS."
                            }
                        )
                    }
                }
            }
        }
    }

    val topBarTitle = when (mode) {
        BillingMode.QUOTE -> if (isEnglish) "Quote request" else "Cotizar solicitud"
        BillingMode.POS_INVOICE -> if (isEnglish) "POS invoice & close" else "Factura POS y cierre"
    }

    val isEditable = !state.isFinalized && !state.isQuoteSubmitted

    // Modal dialogs
    if (showInventoryPicker) {
        InventoryProductPickerDialog(
            products = state.inStockInventory,
            currentCartQuantities = state.inventoryDeductionQuantities,
            mode = mode,
            strings = strings,
            isEnglish = isEnglish,
            onDismiss = { showInventoryPicker = false },
            onAddProduct = { product, quantity, unitPriceCop ->
                viewModel.addInventoryItem(
                    product = product,
                    quantity = quantity,
                    unitPriceCop = unitPriceCop
                )
                showInventoryPicker = false
            }
        )
    }

    if (showExternalItemDialog) {
        ExternalAdHocItemDialog(
            strings = strings,
            isEnglish = isEnglish,
            onDismiss = { showExternalItemDialog = false },
            onAddExternal = { name, reference, quantity, unitPriceCop ->
                viewModel.addExternalItem(
                    name = name,
                    modelOrReference = reference,
                    quantity = quantity,
                    unitPriceCop = unitPriceCop
                )
                showExternalItemDialog = false
            }
        )
    }

    val editIdx = editingLineIndex
    if (editIdx != null && editIdx in state.lineItems.indices && isEditable) {
        val itemToEdit = state.lineItems[editIdx]
        val availableStock = if (itemToEdit.isFromInventory && itemToEdit.productId.isNotBlank()) {
            state.availableInventory.firstOrNull { it.id == itemToEdit.productId }?.quantity
        } else {
            null
        }
        EditLineItemDialog(
            item = itemToEdit,
            availableStock = availableStock,
            strings = strings,
            isEnglish = isEnglish,
            onDismiss = { editingLineIndex = null },
            onSave = { qty, unitPrice, updatedName, updatedModel ->
                viewModel.updateLineItem(
                    index = editIdx,
                    quantity = qty,
                    unitPriceCop = unitPrice,
                    productName = updatedName,
                    modelOrBarcode = updatedModel
                )
                editingLineIndex = null
            }
        )
    }

    ConfirmActionDialog(
        showDialog = showFinalizeConfirmDialog,
        title = if (isEnglish) "Finalize job & save sale?" else "¿Finalizar trabajo y guardar venta?",
        message = buildFinalizeConfirmationMessage(state = state, isEnglish = isEnglish),
        confirmLabel = if (isEnglish) "Confirm & save" else "Confirmar y guardar",
        dismissLabel = strings.cancel,
        icon = Icons.Filled.ReceiptLong,
        itemName = "${formatCop(state.totalCop)} · ${state.order?.clientName.orEmpty().ifBlank { strings.roleClient }}",
        isDestructive = false,
        onConfirm = { viewModel.finalizePosInvoice() },
        onDismiss = { showFinalizeConfirmDialog = false }
    )

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            M3TopBarWithBack(
                title = topBarTitle,
                onBackClick = {
                    if (state.isFinalized) onCompleted() else onBackClick()
                }
            )
        }
    ) { innerPadding ->
        when {
            state.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Text(
                            text = strings.loading,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            state.order == null -> {
                EmptyState(
                    icon = Icons.Filled.ReceiptLong,
                    title = strings.loadErrorTitle,
                    description = state.loadError ?: if (isEnglish) {
                        "Could not find the requested service order."
                    } else {
                        "No se pudo cargar la orden de servicio solicitada."
                    },
                    actionLabel = strings.retry,
                    onAction = { viewModel.reload() },
                    scrollable = true,
                    modifier = Modifier.padding(innerPadding)
                )
            }

            else -> {
                val order = state.order!!
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .imePadding(),
                    contentPadding = PaddingValues(
                        horizontal = Dimens.HorizontalPadding,
                        vertical = Dimens.CardGap
                    ),
                    verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
                ) {
                    // 1. Offline notice
                    item(key = "offline_banner") {
                        OfflineBanner(isOnline = isOnline)
                    }

                    // 2. Finalized banner in POS mode
                    if (mode == BillingMode.POS_INVOICE && state.isFinalized) {
                        item(key = "finalized_banner") {
                            FinalizedSuccessBanner(
                                invoiceNumber = state.invoiceNumber,
                                deductedUnits = state.totalInventoryUnitsToDeduct,
                                isEnglish = isEnglish
                            )
                        }
                    }

                    // 3. Client request summary card (read-only)
                    item(key = "client_request_summary") {
                        ClientRequestSummaryCard(
                            order = order,
                            mode = mode,
                            strings = strings,
                            isEnglish = isEnglish
                        )
                    }

                    // 4. Breakdown builder section header & buttons
                    if (isEditable) {
                        item(key = "breakdown_actions") {
                            BreakdownActionsSection(
                                mode = mode,
                                inStockCount = state.inStockInventory.size,
                                isEnglish = isEnglish,
                                onOpenInventoryPicker = { showInventoryPicker = true },
                                onOpenExternalDialog = { showExternalItemDialog = true }
                            )
                        }
                    }

                    // 5. Itemized line items list
                    if (state.lineItems.isEmpty()) {
                        item(key = "empty_line_items") {
                            EmptyLineItemsCard(
                                mode = mode,
                                isEnglish = isEnglish
                            )
                        }
                    } else {
                        item(key = "items_header") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isEnglish) {
                                        "Itemized lines (${state.lineItems.size})"
                                    } else {
                                        "Ítems agregados (${state.lineItems.size})"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = formatCop(state.materialsSubtotalCop),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        itemsIndexed(
                            items = state.lineItems,
                            key = { index, item ->
                                "${index}_${item.productId}_${item.productName}_${item.isFromInventory}"
                            }
                        ) { index, item ->
                            InvoiceLineItemCard(
                                item = item,
                                isEditable = isEditable,
                                strings = strings,
                                isEnglish = isEnglish,
                                onEdit = { editingLineIndex = index },
                                onDelete = { viewModel.removeLineItem(index) }
                            )
                        }
                    }

                    // 6. Mano de obra & Notas
                    item(key = "labor_and_notes") {
                        LaborAndNotesCard(
                            mode = mode,
                            laborCostInput = state.laborCostInput,
                            laborCostCop = state.laborCostCop,
                            quoteNotes = state.quoteNotes,
                            enabled = isEditable,
                            isEnglish = isEnglish,
                            onLaborChange = viewModel::onLaborCostInputChange,
                            onNotesChange = viewModel::onQuoteNotesChange
                        )
                    }

                    // 7. Validation error banner (if any)
                    if (!state.validationError.isNullOrBlank()) {
                        item(key = "validation_error") {
                            ValidationErrorBanner(
                                message = state.validationError.orEmpty(),
                                onDismiss = viewModel::clearValidationError,
                                closeLabel = strings.close
                            )
                        }
                    }

                    // 8. Mode-specific summary, preview, and action buttons
                    when (mode) {
                        BillingMode.QUOTE -> {
                            item(key = "quote_total_summary") {
                                QuoteTotalSummaryCard(
                                    materialsSubtotalCop = state.materialsSubtotalCop,
                                    laborCostCop = state.laborCostCop,
                                    totalCop = state.totalCop,
                                    inventoryItemCount = state.lineItems.count { it.isFromInventory },
                                    externalItemCount = state.lineItems.count { !it.isFromInventory },
                                    isEnglish = isEnglish
                                )
                            }

                            item(key = "quote_submit_action") {
                                LoadingButton(
                                    text = if (isEnglish) {
                                        "Send quote to client"
                                    } else {
                                        "Enviar cotización al cliente"
                                    },
                                    loadingText = if (isEnglish) {
                                        "Sending quote..."
                                    } else {
                                        "Enviando cotización..."
                                    },
                                    isLoading = state.isSubmitting,
                                    enabled = state.canSubmit,
                                    onClick = { viewModel.submitQuote() },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        BillingMode.POS_INVOICE -> {
                            item(key = "pos_receipt_preview") {
                                PosReceiptPreviewCard(
                                    state = state,
                                    order = order,
                                    isEnglish = isEnglish
                                )
                            }

                            item(key = "pos_email_section") {
                                PosRecipientEmailCard(
                                    recipientEmail = state.recipientEmail,
                                    emailError = emailInputError,
                                    strings = strings,
                                    isEnglish = isEnglish,
                                    onEmailChange = { updated ->
                                        emailInputError = null
                                        viewModel.onRecipientEmailChange(updated)
                                    }
                                )
                            }

                            item(key = "pos_actions") {
                                PosActionsSection(
                                    state = state,
                                    isEnglish = isEnglish,
                                    onRequestFinalize = { showFinalizeConfirmDialog = true },
                                    onSendPdfEmail = sendPosPdfByEmail,
                                    onFinishAndReturn = onCompleted
                                )
                            }
                        }
                    }

                    item(key = "bottom_spacer") {
                        Spacer(modifier = Modifier.height(Dimens.SectionGap))
                    }
                }
            }
        }
    }
}

@Composable
private fun FinalizedSuccessBanner(
    invoiceNumber: String,
    deductedUnits: Int,
    isEnglish: Boolean
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.successContainerColor,
        contentColor = MaterialTheme.onSuccessContainerColor,
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                liveRegion = LiveRegionMode.Polite
            }
    ) {
        Row(
            modifier = Modifier.padding(Dimens.CardPadding),
            horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.successColor,
                modifier = Modifier.size(Dimens.IconSize)
            )
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)) {
                Text(
                    text = if (isEnglish) {
                        "Job completed & sale recorded ($invoiceNumber)"
                    } else {
                        "Trabajo finalizado y venta guardada ($invoiceNumber)"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (deductedUnits > 0) {
                        if (isEnglish) {
                            "$deductedUnits inventory unit(s) deducted. You can now send the POS PDF invoice by email."
                        } else {
                            "Se descontaron $deductedUnits ud(s). del inventario BD. Ahora puedes enviar la factura PDF por correo."
                        }
                    } else {
                        if (isEnglish) {
                            "You can now send the POS PDF invoice by email or return to your dashboard."
                        } else {
                            "Ahora puedes enviar la factura PDF por correo al cliente o finalizar y volver."
                        }
                    },
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClientRequestSummaryCard(
    order: ServiceOrder,
    mode: BillingMode,
    strings: AppStrings,
    isEnglish: Boolean
) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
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
                        imageVector = Icons.Filled.Description,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(Dimens.IconSize)
                    )
                    Text(
                        text = if (mode == BillingMode.QUOTE) {
                            if (isEnglish) "Client quote request" else "Solicitud del cliente"
                        } else {
                            if (isEnglish) "Order details" else "Resumen de la orden"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                RequestTypeBadge(requestType = order.requestType, isEnglish = isEnglish)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Client contact info
            InfoDetailRow(
                icon = Icons.Filled.Person,
                label = strings.roleClient,
                value = order.clientName.ifBlank { if (isEnglish) "VanVault Client" else "Cliente VanVault" }
            )

            if (order.clientPhone.isNotBlank()) {
                InfoDetailRow(
                    icon = Icons.Filled.Phone,
                    label = strings.phoneLabel,
                    value = order.clientPhone
                )
            }

            if (order.clientEmail.isNotBlank()) {
                InfoDetailRow(
                    icon = Icons.Filled.Email,
                    label = strings.emailLabel,
                    value = order.clientEmail
                )
            }

            if (order.fullAddress.isNotBlank()) {
                InfoDetailRow(
                    icon = Icons.Filled.LocationOn,
                    label = strings.addressLabel,
                    value = order.fullAddress
                )
            }

            if (order.problemDescription.isNotBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(Dimens.CardGap),
                        verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                    ) {
                        Text(
                            text = if (order.requestType == ServiceRequestType.MAINTENANCE) {
                                strings.problemReportedLabel
                            } else {
                                if (isEnglish) "Client notes" else "Descripción / notas del cliente"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = order.problemDescription,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Everything requested in quoteItems (camera systems, wireless, alarms, network, LED, product sale)
            if (order.quoteItems.isNotEmpty()) {
                Spacer(modifier = Modifier.height(Dimens.MicroGap))
                Text(
                    text = if (isEnglish) {
                        "Requested items & specifications (${order.quoteItems.size})"
                    } else {
                        "Detalle solicitado por el cliente (${order.quoteItems.size})"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                Column(verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)) {
                    order.quoteItems.forEach { quoteItem ->
                        QuoteCartItemReadOnlyBlock(
                            item = quoteItem,
                            isEnglish = isEnglish
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuoteCartItemReadOnlyBlock(
    item: QuoteCartItem,
    isEnglish: Boolean
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardGap),
            verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                ) {
                    Icon(
                        imageVector = categoryIcon(item.category),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = item.category.labelEs,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Surface(
                    shape = MaterialTheme.shapes.extraSmall,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                ) {
                    Text(
                        text = if (isEnglish) "Qty: ${item.quantity}" else "Cant.: ${item.quantity}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = Dimens.ItemGap, vertical = 2.dp)
                    )
                }
            }

            if (item.title.isNotBlank()) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (item.summary.isNotBlank()) {
                Text(
                    text = item.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (item.unitPriceCop > 0L) {
                Text(
                    text = if (isEnglish) {
                        "Ref. unit price: ${formatCop(item.unitPriceCop)}"
                    } else {
                        "Precio ref.: ${formatCop(item.unitPriceCop)}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (item.specs.isNotEmpty()) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = Dimens.MicroGap),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)) {
                    item.specs.entries.forEach { (rawKey, rawValue) ->
                        if (rawValue.isNotBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = "${formatSpecKeyLabel(rawKey)}:",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(0.45f)
                                )
                                Spacer(modifier = Modifier.width(Dimens.ItemGap))
                                Text(
                                    text = rawValue,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(0.55f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BreakdownActionsSection(
    mode: BillingMode,
    inStockCount: Int,
    isEnglish: Boolean,
    onOpenInventoryPicker: () -> Unit,
    onOpenExternalDialog: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
    ) {
        Text(
            text = when (mode) {
                BillingMode.QUOTE -> if (isEnglish) {
                    "Build quote breakdown"
                } else {
                    "Armar desglose de cotización"
                }
                BillingMode.POS_INVOICE -> if (isEnglish) {
                    "Products & materials used"
                } else {
                    "Productos y materiales del trabajo"
                }
            },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        FilledTonalButton(
            onClick = onOpenInventoryPicker,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Dimens.MinTouchTarget)
        ) {
            Icon(
                imageVector = Icons.Filled.Inventory2,
                contentDescription = null,
                modifier = Modifier.size(Dimens.IconSize)
            )
            Spacer(modifier = Modifier.width(Dimens.ItemGap))
            Text(
                text = if (isEnglish) {
                    "Add from inventory ($inStockCount in stock)"
                } else {
                    "Agregar del inventario BD ($inStockCount disp.)"
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }

        OutlinedButton(
            onClick = onOpenExternalDialog,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Dimens.MinTouchTarget)
        ) {
            Icon(
                imageVector = Icons.Filled.Handyman,
                contentDescription = null,
                modifier = Modifier.size(Dimens.IconSize)
            )
            Spacer(modifier = Modifier.width(Dimens.ItemGap))
            Text(
                text = if (isEnglish) {
                    "Add external / hardware store item"
                } else {
                    "Agregar producto externo / ferretería"
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun EmptyLineItemsCard(
    mode: BillingMode,
    isEnglish: Boolean
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(Dimens.CardPadding),
            horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(Dimens.IconSize)
            )
            Text(
                text = when (mode) {
                    BillingMode.QUOTE -> if (isEnglish) {
                        "No items added yet. Pick equipment from inventory, add temporary external hardware items, or enter labor cost below."
                    } else {
                        "Aún no hay productos agregados. Selecciona equipos del inventario BD, agrega ítems externos de ferretería o ingresa la mano de obra."
                    }
                    BillingMode.POS_INVOICE -> if (isEnglish) {
                        "No materials added yet. Add replaced inventory items, external hardware store supplies, or charge labor only."
                    } else {
                        "Aún no hay materiales agregados. Agrega repuestos del inventario BD, compras externas de ferretería o cobra solo mano de obra."
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InvoiceLineItemCard(
    item: InvoiceLineItem,
    isEditable: Boolean,
    strings: AppStrings,
    isEnglish: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                ) {
                    OriginBadge(
                        isFromInventory = item.isFromInventory,
                        isEnglish = isEnglish
                    )
                    Text(
                        text = item.productName.ifBlank { if (isEnglish) "Product" else "Producto" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (item.modelOrBarcode.isNotBlank()) {
                        Text(
                            text = item.modelOrBarcode,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (isEditable) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.size(Dimens.MinTouchTarget)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = strings.edit,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.size(Dimens.MinTouchTarget)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = strings.delete,
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
            ) {
                Text(
                    text = "${item.quantity} × ${formatCop(item.unitPriceCop)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatCop(item.lineTotalCop),
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun OriginBadge(
    isFromInventory: Boolean,
    isEnglish: Boolean
) {
    val containerColor = if (isFromInventory) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.tertiaryContainer
    }
    val contentColor = if (isFromInventory) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onTertiaryContainer
    }
    val icon = if (isFromInventory) Icons.Filled.Inventory2 else Icons.Filled.Handyman
    val label = if (isFromInventory) {
        if (isEnglish) "DB Inventory" else "Inventario BD"
    } else {
        if (isEnglish) "External / Hardware" else "Externo / Ferretería"
    }

    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = containerColor,
        contentColor = contentColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Dimens.ItemGap, vertical = Dimens.MicroGap),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun LaborAndNotesCard(
    mode: BillingMode,
    laborCostInput: String,
    laborCostCop: Long,
    quoteNotes: String,
    enabled: Boolean,
    isEnglish: Boolean,
    onLaborChange: (String) -> Unit,
    onNotesChange: (String) -> Unit
) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.FieldGap)
        ) {
            Text(
                text = if (isEnglish) "Labor & observations" else "Mano de obra y observaciones",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            M3TextField(
                value = laborCostInput,
                onValueChange = onLaborChange,
                label = if (isEnglish) "Labor cost (COP)" else "Mano de obra (COP)",
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Next,
                enabled = enabled,
                supportingText = if (laborCostCop > 0L) {
                    if (isEnglish) "Formatted: ${formatCop(laborCostCop)}"
                    else "Valor: ${formatCop(laborCostCop)}"
                } else {
                    if (isEnglish) "Enter amount in Colombian pesos (optional if selling products only)"
                    else "Ingresa el valor en pesos COP (opcional si solo facturas productos)"
                }
            )

            M3TextField(
                value = quoteNotes,
                onValueChange = onNotesChange,
                label = when (mode) {
                    BillingMode.QUOTE -> if (isEnglish) {
                        "Quote notes / observations (optional)"
                    } else {
                        "Notas / observaciones de la cotización (opcional)"
                    }
                    BillingMode.POS_INVOICE -> if (isEnglish) {
                        "Invoice notes / observations (optional)"
                    } else {
                        "Observaciones de la factura POS (opcional)"
                    }
                },
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Done,
                singleLine = false,
                minLines = 3,
                enabled = enabled
            )
        }
    }
}

@Composable
private fun QuoteTotalSummaryCard(
    materialsSubtotalCop: Long,
    laborCostCop: Long,
    totalCop: Long,
    inventoryItemCount: Int,
    externalItemCount: Int,
    isEnglish: Boolean
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
        ) {
            Text(
                text = if (isEnglish) "Quote summary" else "Resumen de cotización",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            KeyValueSummaryRow(
                label = if (isEnglish) "Equipment & materials" else "Equipos y materiales",
                value = formatCop(materialsSubtotalCop)
            )
            KeyValueSummaryRow(
                label = if (isEnglish) "Labor" else "Mano de obra",
                value = formatCop(laborCostCop)
            )

            if (inventoryItemCount > 0 || externalItemCount > 0) {
                Text(
                    text = if (isEnglish) {
                        "$inventoryItemCount from DB inventory · $externalItemCount external/hardware (DB stock is NOT modified when quoting)"
                    } else {
                        "$inventoryItemCount de inventario BD · $externalItemCount externos/ferretería (cotizar no descuenta stock)"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isEnglish) "TOTAL QUOTED" else "TOTAL COTIZADO",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = formatCop(totalCop),
                    style = MaterialTheme.typography.headlineSmall,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PosReceiptPreviewCard(
    state: TechnicianOrderBillingUiState,
    order: ServiceOrder,
    isEnglish: Boolean
) {
    val displayEmail = state.recipientEmail.trim().ifBlank { order.clientEmail.trim() }

    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        border = BorderStroke(
            width = 1.5.dp,
            color = if (state.isFinalized) {
                MaterialTheme.successColor
            } else {
                MaterialTheme.colorScheme.outline
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
        ) {
            // POS Receipt Header
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
            ) {
                Text(
                    text = "VANVAULT — SISTEMAS DE SEGURIDAD",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (isEnglish) {
                        "POS RECEIPT · ${state.invoiceNumber}"
                    } else {
                        "TIRILLA FACTURA POS · ${state.invoiceNumber}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Surface(
                    shape = MaterialTheme.shapes.extraSmall,
                    color = if (state.isFinalized) {
                        MaterialTheme.successContainerColor
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    contentColor = if (state.isFinalized) {
                        MaterialTheme.onSuccessContainerColor
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    }
                ) {
                    Text(
                        text = if (state.isFinalized) {
                            if (isEnglish) "FINALIZED & RECORDED" else "FINALIZADA Y GUARDADA"
                        } else {
                            if (isEnglish) "POS PREVIEW" else "VISTA PREVIA POS"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = Dimens.ItemGap, vertical = 2.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Client & Order Metadata
            ReceiptMetaRow(
                label = if (isEnglish) "Service" else "Tipo",
                value = requestTypeDisplayLabel(order.requestType, isEnglish)
            )
            ReceiptMetaRow(
                label = if (isEnglish) "Technician" else "Técnico",
                value = state.technicianName.ifBlank { order.technicianName }.ifBlank { "VanVault" }
            )
            ReceiptMetaRow(
                label = if (isEnglish) "Client" else "Cliente",
                value = order.clientName.ifBlank { if (isEnglish) "Client" else "Cliente" }
            )
            if (displayEmail.isNotBlank()) {
                ReceiptMetaRow(
                    label = if (isEnglish) "Email" else "Correo",
                    value = displayEmail
                )
            }
            if (order.fullAddress.isNotBlank()) {
                ReceiptMetaRow(
                    label = if (isEnglish) "Address" else "Dirección",
                    value = order.fullAddress
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Itemized lines in POS style
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isEnglish) "ITEM / QTY" else "DETALLE / CANT.",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "SUBTOTAL",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (state.lineItems.isEmpty()) {
                Text(
                    text = if (isEnglish) "No products or materials listed." else "Sin productos ni materiales registrados.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)) {
                    state.lineItems.forEach { item ->
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.productName,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(Dimens.ItemGap))
                                Text(
                                    text = if (item.isFromInventory) "[BD]" else "[EXT]",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = if (item.isFromInventory) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.tertiary
                                    }
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${item.quantity} × ${formatCop(item.unitPriceCop)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = formatCop(item.lineTotalCop),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Totals
            if (state.lineItems.isNotEmpty()) {
                KeyValueSummaryRow(
                    label = if (isEnglish) "Materials subtotal" else "Subtotal materiales",
                    value = formatCop(state.materialsSubtotalCop)
                )
            }
            KeyValueSummaryRow(
                label = if (isEnglish) "Labor" else "Mano de obra",
                value = formatCop(state.laborCostCop)
            )

            HorizontalDivider(
                thickness = 1.5.dp,
                color = MaterialTheme.colorScheme.outline
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
            ) {
                Text(
                    text = if (isEnglish) "TOTAL DUE (COP)" else "TOTAL A PAGAR (COP)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = formatCop(state.totalCop),
                    style = MaterialTheme.typography.headlineSmall,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Automatic inventory deduction summary
            Surface(
                shape = MaterialTheme.shapes.small,
                color = if (state.totalInventoryUnitsToDeduct > 0 && !state.isFinalized) {
                    MaterialTheme.warningContainerColor
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                contentColor = if (state.totalInventoryUnitsToDeduct > 0 && !state.isFinalized) {
                    MaterialTheme.onWarningContainerColor
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(Dimens.CardGap),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Inventory2,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = buildInventoryDeductionNote(
                            units = state.totalInventoryUnitsToDeduct,
                            isFinalized = state.isFinalized,
                            isEnglish = isEnglish
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // DVR 1-year warranty notice if applicable
            if (state.hasDvrEquipment) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(Dimens.CardGap),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isEnglish) {
                                "1-year DVR warranty clause will be included automatically in the POS PDF."
                            } else {
                                "La cláusula de garantía DVR de 1 año se incluirá automáticamente en el PDF."
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PosRecipientEmailCard(
    recipientEmail: String,
    emailError: String?,
    strings: AppStrings,
    isEnglish: Boolean,
    onEmailChange: (String) -> Unit
) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
            ) {
                Icon(
                    imageVector = Icons.Filled.PictureAsPdf,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(Dimens.IconSize)
                )
                Text(
                    text = if (isEnglish) {
                        "Client email for POS PDF invoice"
                    } else {
                        "Correo del cliente para factura PDF"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            M3TextField(
                value = recipientEmail,
                onValueChange = onEmailChange,
                label = strings.emailLabel,
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Done,
                isError = emailError != null,
                errorMessage = emailError,
                supportingText = if (isEnglish) {
                    "Pre-filled from database. You can edit it before sending the PDF."
                } else {
                    "Prellenado desde la base de datos. Puedes editarlo antes de enviar el PDF."
                }
            )
        }
    }
}

@Composable
private fun PosActionsSection(
    state: TechnicianOrderBillingUiState,
    isEnglish: Boolean,
    onRequestFinalize: () -> Unit,
    onSendPdfEmail: () -> Unit,
    onFinishAndReturn: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
    ) {
        if (!state.isFinalized) {
            LoadingButton(
                text = if (isEnglish) {
                    "Finish job & save sale"
                } else {
                    "Finalizar trabajo y guardar venta"
                },
                loadingText = if (isEnglish) {
                    "Saving sale..."
                } else {
                    "Guardando venta..."
                },
                isLoading = state.isSubmitting,
                enabled = state.canSubmit,
                onClick = onRequestFinalize,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedButton(
                onClick = onSendPdfEmail,
                enabled = state.canGeneratePdf && !state.isSubmitting,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Dimens.MinTouchTarget)
            ) {
                if (state.isGeneratingPdf) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(Dimens.ItemGap))
                } else {
                    Icon(
                        imageVector = Icons.Filled.Email,
                        contentDescription = null,
                        modifier = Modifier.size(Dimens.IconSize)
                    )
                    Spacer(modifier = Modifier.width(Dimens.ItemGap))
                }
                Text(
                    text = if (isEnglish) {
                        "Send POS PDF invoice by email"
                    } else {
                        "Enviar factura PDF por correo"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
        } else {
            LoadingButton(
                text = if (isEnglish) {
                    "Send POS PDF invoice by email"
                } else {
                    "Enviar factura PDF por correo"
                },
                loadingText = if (isEnglish) {
                    "Generating PDF..."
                } else {
                    "Generando PDF..."
                },
                isLoading = state.isGeneratingPdf,
                enabled = state.canGeneratePdf,
                onClick = onSendPdfEmail,
                modifier = Modifier.fillMaxWidth()
            )

            FilledTonalButton(
                onClick = onFinishAndReturn,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Dimens.ButtonHeight)
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(Dimens.IconSize)
                )
                Spacer(modifier = Modifier.width(Dimens.ItemGap))
                Text(
                    text = if (isEnglish) "Finish & go back" else "Finalizar y volver",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ValidationErrorBanner(
    message: String,
    onDismiss: () -> Unit,
    closeLabel: String
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                liveRegion = LiveRegionMode.Polite
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = Dimens.CardPadding, top = Dimens.ItemGap, bottom = Dimens.ItemGap, end = Dimens.ItemGap),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(Dimens.IconSize)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(Dimens.MinTouchTarget)
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = closeLabel
                )
            }
        }
    }
}

// =========================================================================
// Dialogs (Inventory Picker, External Ad-Hoc Item, Edit Line Item)
// =========================================================================

@Composable
private fun InventoryProductPickerDialog(
    products: List<Product>,
    currentCartQuantities: Map<String, Int>,
    mode: BillingMode,
    strings: AppStrings,
    isEnglish: Boolean,
    onDismiss: () -> Unit,
    onAddProduct: (Product, Int, Long) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedProduct by remember { mutableStateOf<Product?>(null) }
    var quantityInput by remember { mutableStateOf("1") }
    var unitPriceInput by remember { mutableStateOf("") }
    var qtyError by remember { mutableStateOf<String?>(null) }
    var priceError by remember { mutableStateOf<String?>(null) }

    val filteredProducts = remember(products, searchQuery) {
        val normalizedQuery = normalizeSearch(searchQuery)
        if (normalizedQuery.isBlank()) {
            products
        } else {
            val tokens = normalizedQuery.split(Regex("\\s+")).filter { it.isNotBlank() }
            products.filter { product ->
                val haystack = normalizeSearch("${product.name} ${product.modelOrBarcode}")
                tokens.all { token -> haystack.contains(token) }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 620.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(Dimens.CardPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
            ) {
                // Dialog title bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (selectedProduct == null) {
                            if (isEnglish) "Pick from inventory" else "Seleccionar del inventario"
                        } else {
                            if (isEnglish) "Set quantity & price" else "Cantidad y precio"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(Dimens.MinTouchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = strings.close
                        )
                    }
                }

                val currentSelection = selectedProduct
                if (currentSelection == null) {
                    // Step 1: Search & choose in-stock product (fixed-height LazyColumn, zero nested scroll)
                    M3TextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = strings.searchProductHint,
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Search,
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.size(Dimens.MinTouchTarget)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = strings.clearSearch
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = strings.search,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    )

                    if (filteredProducts.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 140.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (products.isEmpty()) {
                                    if (isEnglish) {
                                        "No products with stock > 0 in inventory."
                                    } else {
                                        "No hay productos con stock disponible en el inventario."
                                    }
                                } else {
                                    strings.noResultsTitle
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .heightIn(min = 140.dp, max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                        ) {
                            items(
                                items = filteredProducts,
                                key = { it.id }
                            ) { product ->
                                val alreadyAdded = currentCartQuantities[product.id] ?: 0
                                InventoryPickerProductRow(
                                    product = product,
                                    alreadyInListQty = alreadyAdded,
                                    unitsSuffix = strings.unitsSuffix,
                                    isEnglish = isEnglish,
                                    onClick = {
                                        selectedProduct = product
                                        quantityInput = "1"
                                        val suggestedPriceCop = StorePricingPolicy.calculateRetailPriceCop(product)
                                            .takeIf { it > 0L }
                                            ?: (product.unitPrice.cents / 100L).coerceAtLeast(0L)
                                        unitPriceInput = suggestedPriceCop
                                            .takeIf { it > 0L }
                                            ?.toString()
                                            .orEmpty()
                                        qtyError = null
                                        priceError = null
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.heightIn(min = Dimens.MinTouchTarget)
                        ) {
                            Text(strings.cancel)
                        }
                    }
                } else {
                    // Step 2: Configure manual numeric quantity (1+) and editable unit price
                    val parsedQty = quantityInput.toIntOrNull() ?: 0
                    val parsedPrice = unitPriceInput.toLongOrNull() ?: 0L
                    val alreadyAdded = currentCartQuantities[currentSelection.id] ?: 0
                    val totalRequestedForProduct = alreadyAdded + parsedQty
                    val exceedsStock = totalRequestedForProduct > currentSelection.quantity

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(Dimens.CardGap),
                                verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = currentSelection.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = { selectedProduct = null },
                                        modifier = Modifier.heightIn(min = Dimens.MinTouchTarget)
                                    ) {
                                        Text(if (isEnglish) "Change" else "Cambiar")
                                    }
                                }
                                if (currentSelection.modelOrBarcode.isNotBlank()) {
                                    Text(
                                        text = currentSelection.modelOrBarcode,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                val suggestedRetailMoney = remember(currentSelection) {
                                    StorePricingPolicy.calculateRetailPriceMoney(currentSelection)
                                }
                                Text(
                                    text = if (isEnglish) {
                                        "DB Stock: ${currentSelection.quantity} ${strings.unitsSuffix} · Cost: ${currentSelection.unitPrice.toDisplayString(COLOMBIA_LOCALE)} · Retail: ${suggestedRetailMoney.toDisplayString(COLOMBIA_LOCALE)}"
                                    } else {
                                        "Stock BD: ${currentSelection.quantity} ${strings.unitsSuffix} · Costo: ${currentSelection.unitPrice.toDisplayString(COLOMBIA_LOCALE)} · Venta: ${suggestedRetailMoney.toDisplayString(COLOMBIA_LOCALE)}"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        M3TextField(
                            value = quantityInput,
                            onValueChange = { raw ->
                                quantityInput = raw.filter { it.isDigit() }.take(4)
                                qtyError = null
                            },
                            label = if (isEnglish) "Quantity (1+)" else "Cantidad (1+)",
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next,
                            isError = qtyError != null,
                            errorMessage = qtyError,
                            supportingText = if (alreadyAdded > 0) {
                                if (isEnglish) "Already in list: $alreadyAdded ${strings.unitsSuffix}"
                                else "Ya agregadas: $alreadyAdded ${strings.unitsSuffix}"
                            } else {
                                null
                            }
                        )

                        if (exceedsStock && parsedQty > 0) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.warningContainerColor,
                                contentColor = MaterialTheme.onWarningContainerColor,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(Dimens.ItemGap),
                                    horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Warning,
                                        contentDescription = null,
                                        tint = MaterialTheme.warningColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (mode == BillingMode.POS_INVOICE) {
                                            if (isEnglish) {
                                                "Requested quantity ($totalRequestedForProduct) exceeds current DB stock (${currentSelection.quantity}). Stock will clamp at 0."
                                            } else {
                                                "La cantidad ($totalRequestedForProduct) supera el stock actual (${currentSelection.quantity}). El stock quedará en 0."
                                            }
                                        } else {
                                            if (isEnglish) {
                                                "Exceeds current stock (${currentSelection.quantity}). Allowed for quotes."
                                            } else {
                                                "Supera el stock actual (${currentSelection.quantity}). Permitido en cotización."
                                            }
                                        },
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }

                        M3TextField(
                            value = unitPriceInput,
                            onValueChange = { raw ->
                                unitPriceInput = raw.filter { it.isDigit() }.take(12)
                                priceError = null
                            },
                            label = if (isEnglish) "Unit price (COP)" else "Precio unitario (COP)",
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done,
                            isError = priceError != null,
                            errorMessage = priceError,
                            supportingText = if (parsedPrice > 0L) {
                                formatCop(parsedPrice)
                            } else {
                                if (isEnglish) "Editable if needed for this order"
                                else "Editable si necesitas ajustar el precio"
                            }
                        )

                        if (parsedQty > 0 && parsedPrice > 0L) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(Dimens.CardGap),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isEnglish) "Line subtotal" else "Subtotal línea",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = formatCop(parsedPrice * parsedQty),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap, Alignment.End)
                    ) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.heightIn(min = Dimens.MinTouchTarget)
                        ) {
                            Text(strings.cancel)
                        }
                        Button(
                            onClick = {
                                val validQty = quantityInput.toIntOrNull()
                                val validPrice = unitPriceInput.toLongOrNull()
                                if (validQty == null || validQty < 1) {
                                    qtyError = if (isEnglish) "Enter a quantity of 1 or more"
                                    else "Ingresa una cantidad mayor o igual a 1"
                                }
                                if (validPrice == null || validPrice <= 0L) {
                                    priceError = if (isEnglish) "Enter a unit price greater than 0"
                                    else "Ingresa un precio unitario mayor a $0"
                                }
                                if (validQty != null && validQty >= 1 && validPrice != null && validPrice > 0L) {
                                    onAddProduct(currentSelection, validQty, validPrice)
                                }
                            },
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.heightIn(min = Dimens.MinTouchTarget)
                        ) {
                            Text(
                                text = strings.add,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InventoryPickerProductRow(
    product: Product,
    alreadyInListQty: Int,
    unitsSuffix: String,
    isEnglish: Boolean,
    onClick: () -> Unit
) {
    val retailPriceMoney = remember(product) {
        StorePricingPolicy.calculateRetailPriceMoney(product)
    }
    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.MinTouchTarget)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.small,
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardGap),
            verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
        ) {
            Text(
                text = product.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (product.modelOrBarcode.isNotBlank()) {
                Text(
                    text = product.modelOrBarcode,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.extraSmall,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ) {
                        Text(
                            text = "Stock: ${product.quantity} $unitsSuffix",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (alreadyInListQty > 0) {
                        Text(
                            text = if (isEnglish) "($alreadyInListQty added)" else "($alreadyInListQty en lista)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = retailPriceMoney.toDisplayString(COLOMBIA_LOCALE),
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (isEnglish) {
                            "Cost: ${product.unitPrice.toDisplayString(COLOMBIA_LOCALE)}"
                        } else {
                            "Costo: ${product.unitPrice.toDisplayString(COLOMBIA_LOCALE)}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ExternalAdHocItemDialog(
    strings: AppStrings,
    isEnglish: Boolean,
    onDismiss: () -> Unit,
    onAddExternal: (name: String, reference: String, quantity: Int, unitPriceCop: Long) -> Unit
) {
    var nameInput by remember { mutableStateOf("") }
    var referenceInput by remember { mutableStateOf("") }
    var quantityInput by remember { mutableStateOf("1") }
    var unitPriceInput by remember { mutableStateOf("") }

    var nameError by remember { mutableStateOf<String?>(null) }
    var qtyError by remember { mutableStateOf<String?>(null) }
    var priceError by remember { mutableStateOf<String?>(null) }

    val parsedQty = quantityInput.toIntOrNull() ?: 0
    val parsedPrice = unitPriceInput.toLongOrNull() ?: 0L

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 620.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(Dimens.CardPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isEnglish) {
                            "External / hardware item"
                        } else {
                            "Producto externo / ferretería"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(Dimens.MinTouchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = strings.close
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(Dimens.CardGap),
                            horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Handyman,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isEnglish) {
                                    "Temporary item only for this order. It will NOT be added to or deducted from DB inventory."
                                } else {
                                    "Ítem temporal solo para esta orden. NO se agregará ni descontará del inventario en BD."
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    M3TextField(
                        value = nameInput,
                        onValueChange = {
                            nameInput = it.take(120)
                            nameError = null
                        },
                        label = if (isEnglish) "Product or material name" else "Nombre del producto o material",
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next,
                        isError = nameError != null,
                        errorMessage = nameError
                    )

                    M3TextField(
                        value = referenceInput,
                        onValueChange = { referenceInput = it.take(80) },
                        label = if (isEnglish) "Reference / store (optional)" else "Referencia / detalle (opcional)",
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next
                    )

                    M3TextField(
                        value = quantityInput,
                        onValueChange = { raw ->
                            quantityInput = raw.filter { it.isDigit() }.take(4)
                            qtyError = null
                        },
                        label = if (isEnglish) "Quantity (1+)" else "Cantidad (1+)",
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next,
                        isError = qtyError != null,
                        errorMessage = qtyError
                    )

                    M3TextField(
                        value = unitPriceInput,
                        onValueChange = { raw ->
                            unitPriceInput = raw.filter { it.isDigit() }.take(12)
                            priceError = null
                        },
                        label = if (isEnglish) "Unit price (COP)" else "Precio unitario (COP)",
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                        isError = priceError != null,
                        errorMessage = priceError,
                        supportingText = if (parsedPrice > 0L) formatCop(parsedPrice) else null
                    )

                    if (parsedQty > 0 && parsedPrice > 0L) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(Dimens.CardGap),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isEnglish) "Line subtotal" else "Subtotal línea",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = formatCop(parsedPrice * parsedQty),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap, Alignment.End)
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = Dimens.MinTouchTarget)
                    ) {
                        Text(strings.cancel)
                    }
                    Button(
                        onClick = {
                            val trimmedName = nameInput.trim()
                            val validQty = quantityInput.toIntOrNull()
                            val validPrice = unitPriceInput.toLongOrNull()

                            if (trimmedName.length < 2) {
                                nameError = if (isEnglish) "Enter a descriptive name"
                                else "Ingresa el nombre del producto o material"
                            }
                            if (validQty == null || validQty < 1) {
                                qtyError = if (isEnglish) "Enter a quantity of 1 or more"
                                else "Ingresa una cantidad mayor o igual a 1"
                            }
                            if (validPrice == null || validPrice <= 0L) {
                                priceError = if (isEnglish) "Enter a unit price greater than 0"
                                else "Ingresa un precio unitario mayor a $0"
                            }

                            if (trimmedName.length >= 2 &&
                                validQty != null && validQty >= 1 &&
                                validPrice != null && validPrice > 0L
                            ) {
                                onAddExternal(trimmedName, referenceInput.trim(), validQty, validPrice)
                            }
                        },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.heightIn(min = Dimens.MinTouchTarget)
                    ) {
                        Text(
                            text = strings.add,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditLineItemDialog(
    item: InvoiceLineItem,
    availableStock: Int?,
    strings: AppStrings,
    isEnglish: Boolean,
    onDismiss: () -> Unit,
    onSave: (quantity: Int, unitPriceCop: Long, updatedName: String?, updatedModel: String?) -> Unit
) {
    var nameInput by remember(item) { mutableStateOf(item.productName) }
    var modelInput by remember(item) { mutableStateOf(item.modelOrBarcode) }
    var quantityInput by remember(item) { mutableStateOf(item.quantity.coerceAtLeast(1).toString()) }
    var unitPriceInput by remember(item) {
        mutableStateOf(item.unitPriceCop.takeIf { it > 0L }?.toString().orEmpty())
    }

    var nameError by remember { mutableStateOf<String?>(null) }
    var qtyError by remember { mutableStateOf<String?>(null) }
    var priceError by remember { mutableStateOf<String?>(null) }

    val parsedQty = quantityInput.toIntOrNull() ?: 0
    val parsedPrice = unitPriceInput.toLongOrNull() ?: 0L

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 600.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(Dimens.CardPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isEnglish) "Edit item" else "Editar ítem",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(Dimens.MinTouchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = strings.close
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
                ) {
                    OriginBadge(
                        isFromInventory = item.isFromInventory,
                        isEnglish = isEnglish
                    )

                    if (item.isFromInventory) {
                        Text(
                            text = item.productName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (item.modelOrBarcode.isNotBlank()) {
                            Text(
                                text = item.modelOrBarcode,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (availableStock != null) {
                            Text(
                                text = if (isEnglish) {
                                    "Current DB stock: $availableStock ${strings.unitsSuffix}"
                                } else {
                                    "Stock actual en BD: $availableStock ${strings.unitsSuffix}"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    } else {
                        M3TextField(
                            value = nameInput,
                            onValueChange = {
                                nameInput = it.take(120)
                                nameError = null
                            },
                            label = if (isEnglish) "Item name" else "Nombre del ítem",
                            isError = nameError != null,
                            errorMessage = nameError
                        )
                        M3TextField(
                            value = modelInput,
                            onValueChange = { modelInput = it.take(80) },
                            label = if (isEnglish) "Reference (optional)" else "Referencia (opcional)"
                        )
                    }

                    M3TextField(
                        value = quantityInput,
                        onValueChange = { raw ->
                            quantityInput = raw.filter { it.isDigit() }.take(4)
                            qtyError = null
                        },
                        label = if (isEnglish) "Quantity (1+)" else "Cantidad (1+)",
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next,
                        isError = qtyError != null,
                        errorMessage = qtyError
                    )

                    M3TextField(
                        value = unitPriceInput,
                        onValueChange = { raw ->
                            unitPriceInput = raw.filter { it.isDigit() }.take(12)
                            priceError = null
                        },
                        label = if (isEnglish) "Unit price (COP)" else "Precio unitario (COP)",
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                        isError = priceError != null,
                        errorMessage = priceError,
                        supportingText = if (parsedPrice > 0L) formatCop(parsedPrice) else null
                    )

                    if (parsedQty > 0 && parsedPrice > 0L) {
                        KeyValueSummaryRow(
                            label = if (isEnglish) "Updated subtotal" else "Subtotal actualizado",
                            value = formatCop(parsedPrice * parsedQty)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap, Alignment.End)
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = Dimens.MinTouchTarget)
                    ) {
                        Text(strings.cancel)
                    }
                    Button(
                        onClick = {
                            val trimmedName = nameInput.trim()
                            val validQty = quantityInput.toIntOrNull()
                            val validPrice = unitPriceInput.toLongOrNull()

                            if (!item.isFromInventory && trimmedName.length < 2) {
                                nameError = if (isEnglish) "Enter a valid name" else "Ingresa un nombre válido"
                            }
                            if (validQty == null || validQty < 1) {
                                qtyError = if (isEnglish) "Enter a quantity of 1 or more"
                                else "Ingresa una cantidad mayor o igual a 1"
                            }
                            if (validPrice == null || validPrice <= 0L) {
                                priceError = if (isEnglish) "Enter a unit price greater than 0"
                                else "Ingresa un precio unitario mayor a $0"
                            }

                            val nameOk = item.isFromInventory || trimmedName.length >= 2
                            if (nameOk && validQty != null && validQty >= 1 && validPrice != null && validPrice > 0L) {
                                onSave(
                                    validQty,
                                    validPrice,
                                    if (item.isFromInventory) null else trimmedName,
                                    if (item.isFromInventory) null else modelInput.trim()
                                )
                            }
                        },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.heightIn(min = Dimens.MinTouchTarget)
                    ) {
                        Text(
                            text = strings.save,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

// =========================================================================
// Small Reusable Helpers & Formatters
// =========================================================================

@Composable
private fun RequestTypeBadge(
    requestType: ServiceRequestType,
    isEnglish: Boolean
) {
    val (containerColor, contentColor) = when (requestType) {
        ServiceRequestType.MAINTENANCE ->
            MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        ServiceRequestType.QUOTATION ->
            MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        ServiceRequestType.PRODUCT_SALE ->
            MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
    }

    Surface(
        shape = MaterialTheme.shapes.small,
        color = containerColor,
        contentColor = contentColor
    ) {
        Text(
            text = requestTypeDisplayLabel(requestType, isEnglish),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = Dimens.ItemGap, vertical = Dimens.MicroGap)
        )
    }
}

@Composable
private fun InfoDetailRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = "$label: $value"
            },
        horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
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

@Composable
private fun ReceiptMetaRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.32f)
        )
        Spacer(modifier = Modifier.width(Dimens.ItemGap))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.68f)
        )
    }
}

@Composable
private fun KeyValueSummaryRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun categoryIcon(category: QuoteOptionCategory): ImageVector = when (category) {
    QuoteOptionCategory.CAMERA_SYSTEM -> Icons.Filled.Videocam
    QuoteOptionCategory.WIRELESS_CAMERA -> Icons.Filled.Wifi
    QuoteOptionCategory.ALARM_SYSTEM -> Icons.Filled.Security
    QuoteOptionCategory.NETWORK_INFRASTRUCTURE -> Icons.Filled.Router
    QuoteOptionCategory.LED_LAMP -> Icons.Filled.Lightbulb
    QuoteOptionCategory.PRODUCT_PURCHASE -> Icons.Filled.ShoppingBag
}

private fun requestTypeDisplayLabel(
    requestType: ServiceRequestType,
    isEnglish: Boolean
): String = when (requestType) {
    ServiceRequestType.MAINTENANCE -> if (isEnglish) "Maintenance" else "Mantenimiento"
    ServiceRequestType.QUOTATION -> if (isEnglish) "Quotation" else "Cotización"
    ServiceRequestType.PRODUCT_SALE -> if (isEnglish) "Product sale" else "Venta de productos"
}

private fun formatCop(amountCop: Long): String =
    Money.ofCop(amountCop.coerceAtLeast(0L)).toDisplayString(COLOMBIA_LOCALE)

private fun normalizeSearch(input: String): String {
    val decomposed = Normalizer.normalize(input.trim(), Normalizer.Form.NFD)
    return DIACRITICS_REGEX.replace(decomposed, "").lowercase(Locale.ROOT)
}

private fun formatSpecKeyLabel(rawKey: String): String {
    val key = rawKey.trim()
    val known = mapOf(
        "brand" to "Marca",
        "marca" to "Marca",
        "resolution" to "Resolución",
        "resolucion" to "Resolución",
        "cameraCount" to "Cantidad de cámaras",
        "cameras" to "Cámaras",
        "dvrChannels" to "Canales DVR",
        "dvrResolution" to "Resolución DVR",
        "hardDrive" to "Disco duro",
        "hardDriveCapacity" to "Capacidad disco duro",
        "capacity" to "Capacidad",
        "conduitType" to "Tubería",
        "tuberia" to "Tubería",
        "points" to "Puntos de red",
        "networkPoints" to "Puntos de red",
        "shape" to "Forma",
        "forma" to "Forma",
        "size" to "Tamaño",
        "tamano" to "Tamaño",
        "model" to "Modelo",
        "modelo" to "Modelo",
        "location" to "Ubicación",
        "notes" to "Notas",
        "sensors" to "Sensores",
        "zones" to "Zonas"
    )
    known[key]?.let { return it }
    known[key.lowercase(Locale.ROOT)]?.let { return it }

    return key
        .replace("_", " ")
        .replace(Regex("([a-z])([A-Z])"), "$1 $2")
        .trim()
        .replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(COLOMBIA_LOCALE) else ch.toString()
        }
}

private fun buildInventoryDeductionNote(
    units: Int,
    isFinalized: Boolean,
    isEnglish: Boolean
): String = when {
    isFinalized && units > 0 -> if (isEnglish) {
        "$units DB inventory unit(s) were deducted from /inventory. External items did not affect stock."
    } else {
        "Se descontaron $units ud(s). del inventario BD (/inventory). Los ítems externos no modificaron el stock."
    }

    isFinalized -> if (isEnglish) {
        "No DB inventory units were deducted (labor or external items only)."
    } else {
        "No se descontaron unidades del inventario BD (solo mano de obra o ítems externos)."
    }

    units > 0 -> if (isEnglish) {
        "$units DB inventory unit(s) will be deducted automatically upon finalizing. External items will not modify stock."
    } else {
        "Se descontarán $units ud(s). del inventario BD al finalizar. Los ítems externos no afectan el inventario."
    }

    else -> if (isEnglish) {
        "No DB inventory units will be deducted (labor or external items only)."
    } else {
        "No se descontarán unidades del inventario BD (solo mano de obra o ítems externos)."
    }
}

private fun buildFinalizeConfirmationMessage(
    state: TechnicianOrderBillingUiState,
    isEnglish: Boolean
): String {
    val units = state.totalInventoryUnitsToDeduct
    return if (isEnglish) {
        buildString {
            append("This will record the sale in VanVault and mark the service order as completed.")
            if (units > 0) {
                append(" $units unit(s) will be deducted from the database inventory.")
            }
            append(" You will still be able to send the POS PDF invoice by email right after.")
        }
    } else {
        buildString {
            append("Se registrará la venta real en VanVault y la orden quedará marcada como completada.")
            if (units > 0) {
                append(" Se descontarán $units ud(s). del inventario en la base de datos.")
            }
            append(" Inmediatamente después podrás enviar la factura PDF por correo al cliente.")
        }
    }
}

private fun buildPosEmailBody(
    pdfData: PosInvoicePdfData,
    formattedTotal: String,
    isEnglish: Boolean
): String {
    val client = pdfData.clientName.ifBlank { if (isEnglish) "Valued client" else "Estimado cliente" }
    val tech = pdfData.technicianName.ifBlank { "VanVault" }
    val address = listOf(pdfData.address.trim(), pdfData.neighborhood.trim())
        .filter { it.isNotBlank() }
        .joinToString(" · ")

    return if (isEnglish) {
        buildString {
            appendLine("Hello $client,")
            appendLine()
            appendLine("Attached you will find your VanVault POS invoice in PDF format.")
            appendLine("Invoice No.: ${pdfData.invoiceNumber}")
            if (pdfData.requestTypeLabel.isNotBlank()) {
                appendLine("Service: ${pdfData.requestTypeLabel}")
            }
            if (address.isNotBlank()) {
                appendLine("Address: $address")
            }
            appendLine("Technician: $tech")
            appendLine("Total: $formattedTotal")
            appendLine()
            append("Thank you for trusting VanVault.")
        }
    } else {
        buildString {
            appendLine("Hola $client,")
            appendLine()
            appendLine("Adjuntamos tu factura POS de VanVault en formato PDF.")
            appendLine("Factura N.º: ${pdfData.invoiceNumber}")
            if (pdfData.requestTypeLabel.isNotBlank()) {
                appendLine("Servicio: ${pdfData.requestTypeLabel}")
            }
            if (address.isNotBlank()) {
                appendLine("Dirección: $address")
            }
            appendLine("Técnico responsable: $tech")
            appendLine("Total pagado: $formattedTotal")
            appendLine()
            append("Gracias por confiar en VanVault — Sistemas de Seguridad.")
        }
    }
}
