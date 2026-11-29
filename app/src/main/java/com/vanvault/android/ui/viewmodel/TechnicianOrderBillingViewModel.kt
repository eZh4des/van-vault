package com.vanvault.android.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vanvault.android.domain.model.InvoiceLineItem
import com.vanvault.android.domain.model.Product
import com.vanvault.android.domain.model.QuoteCartItem
import com.vanvault.android.domain.model.SaleLineItem
import com.vanvault.android.domain.model.SaleRecord
import com.vanvault.android.domain.model.SaleType
import com.vanvault.android.domain.model.ServiceOrder
import com.vanvault.android.domain.model.ServiceRequestType
import com.vanvault.android.domain.model.ServiceStatus
import com.vanvault.android.domain.model.StorePricingPolicy
import com.vanvault.android.domain.repository.ProductRepository
import com.vanvault.android.domain.repository.SalesRepository
import com.vanvault.android.domain.repository.ServiceRepository
import com.vanvault.android.domain.repository.UserRepository
import com.vanvault.android.ui.util.PosInvoicePdfData
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import javax.inject.Inject

/**
 * Modo operativo de la pantalla de facturación y cotización del técnico.
 */
enum class BillingMode {
    QUOTE,
    POS_INVOICE;

    companion object {
        fun fromKey(key: String?): BillingMode =
            entries.firstOrNull { it.name.equals(key?.trim(), ignoreCase = true) }
                ?: POS_INVOICE
    }
}

/**
 * Estado UDF inmutable para [TechnicianOrderBillingViewModel].
 */
data class TechnicianOrderBillingUiState(
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    val isGeneratingPdf: Boolean = false,
    val mode: BillingMode = BillingMode.QUOTE,
    val order: ServiceOrder? = null,
    val technicianId: String = "",
    val technicianName: String = "",
    val availableInventory: List<Product> = emptyList(),
    val lineItems: List<InvoiceLineItem> = emptyList(),
    val laborCostInput: String = "",
    val quoteNotes: String = "",
    val recipientEmail: String = "",
    val isQuoteSubmitted: Boolean = false,
    val isFinalized: Boolean = false,
    val finalizedSaleId: String = "",
    val finalizedAtMillis: Long = 0L,
    val loadError: String? = null,
    val validationError: String? = null
) {
    val laborCostCop: Long
        get() = laborCostInput.filter { it.isDigit() }.toLongOrNull()?.coerceAtLeast(0L) ?: 0L

    val materialsSubtotalCop: Long
        get() = lineItems.sumOf { it.lineTotalCop }

    val totalCop: Long
        get() = materialsSubtotalCop + laborCostCop

    val inStockInventory: List<Product>
        get() = availableInventory.filter { it.quantity > 0 }

    val inventoryDeductionQuantities: Map<String, Int>
        get() = lineItems
            .filter { it.isFromInventory && it.productId.isNotBlank() && it.quantity > 0 }
            .groupBy { it.productId }
            .mapValues { (_, items) -> items.sumOf { it.quantity } }

    val totalInventoryUnitsToDeduct: Int
        get() = inventoryDeductionQuantities.values.sum()

    val hasDvrEquipment: Boolean
        get() = lineItems.any { item ->
            val combined = "${item.productName} ${item.modelOrBarcode}".uppercase(Locale.ROOT)
            combined.contains("DVR") || combined.contains("XVR")
        }

    val invoiceNumber: String
        get() {
            val suffix = finalizedSaleId.ifBlank { order?.id.orEmpty() }
                .replace("-", "")
                .takeLast(8)
                .uppercase(Locale.ROOT)
            return if (suffix.isNotBlank()) "VV-$suffix" else "VV-POS"
        }

    val canSubmit: Boolean
        get() = order != null &&
            !isLoading &&
            !isSubmitting &&
            !isFinalized &&
            !isQuoteSubmitted &&
            totalCop > 0L

    val canGeneratePdf: Boolean
        get() = order != null &&
            !isLoading &&
            !isGeneratingPdf &&
            totalCop > 0L
}

/**
 * Eventos one-shot emitidos por [TechnicianOrderBillingViewModel].
 */
sealed interface TechnicianBillingEffect {
    data class ShowMessage(val message: String) : TechnicianBillingEffect
    data class QuoteSent(val message: String) : TechnicianBillingEffect
    data class PosSaleFinalized(val saleId: String, val message: String) : TechnicianBillingEffect
}

/**
 * ViewModel para los flujos de cotización técnica ([BillingMode.QUOTE]) y cierre con factura POS
 * ([BillingMode.POS_INVOICE]).
 *
 * Responsabilidades:
 *  - Cargar la orden real desde `/services/{serviceId}` y el inventario real desde `/inventory`.
 *  - Pre-poblar inteligentemente ítems de factura según el origen de la orden (cotización aprobada,
 *    venta de productos o mantenimiento).
 *  - Gestionar líneas de inventario BD (`isFromInventory = true`) e ítems externos/ferretería
 *    (`isFromInventory = false`, sin modificar `/inventory`).
 *  - Enviar cotizaciones al cliente (`submitTechnicianQuote`).
 *  - Finalizar trabajos POS: descontar SOLO ítems de inventario BD, registrar venta real en `/sales`
 *    y completar la orden en `/services` preservando el comprobante listo para exportar en PDF ($0).
 */
@HiltViewModel
class TechnicianOrderBillingViewModel @Inject constructor(
    private val serviceRepository: ServiceRepository,
    private val productRepository: ProductRepository,
    private val salesRepository: SalesRepository,
    private val userRepository: UserRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(TechnicianOrderBillingUiState())
    val uiState: StateFlow<TechnicianOrderBillingUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<TechnicianBillingEffect>(extraBufferCapacity = 4)
    val effects: SharedFlow<TechnicianBillingEffect> = _effects.asSharedFlow()

    private var loadedServiceId: String? = null
    private var loadedMode: BillingMode? = null
    private var loadJob: Job? = null

    init {
        observeInventoryStream()
        observeCurrentTechnicianProfile()
    }

    private fun observeInventoryStream() {
        viewModelScope.launch {
            productRepository.observeInventory()
                .catch { emit(emptyList()) }
                .collect { products ->
                    val sorted = products.sortedBy { it.name.lowercase(Locale.ROOT) }
                    _uiState.update { it.copy(availableInventory = sorted) }
                }
        }
    }

    private fun observeCurrentTechnicianProfile() {
        viewModelScope.launch {
            userRepository.observeCurrentProfile()
                .catch { emit(null) }
                .collect { profile ->
                    if (profile != null) {
                        _uiState.update { state ->
                            state.copy(
                                technicianId = profile.uid.ifBlank { state.technicianId },
                                technicianName = profile.displayName.ifBlank { state.technicianName }
                            )
                        }
                    }
                }
        }
    }

    /**
     * Carga la orden [serviceId] en el modo [mode], aplicando pre-población inteligente.
     * Evita reiniciar ediciones locales si ya se cargó la misma combinación `(serviceId, mode)`.
     */
    fun loadOrder(
        serviceId: String,
        mode: BillingMode,
        forceReload: Boolean = false
    ) {
        if (!forceReload &&
            loadedServiceId == serviceId &&
            loadedMode == mode &&
            _uiState.value.order != null
        ) {
            return
        }

        loadedServiceId = serviceId
        loadedMode = mode
        loadJob?.cancel()

        loadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    mode = mode,
                    loadError = null,
                    validationError = null
                )
            }

            if (serviceId.isBlank()) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        order = null,
                        loadError = "No se recibió un identificador de orden válido."
                    )
                }
                return@launch
            }

            try {
                val profile = runCatching { userRepository.getCurrentProfile() }.getOrNull()
                val order = serviceRepository.getServiceById(serviceId)

                if (order == null) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            order = null,
                            loadError = "No se encontró la orden de servicio solicitada."
                        )
                    }
                    return@launch
                }

                val inventorySnapshot = _uiState.value.availableInventory.ifEmpty {
                    withTimeoutOrNull(INVENTORY_SNAPSHOT_TIMEOUT_MS) {
                        productRepository.observeInventory()
                            .catch { emit(emptyList()) }
                            .firstOrNull()
                    }.orEmpty().sortedBy { it.name.lowercase(Locale.ROOT) }
                }

                val prePopulatedItems = buildInitialLineItems(
                    order = order,
                    mode = mode,
                    inventory = inventorySnapshot
                )

                val initialLabor = when {
                    order.laborCostCop > 0L -> order.laborCostCop.toString()
                    else -> ""
                }

                val resolvedTechId = profile?.uid?.takeIf { it.isNotBlank() }
                    ?: _uiState.value.technicianId.ifBlank { order.technicianId }
                val resolvedTechName = profile?.displayName?.takeIf { it.isNotBlank() }
                    ?: _uiState.value.technicianName.ifBlank { order.technicianName }

                val alreadyFinalized = mode == BillingMode.POS_INVOICE &&
                    order.status == ServiceStatus.COMPLETED

                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        mode = mode,
                        order = order,
                        technicianId = resolvedTechId,
                        technicianName = resolvedTechName,
                        availableInventory = inventorySnapshot.ifEmpty { state.availableInventory },
                        lineItems = prePopulatedItems,
                        laborCostInput = initialLabor,
                        quoteNotes = order.quoteNotes,
                        recipientEmail = order.clientEmail.trim(),
                        isQuoteSubmitted = false,
                        isFinalized = alreadyFinalized,
                        finalizedAtMillis = if (alreadyFinalized) {
                            order.completedAt.takeIf { it > 0L } ?: System.currentTimeMillis()
                        } else {
                            0L
                        },
                        loadError = null,
                        validationError = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        loadError = e.localizedMessage ?: "No se pudo cargar la orden de servicio."
                    )
                }
            }
        }
    }

    fun reload() {
        val serviceId = loadedServiceId ?: return
        val mode = loadedMode ?: _uiState.value.mode
        loadOrder(serviceId = serviceId, mode = mode, forceReload = true)
    }

    /**
     * Agrega un producto del inventario real (`/inventory`) al desglose.
     * Si el mismo producto ya existe con el mismo precio unitario, suma sus cantidades.
     */
    fun addInventoryItem(
        product: Product,
        quantity: Int,
        unitPriceCop: Long
    ) {
        if (_uiState.value.isFinalized || _uiState.value.isQuoteSubmitted) return
        val safeQty = quantity.coerceAtLeast(1)
        val safePrice = unitPriceCop.coerceAtLeast(0L)

        _uiState.update { state ->
            val currentItems = state.lineItems.toMutableList()
            val existingIndex = currentItems.indexOfFirst {
                it.isFromInventory &&
                    it.productId == product.id &&
                    it.unitPriceCop == safePrice
            }
            if (existingIndex >= 0) {
                val existing = currentItems[existingIndex]
                currentItems[existingIndex] = existing.copy(
                    quantity = (existing.quantity + safeQty).coerceAtMost(MAX_ITEM_QUANTITY)
                )
            } else {
                currentItems += InvoiceLineItem(
                    productId = product.id,
                    productName = product.name.trim(),
                    modelOrBarcode = product.modelOrBarcode.trim(),
                    quantity = safeQty.coerceAtMost(MAX_ITEM_QUANTITY),
                    unitPriceCop = safePrice,
                    isFromInventory = true
                )
            }
            state.copy(
                lineItems = currentItems,
                validationError = null
            )
        }
    }

    /**
     * Agrega un producto o material temporal externo/ferretería (`isFromInventory = false`).
     * Nunca modifica el inventario en `/inventory`.
     */
    fun addExternalItem(
        name: String,
        modelOrReference: String,
        quantity: Int,
        unitPriceCop: Long
    ) {
        if (_uiState.value.isFinalized || _uiState.value.isQuoteSubmitted) return
        val trimmedName = name.trim()
        if (trimmedName.isBlank()) return
        val safeQty = quantity.coerceIn(1, MAX_ITEM_QUANTITY)
        val safePrice = unitPriceCop.coerceAtLeast(0L)

        _uiState.update { state ->
            val newItem = InvoiceLineItem(
                productId = "",
                productName = trimmedName,
                modelOrBarcode = modelOrReference.trim(),
                quantity = safeQty,
                unitPriceCop = safePrice,
                isFromInventory = false
            )
            state.copy(
                lineItems = state.lineItems + newItem,
                validationError = null
            )
        }
    }

    /**
     * Edita cantidad, precio unitario (y nombre/referencia para ítems externos) de una línea existente.
     */
    fun updateLineItem(
        index: Int,
        quantity: Int,
        unitPriceCop: Long,
        productName: String? = null,
        modelOrBarcode: String? = null
    ) {
        if (_uiState.value.isFinalized || _uiState.value.isQuoteSubmitted) return
        _uiState.update { state ->
            if (index !in state.lineItems.indices) return@update state
            val updatedList = state.lineItems.toMutableList()
            val current = updatedList[index]
            updatedList[index] = current.copy(
                productName = if (!current.isFromInventory && !productName.isNullOrBlank()) {
                    productName.trim()
                } else {
                    current.productName
                },
                modelOrBarcode = if (!current.isFromInventory && modelOrBarcode != null) {
                    modelOrBarcode.trim()
                } else {
                    current.modelOrBarcode
                },
                quantity = quantity.coerceIn(1, MAX_ITEM_QUANTITY),
                unitPriceCop = unitPriceCop.coerceAtLeast(0L)
            )
            state.copy(
                lineItems = updatedList,
                validationError = null
            )
        }
    }

    fun removeLineItem(index: Int) {
        if (_uiState.value.isFinalized || _uiState.value.isQuoteSubmitted) return
        _uiState.update { state ->
            if (index !in state.lineItems.indices) return@update state
            val updated = state.lineItems.toMutableList().apply { removeAt(index) }
            state.copy(lineItems = updated, validationError = null)
        }
    }

    fun onLaborCostInputChange(raw: String) {
        if (_uiState.value.isFinalized || _uiState.value.isQuoteSubmitted) return
        val sanitized = raw.filter { it.isDigit() }.take(MAX_COP_DIGITS)
        _uiState.update {
            it.copy(
                laborCostInput = sanitized,
                validationError = null
            )
        }
    }

    fun onQuoteNotesChange(value: String) {
        if (_uiState.value.isFinalized || _uiState.value.isQuoteSubmitted) return
        _uiState.update { it.copy(quoteNotes = value.take(MAX_NOTES_LENGTH)) }
    }

    fun onRecipientEmailChange(value: String) {
        _uiState.update { it.copy(recipientEmail = value.take(MAX_EMAIL_LENGTH)) }
    }

    fun clearValidationError() {
        _uiState.update { it.copy(validationError = null) }
    }

    fun setGeneratingPdf(generating: Boolean) {
        _uiState.update { it.copy(isGeneratingPdf = generating) }
    }

    /**
     * Envía la cotización elaborada al cliente ([BillingMode.QUOTE]).
     * Valida que el total sea mayor a 0 y actualiza la orden a [ServiceStatus.QUOTED].
     */
    fun submitQuote() {
        val state = _uiState.value
        if (state.isSubmitting || state.isQuoteSubmitted) return

        val order = state.order
        if (order == null || order.id.isBlank()) {
            val msg = "No se encontró la orden para cotizar."
            _uiState.update { it.copy(validationError = msg) }
            _effects.tryEmit(TechnicianBillingEffect.ShowMessage(msg))
            return
        }

        if (state.totalCop <= 0L) {
            val msg = "Agrega al menos un producto o ingresa el valor de mano de obra mayor a $0."
            _uiState.update { it.copy(validationError = msg) }
            _effects.tryEmit(TechnicianBillingEffect.ShowMessage(msg))
            return
        }

        _uiState.update { it.copy(isSubmitting = true, validationError = null) }

        viewModelScope.launch {
            try {
                val profile = runCatching { userRepository.getCurrentProfile() }.getOrNull()
                val techId = state.technicianId.ifBlank { profile?.uid.orEmpty() }.ifBlank { order.technicianId }
                val techName = state.technicianName
                    .ifBlank { profile?.displayName.orEmpty() }
                    .ifBlank { order.technicianName }
                    .ifBlank { DEFAULT_TECHNICIAN_NAME }

                val result = serviceRepository.submitTechnicianQuote(
                    serviceId = order.id,
                    technicianId = techId,
                    technicianName = techName,
                    invoiceItems = state.lineItems,
                    laborCostCop = state.laborCostCop,
                    quoteNotes = state.quoteNotes.trim()
                )

                result.onSuccess {
                    _uiState.update { current ->
                        current.copy(
                            isSubmitting = false,
                            isQuoteSubmitted = true,
                            technicianId = techId,
                            technicianName = techName,
                            order = order.copy(
                                status = ServiceStatus.QUOTED,
                                technicianId = techId,
                                technicianName = techName,
                                invoiceItems = current.lineItems,
                                laborCostCop = current.laborCostCop,
                                quotedTotalCop = current.totalCop,
                                quoteNotes = current.quoteNotes.trim()
                            )
                        )
                    }
                    _effects.tryEmit(
                        TechnicianBillingEffect.QuoteSent(
                            "Cotización enviada al cliente correctamente."
                        )
                    )
                }.onFailure { error ->
                    val message = error.localizedMessage
                        ?: "No se pudo enviar la cotización. Intenta nuevamente."
                    _uiState.update { it.copy(isSubmitting = false, validationError = message) }
                    _effects.tryEmit(TechnicianBillingEffect.ShowMessage(message))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = e.localizedMessage
                    ?: "Ocurrió un error al enviar la cotización."
                _uiState.update { it.copy(isSubmitting = false, validationError = message) }
                _effects.tryEmit(TechnicianBillingEffect.ShowMessage(message))
            }
        }
    }

    /**
     * Paso A del cierre POS ([BillingMode.POS_INVOICE]):
     *  1. Valida total > 0 y orden válida.
     *  2. Descuenta SOLO ítems del inventario real (`/inventory`).
     *  3. Registra la venta real en `/sales`.
     *  4. Marca la orden como completada con la factura en `/services`.
     *  5. Pasa a `isFinalized = true` conservando la tirilla POS para exportar/enviar PDF.
     */
    fun finalizePosInvoice() {
        val state = _uiState.value
        if (state.isSubmitting || state.isFinalized) return

        val order = state.order
        if (order == null || order.id.isBlank()) {
            val msg = "No se encontró la orden de servicio para facturar."
            _uiState.update { it.copy(validationError = msg) }
            _effects.tryEmit(TechnicianBillingEffect.ShowMessage(msg))
            return
        }

        if (state.totalCop <= 0L) {
            val msg = "El total a pagar debe ser mayor a $0. Agrega materiales o mano de obra."
            _uiState.update { it.copy(validationError = msg) }
            _effects.tryEmit(TechnicianBillingEffect.ShowMessage(msg))
            return
        }

        _uiState.update { it.copy(isSubmitting = true, validationError = null) }

        viewModelScope.launch {
            try {
                val profile = runCatching { userRepository.getCurrentProfile() }.getOrNull()
                val techId = state.technicianId.ifBlank { profile?.uid.orEmpty() }.ifBlank { order.technicianId }
                val techName = state.technicianName
                    .ifBlank { profile?.displayName.orEmpty() }
                    .ifBlank { order.technicianName }
                    .ifBlank { DEFAULT_TECHNICIAN_NAME }

                val resolvedEmail = state.recipientEmail.trim().ifBlank { order.clientEmail.trim() }
                val itemsSnapshot = state.lineItems
                val laborCostCop = state.laborCostCop
                val totalCop = state.totalCop
                val now = System.currentTimeMillis()

                // 1. Descontar únicamente los productos provenientes del inventario real en BD
                val qtyMap = state.inventoryDeductionQuantities
                if (qtyMap.isNotEmpty()) {
                    productRepository.decrementInventoryQuantities(qtyMap).getOrThrow()
                }

                // 2. Registrar la venta real en /sales
                val inventoryById = state.availableInventory.associateBy { it.id }
                val saleItems = itemsSnapshot.map { item ->
                    val costPriceCop = if (item.isFromInventory && item.productId.isNotBlank()) {
                        inventoryById[item.productId]
                            ?.let { (it.unitPrice.cents / 100L).coerceAtLeast(0L) }
                            ?: 0L
                    } else {
                        0L
                    }
                    SaleLineItem(
                        productId = item.productId,
                        productName = item.productName,
                        modelOrBarcode = item.modelOrBarcode,
                        quantity = item.quantity.coerceAtLeast(1),
                        unitPriceCop = item.unitPriceCop.coerceAtLeast(0L),
                        costPriceCop = costPriceCop,
                        isFromInventory = item.isFromInventory
                    )
                }
                val saleRecord = SaleRecord(
                    serviceOrderId = order.id,
                    saleType = order.requestType.toSaleType(),
                    technicianId = techId,
                    technicianName = techName,
                    clientId = order.clientId,
                    clientName = order.clientName,
                    clientEmail = resolvedEmail,
                    items = saleItems,
                    laborCostCop = laborCostCop,
                    totalRevenueCop = totalCop,
                    totalCostCop = saleItems.sumOf { it.lineCostCop },
                    createdAt = now
                )
                val saleId = salesRepository.recordSale(saleRecord).getOrThrow()

                // 3. Marcar la orden como completada con el detalle final de factura
                serviceRepository.completeServiceWithInvoice(
                    serviceId = order.id,
                    technicianId = techId,
                    technicianName = techName,
                    invoiceItems = itemsSnapshot,
                    laborCostCop = laborCostCop,
                    paidAmountCop = totalCop
                ).getOrThrow()

                // 4. Transicionar a estado finalizado manteniendo visible la tirilla POS para enviar PDF
                _uiState.update { current ->
                    current.copy(
                        isSubmitting = false,
                        isFinalized = true,
                        finalizedSaleId = saleId,
                        finalizedAtMillis = now,
                        technicianId = techId,
                        technicianName = techName,
                        recipientEmail = resolvedEmail,
                        order = order.copy(
                            status = ServiceStatus.COMPLETED,
                            technicianId = techId,
                            technicianName = techName,
                            clientEmail = resolvedEmail,
                            invoiceItems = itemsSnapshot,
                            laborCostCop = laborCostCop,
                            paidAmountCop = totalCop,
                            completedAt = now
                        ),
                        validationError = null
                    )
                }

                _effects.tryEmit(
                    TechnicianBillingEffect.PosSaleFinalized(
                        saleId = saleId,
                        message = "Trabajo finalizado y venta guardada correctamente."
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = e.localizedMessage
                    ?: "No se pudo finalizar la venta. Verifica tu conexión e intenta de nuevo."
                _uiState.update { it.copy(isSubmitting = false, validationError = message) }
                _effects.tryEmit(TechnicianBillingEffect.ShowMessage(message))
            }
        }
    }

    /**
     * Construye el modelo de datos para generar localmente el PDF térmico estilo POS ($0).
     */
    fun buildPosInvoicePdfData(isEnglish: Boolean = false): PosInvoicePdfData? {
        val state = _uiState.value
        val order = state.order ?: return null
        val typeLabel = when (order.requestType) {
            ServiceRequestType.MAINTENANCE ->
                if (isEnglish) "Technical maintenance" else "Mantenimiento técnico"
            ServiceRequestType.QUOTATION ->
                if (isEnglish) "Approved installation" else "Instalación por cotización"
            ServiceRequestType.PRODUCT_SALE ->
                if (isEnglish) "Product sale" else "Venta de productos"
        }

        return PosInvoicePdfData(
            invoiceNumber = state.invoiceNumber,
            issuedAtMillis = state.finalizedAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis(),
            requestTypeLabel = typeLabel,
            technicianName = state.technicianName.ifBlank { order.technicianName },
            clientName = order.clientName,
            clientEmail = state.recipientEmail.trim().ifBlank { order.clientEmail.trim() },
            clientPhone = order.clientPhone,
            address = order.address,
            neighborhood = order.neighborhood,
            items = state.lineItems,
            laborCostCop = state.laborCostCop,
            totalCop = state.totalCop,
            notes = state.quoteNotes.trim()
        )
    }

    private suspend fun buildInitialLineItems(
        order: ServiceOrder,
        mode: BillingMode,
        inventory: List<Product>
    ): List<InvoiceLineItem> {
        if (order.invoiceItems.isNotEmpty()) {
            return order.invoiceItems
        }

        if (mode == BillingMode.POS_INVOICE &&
            order.requestType == ServiceRequestType.PRODUCT_SALE &&
            order.quoteItems.isNotEmpty()
        ) {
            val inventoryById = inventory.associateBy { it.id }
            return order.quoteItems.map { quoteItem ->
                quoteItem.toPrePopulatedInvoiceLineItem(inventoryById)
            }
        }

        return emptyList()
    }

    private suspend fun QuoteCartItem.toPrePopulatedInvoiceLineItem(
        inventoryById: Map<String, Product>
    ): InvoiceLineItem {
        val trimmedProductId = productId.trim()
        val matchedProduct = if (trimmedProductId.isNotBlank()) {
            inventoryById[trimmedProductId]
                ?: runCatching { productRepository.findById(trimmedProductId) }.getOrNull()
        } else {
            null
        }

        if (matchedProduct != null) {
            val catalogPriceCop = StorePricingPolicy.calculateRetailPriceCop(matchedProduct)
            return InvoiceLineItem(
                productId = matchedProduct.id,
                productName = matchedProduct.name.ifBlank { title.ifBlank { category.labelEs } },
                modelOrBarcode = matchedProduct.modelOrBarcode,
                quantity = quantity.coerceAtLeast(1),
                unitPriceCop = if (unitPriceCop > 0L) unitPriceCop else catalogPriceCop,
                isFromInventory = true
            )
        }

        val fallbackModel = specs["model"]
            ?: specs["modelo"]
            ?: specs["referencia"]
            ?: ""

        return InvoiceLineItem(
            productId = trimmedProductId,
            productName = title.ifBlank { category.labelEs },
            modelOrBarcode = fallbackModel,
            quantity = quantity.coerceAtLeast(1),
            unitPriceCop = unitPriceCop.coerceAtLeast(0L),
            isFromInventory = trimmedProductId.isNotBlank()
        )
    }

    private fun ServiceRequestType.toSaleType(): SaleType = when (this) {
        ServiceRequestType.MAINTENANCE -> SaleType.MAINTENANCE
        ServiceRequestType.QUOTATION -> SaleType.QUOTATION_INSTALLATION
        ServiceRequestType.PRODUCT_SALE -> SaleType.PRODUCT_SALE
    }

    override fun onCleared() {
        loadJob?.cancel()
        super.onCleared()
    }

    companion object {
        private const val INVENTORY_SNAPSHOT_TIMEOUT_MS = 3_000L
        private const val MAX_ITEM_QUANTITY = 9_999
        private const val MAX_COP_DIGITS = 12
        private const val MAX_NOTES_LENGTH = 500
        private const val MAX_EMAIL_LENGTH = 254
        private const val DEFAULT_TECHNICIAN_NAME = "Técnico VanVault"
    }
}
