package com.vanvault.android.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vanvault.android.data.sync.PendingPhoneSyncManager
import com.vanvault.android.domain.model.CatalogSpecParser
import com.vanvault.android.domain.model.GeoPoint
import com.vanvault.android.domain.model.ParsedProductSpec
import com.vanvault.android.domain.model.QuoteCartItem
import com.vanvault.android.domain.model.QuoteOptionCategory
import com.vanvault.android.domain.model.ServiceOrder
import com.vanvault.android.domain.model.ServiceRequestType
import com.vanvault.android.domain.model.ServiceStatus
import com.vanvault.android.domain.model.StorePricingPolicy
import com.vanvault.android.domain.model.StoreProductCategory
import com.vanvault.android.domain.model.UserProfile
import com.vanvault.android.domain.repository.ProductRepository
import com.vanvault.android.domain.repository.ServiceRepository
import com.vanvault.android.domain.repository.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

/**
 * Filtro de categorías de la tienda física en [ServiceRequestType.PRODUCT_SALE].
 */
enum class StoreCategoryFilter(val labelEs: String) {
    ALL("Todos"),
    CAMERAS("Cámaras"),
    DVR("DVR"),
    OTHER("Otros")
}

/**
 * Efectos one-shot emitidos por [ClientRequestViewModel] hacia la UI.
 */
sealed interface ClientRequestEffect {
    data class RequestSubmitted(
        val requestType: ServiceRequestType,
        val message: String
    ) : ClientRequestEffect

    data class ShowMessage(val message: String) : ClientRequestEffect
    data class ShowError(val message: String) : ClientRequestEffect
}

/**
 * Estado del formulario independiente de **Servicio de mantenimiento**.
 */
data class MaintenanceFormState(
    val isInfoExpanded: Boolean = true,
    val contextText: String = "",
    val address: String = "",
    val neighborhood: String = "",
    val selectedLocation: GeoPoint? = null,
    val contextError: String? = null,
    val addressError: String? = null,
    val neighborhoodError: String? = null
) {
    val canSubmit: Boolean
        get() = contextText.isNotBlank() && address.isNotBlank() && neighborhood.isNotBlank()

    companion object {
        const val MAX_CONTEXT_LENGTH = 300
    }
}

/**
 * Borrador de configuración para **Instalación de sistemas de cámaras**.
 */
data class CameraSystemQuoteDraft(
    val wiringType: String = WIRING_WITH_CONDUIT,
    val cameraCountInput: String = MIN_CAMERA_COUNT.toString(),
    val cameraCountError: String? = null,
    val cameraResolution: String = CatalogSpecParser.CAMERA_RESOLUTIONS.first(),
    val dvrChannels: Int = CatalogSpecParser.DVR_CHANNEL_OPTIONS.first(),
    val dvrResolution: String = CatalogSpecParser.DVR_RESOLUTIONS.first(),
    val hddCapacity: String = CatalogSpecParser.WD_PURPLE_CAPACITIES.first(),
    val hddQuantityInput: String = "1",
    val hddQuantityError: String? = null
) {
    val parsedCameraCount: Int?
        get() = cameraCountInput.trim().toIntOrNull()

    /**
     * Número de cámaras efectivo utilizado para aplicar la regla técnica de canales DVR.
     */
    val effectiveCameraCountForDvr: Int
        get() = parsedCameraCount?.coerceAtLeast(1) ?: MIN_CAMERA_COUNT

    companion object {
        const val WIRING_WITH_CONDUIT = "Con tubería"
        const val WIRING_WITHOUT_CONDUIT = "Sin tubería"
        val WIRING_OPTIONS = listOf(WIRING_WITH_CONDUIT, WIRING_WITHOUT_CONDUIT)
        const val MIN_CAMERA_COUNT = 3
        const val MAX_CAMERA_COUNT = 16
    }
}

/**
 * Borrador de configuración para **Instalación de cámaras inalámbricas (EZVIZ)**.
 */
data class WirelessCameraQuoteDraft(
    val connectionType: String = TYPE_WIFI,
    val quantityInput: String = "1",
    val quantityError: String? = null
) {
    companion object {
        const val BRAND = "EZVIZ"
        const val TYPE_WIFI = "Wi-Fi"
        const val TYPE_WIRED = "Cableada"
        const val WIFI_DESCRIPTION =
            "Si la distancia entre la red doméstica y la cámara es pequeña"
        const val WIRED_DESCRIPTION =
            "Si la distancia es amplia y no llega la red o es débil"
    }
}

/**
 * Borrador de configuración para **Instalación de sistema de alarma**.
 */
data class AlarmSystemQuoteDraft(
    val sensorsQuantityInput: String = "2",
    val sensorsQuantityError: String? = null,
    val dialerIncluded: Boolean = true,
    val sirensQuantityInput: String = "1",
    val sirensQuantityError: String? = null
)

/**
 * Borrador de configuración para **Instalación de infraestructura de red**.
 */
data class NetworkInfraQuoteDraft(
    val equipmentBrand: String = BRAND_TP_LINK,
    val conduitMaterial: String = CONDUIT_PVC,
    val networkPointsInput: String = "1",
    val networkPointsError: String? = null
) {
    companion object {
        const val BRAND_TP_LINK = "TP-Link"
        const val BRAND_HIKVISION = "Hikvision"
        const val TP_LINK_DESCRIPTION = "Más accesible y equilibrado"
        const val HIKVISION_DESCRIPTION =
            "Mayor calidad y costo, mejor compatibilidad con sistema de cámaras y mayor penetración en muros"
        const val CONDUIT_PVC = "Tubería PVC"
        const val CONDUIT_METAL = "Tubería metálica (MT)"
        val CONDUIT_OPTIONS = listOf(CONDUIT_PVC, CONDUIT_METAL)
    }
}

/**
 * Borrador de configuración para **Instalación de lámpara LED**.
 */
data class LedLampQuoteDraft(
    val quantityInput: String = "1",
    val quantityError: String? = null,
    val size: String = CatalogSpecParser.LED_SIZES.first(),
    val shape: String = CatalogSpecParser.LED_SHAPES.first()
)

/**
 * Estado completo de la tienda física (**Venta de productos**).
 */
data class ProductStoreState(
    val isLoadingInventory: Boolean = true,
    val inventoryError: String? = null,
    val allAvailableProducts: List<ParsedProductSpec> = emptyList(),
    val searchQuery: String = "",
    val selectedFilter: StoreCategoryFilter = StoreCategoryFilter.ALL,
    val wdCapacity: String = CatalogSpecParser.WD_PURPLE_CAPACITIES.first(),
    val wdQuantityInput: String = "1",
    val wdQuantityError: String? = null,
    val productQuantityInputs: Map<String, String> = emptyMap(),
    val productQuantityErrors: Map<String, String> = emptyMap(),
    val cart: List<QuoteCartItem> = emptyList(),
    val deliveryAddress: String = "",
    val deliveryNeighborhood: String = "",
    val deliveryLocation: GeoPoint? = null,
    val deliveryAddressError: String? = null,
    val deliveryNeighborhoodError: String? = null
) {
    val estimatedTotalCop: Long
        get() = cart.sumOf { it.unitPriceCop * it.quantity.coerceAtLeast(0) }

    val totalUnits: Int
        get() = cart.sumOf { it.quantity.coerceAtLeast(0) }

    val hasUnpricedItems: Boolean
        get() = cart.any { it.unitPriceCop <= 0L }

    /**
     * Busca en el inventario real un disco duro disponible compatible con [capacity]
     * que corresponda exclusivamente a Western Digital / WD Purple.
     */
    fun matchedWdProductFor(capacity: String): ParsedProductSpec? {
        val capacityUpper = capacity.uppercase(Locale.ROOT)
        val spacedPattern = capacityUpper.replace("TB", "\\s*TB")
        val regex = Regex("(?<![0-9])$spacedPattern(?![A-Z0-9])")

        val hardDrives = allAvailableProducts.filter {
            it.category == StoreProductCategory.HARD_DRIVE
        }
        val matchesByCapacity = hardDrives.filter { spec ->
            val combined = "${spec.product.name} ${spec.product.modelOrBarcode}".uppercase(Locale.ROOT)
            regex.containsMatchIn(combined)
        }
        return matchesByCapacity.firstOrNull { spec ->
            val combined = "${spec.product.name} ${spec.product.modelOrBarcode}".uppercase(Locale.ROOT)
            combined.contains("PURPLE") || combined.contains("WD") || combined.contains("WESTERN")
        }
    }

    fun wdPurpleUnitPriceCop(capacity: String): Long =
        StorePricingPolicy.wdPurpleSalePriceCop(capacity)

    val filteredProducts: List<ParsedProductSpec>
        get() {
            val queryTokens = normalizeForSearch(searchQuery)
                .split(" ")
                .filter { it.isNotBlank() }
            if (queryTokens.isEmpty()) return allAvailableProducts
            return allAvailableProducts.filter { spec ->
                val searchable = normalizeForSearch(
                    listOfNotNull(
                        spec.product.name,
                        spec.product.modelOrBarcode,
                        spec.brand,
                        spec.resolution,
                        spec.dvrChannels?.let { "${it}CH" }
                    ).joinToString(" ")
                )
                queryTokens.all { token -> searchable.contains(token) }
            }
        }

    val filteredCameras: List<ParsedProductSpec>
        get() = if (selectedFilter == StoreCategoryFilter.ALL || selectedFilter == StoreCategoryFilter.CAMERAS) {
            filteredProducts.filter { it.category == StoreProductCategory.CAMERA }
        } else {
            emptyList()
        }

    val filteredDvrs: List<ParsedProductSpec>
        get() = if (selectedFilter == StoreCategoryFilter.ALL || selectedFilter == StoreCategoryFilter.DVR) {
            filteredProducts.filter { it.category == StoreProductCategory.DVR }
        } else {
            emptyList()
        }

    val filteredOthers: List<ParsedProductSpec>
        get() = if (selectedFilter == StoreCategoryFilter.ALL || selectedFilter == StoreCategoryFilter.OTHER) {
            filteredProducts.filter { spec ->
                spec.category == StoreProductCategory.NETWORK_AND_OTHER ||
                    (spec.category == StoreProductCategory.HARD_DRIVE &&
                        (searchQuery.isNotBlank() || spec.brand != "Western Digital"))
            }
        } else {
            emptyList()
        }

    val showFeaturedWdCard: Boolean
        get() {
            if (selectedFilter != StoreCategoryFilter.ALL) return false
            val tokens = normalizeForSearch(searchQuery)
                .split(" ")
                .filter { it.isNotBlank() }
            if (tokens.isEmpty()) return true
            val wdKeywords = "disco duro western digital wd purple 1tb 2tb 4tb 6tb 8tb 24/7 tienda"
            return tokens.all { wdKeywords.contains(it) }
        }

    val showDvrWarrantyBanner: Boolean
        get() = selectedFilter == StoreCategoryFilter.ALL || selectedFilter == StoreCategoryFilter.DVR
}

/**
 * Estado unificado (UDF) de la pantalla [com.vanvault.android.ui.screens.client.ClientRequestScreen].
 *
 * Mantiene completamente independientes los flujos de:
 *  1. [ServiceRequestType.MAINTENANCE]
 *  2. [ServiceRequestType.QUOTATION] (con su carrito de cotización [quoteCart])
 *  3. [ServiceRequestType.PRODUCT_SALE] (con su carrito de tienda [ProductStoreState.cart])
 */
data class ClientRequestUiState(
    val selectedMode: ServiceRequestType = ServiceRequestType.MAINTENANCE,
    val isSubmitting: Boolean = false,
    val currentUser: UserProfile? = null,
    val maintenance: MaintenanceFormState = MaintenanceFormState(),
    val expandedQuoteCategory: QuoteOptionCategory? = null,
    val cameraSystemDraft: CameraSystemQuoteDraft = CameraSystemQuoteDraft(),
    val wirelessCameraDraft: WirelessCameraQuoteDraft = WirelessCameraQuoteDraft(),
    val alarmSystemDraft: AlarmSystemQuoteDraft = AlarmSystemQuoteDraft(),
    val networkInfraDraft: NetworkInfraQuoteDraft = NetworkInfraQuoteDraft(),
    val ledLampDraft: LedLampQuoteDraft = LedLampQuoteDraft(),
    val quoteCart: List<QuoteCartItem> = emptyList(),
    val store: ProductStoreState = ProductStoreState()
)

/**
 * ViewModel Hilt para solicitudes de clientes:
 *  - Servicio de mantenimiento
 *  - Cotización multi-instalación (carrito cotizado por técnico)
 *  - Venta de productos en tienda física (inventario real en RTDB)
 */
@HiltViewModel
class ClientRequestViewModel @Inject constructor(
    private val serviceRepository: ServiceRepository,
    private val productRepository: ProductRepository,
    private val userRepository: UserRepository,
    private val pendingPhoneSyncManager: PendingPhoneSyncManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(ClientRequestUiState())
    val uiState: StateFlow<ClientRequestUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<ClientRequestEffect>(extraBufferCapacity = 4)
    val effects: SharedFlow<ClientRequestEffect> = _effects.asSharedFlow()

    private var hasAppliedInitialMode: Boolean = false

    init {
        observeCurrentUser()
        observeStoreInventory()
    }

    private fun observeCurrentUser() {
        viewModelScope.launch {
            userRepository.observeCurrentProfile()
                .catch { /* Se reintentará al enviar con getCurrentProfile() */ }
                .collect { profile ->
                    _uiState.update { it.copy(currentUser = profile) }
                }
        }
    }

    private fun observeStoreInventory() {
        viewModelScope.launch {
            productRepository.observeInventory()
                .catch { error ->
                    _uiState.update { state ->
                        state.copy(
                            store = state.store.copy(
                                isLoadingInventory = false,
                                inventoryError = error.message
                                    ?: "No se pudo cargar el inventario disponible"
                            )
                        )
                    }
                }
                .collect { products ->
                    val availableSpecs = products
                        .filter { it.quantity > 0 }
                        .map { CatalogSpecParser.parseProductSpec(it) }
                        .sortedBy { it.product.name.lowercase(Locale.ROOT) }
                    _uiState.update { state ->
                        state.copy(
                            store = state.store.copy(
                                isLoadingInventory = false,
                                inventoryError = null,
                                allAvailableProducts = availableSpecs
                            )
                        )
                    }
                }
        }
    }

    // -------------------------------------------------------------------------
    // Selector superior de modo
    // -------------------------------------------------------------------------

    fun applyInitialMode(mode: ServiceRequestType) {
        if (!hasAppliedInitialMode) {
            hasAppliedInitialMode = true
            _uiState.update { it.copy(selectedMode = mode) }
        }
    }

    fun onModeSelected(mode: ServiceRequestType) {
        _uiState.update { it.copy(selectedMode = mode) }
    }

    // -------------------------------------------------------------------------
    // Categoría 1: Servicio de mantenimiento
    // -------------------------------------------------------------------------

    fun onToggleMaintenanceInfo() {
        _uiState.update { state ->
            state.copy(
                maintenance = state.maintenance.copy(
                    isInfoExpanded = !state.maintenance.isInfoExpanded
                )
            )
        }
    }

    fun onMaintenanceContextChange(value: String) {
        val limited = value.take(MaintenanceFormState.MAX_CONTEXT_LENGTH)
        _uiState.update { state ->
            state.copy(
                maintenance = state.maintenance.copy(
                    contextText = limited,
                    contextError = null
                )
            )
        }
    }

    fun onMaintenanceAddressChange(value: String) {
        _uiState.update { state ->
            state.copy(
                maintenance = state.maintenance.copy(
                    address = value,
                    addressError = null
                )
            )
        }
    }

    fun onMaintenanceNeighborhoodChange(value: String) {
        _uiState.update { state ->
            state.copy(
                maintenance = state.maintenance.copy(
                    neighborhood = value,
                    neighborhoodError = null
                )
            )
        }
    }

    fun onMaintenanceLocationSelected(location: GeoPoint?) {
        _uiState.update { state ->
            state.copy(
                maintenance = state.maintenance.copy(
                    selectedLocation = location
                )
            )
        }
    }

    fun submitMaintenanceRequest() {
        val state = _uiState.value
        if (state.isSubmitting) return

        val m = state.maintenance
        val contextError = if (m.contextText.isBlank()) {
            "Describe brevemente lo ocurrido"
        } else {
            null
        }
        val addressError = if (m.address.isBlank()) {
            "Ingresa la dirección de tu residencia"
        } else {
            null
        }
        val neighborhoodError = if (m.neighborhood.isBlank()) {
            "Ingresa tu barrio o condominio"
        } else {
            null
        }

        _uiState.update {
            it.copy(
                maintenance = it.maintenance.copy(
                    contextError = contextError,
                    addressError = addressError,
                    neighborhoodError = neighborhoodError
                )
            )
        }

        if (contextError != null || addressError != null || neighborhoodError != null) return

        submitOrderInternal(
            requestType = ServiceRequestType.MAINTENANCE,
            successMessage = "Solicitud de mantenimiento enviada correctamente"
        ) { profile, now, dateLabel ->
            ServiceOrder(
                clientId = profile.uid,
                clientName = profile.displayName.ifBlank { profile.email },
                clientEmail = profile.email,
                clientPhone = pendingPhoneSyncManager.effectivePhoneFor(profile.uid, profile.phone).orEmpty(),
                problemDescription = m.contextText.trim(),
                address = m.address.trim(),
                neighborhood = m.neighborhood.trim(),
                clientLocation = m.selectedLocation ?: GeoPoint(),
                status = ServiceStatus.PENDING,
                requestType = ServiceRequestType.MAINTENANCE,
                createdAt = now,
                dateLabel = dateLabel
            )
        }
    }

    // -------------------------------------------------------------------------
    // Categoría 2: Cotización (5 opciones configurables + carrito de cotización)
    // -------------------------------------------------------------------------

    fun onToggleQuoteCategory(category: QuoteOptionCategory) {
        _uiState.update { state ->
            val next = if (state.expandedQuoteCategory == category) null else category
            state.copy(expandedQuoteCategory = next)
        }
    }

    // 2.1 Instalación de sistemas de cámaras
    fun onCameraWiringChange(wiring: String) {
        _uiState.update { it.copy(cameraSystemDraft = it.cameraSystemDraft.copy(wiringType = wiring)) }
    }

    fun onCameraCountChange(raw: String) {
        val sanitized = sanitizeDigits(raw, maxDigits = 3)
        val parsed = sanitized.toIntOrNull()
        val error = when {
            sanitized.isBlank() -> "Ingresa la cantidad de cámaras (mín. 3)"
            parsed == null -> "Ingresa un número entero válido"
            parsed < CameraSystemQuoteDraft.MIN_CAMERA_COUNT ->
                "Mínimo 3 cámaras para instalación con DVR"
            parsed > CameraSystemQuoteDraft.MAX_CAMERA_COUNT ->
                "Máximo 16 cámaras por DVR"
            else -> null
        }

        _uiState.update { state ->
            val currentDraft = state.cameraSystemDraft
            val effectiveCount = parsed?.coerceAtLeast(1)
                ?: CameraSystemQuoteDraft.MIN_CAMERA_COUNT
            val updatedChannels = if (
                CatalogSpecParser.isDvrChannelEnabled(currentDraft.dvrChannels, effectiveCount)
            ) {
                currentDraft.dvrChannels
            } else {
                CatalogSpecParser.allowedDvrChannels(effectiveCount).firstOrNull()
                    ?: currentDraft.dvrChannels
            }
            state.copy(
                cameraSystemDraft = currentDraft.copy(
                    cameraCountInput = sanitized,
                    cameraCountError = error,
                    dvrChannels = updatedChannels
                )
            )
        }
    }

    fun onCameraResolutionChange(resolution: String) {
        _uiState.update {
            it.copy(cameraSystemDraft = it.cameraSystemDraft.copy(cameraResolution = resolution))
        }
    }

    fun onDvrChannelsChange(channels: Int) {
        _uiState.update { state ->
            val draft = state.cameraSystemDraft
            if (!CatalogSpecParser.isDvrChannelEnabled(channels, draft.effectiveCameraCountForDvr)) {
                return@update state
            }
            state.copy(cameraSystemDraft = draft.copy(dvrChannels = channels))
        }
    }

    fun onDvrResolutionChange(resolution: String) {
        _uiState.update {
            it.copy(cameraSystemDraft = it.cameraSystemDraft.copy(dvrResolution = resolution))
        }
    }

    fun onQuoteHddCapacityChange(capacity: String) {
        _uiState.update {
            it.copy(cameraSystemDraft = it.cameraSystemDraft.copy(hddCapacity = capacity))
        }
    }

    fun onQuoteHddQuantityChange(raw: String) {
        val sanitized = sanitizeDigits(raw, maxDigits = 2)
        val parsed = sanitized.toIntOrNull()
        val error = when {
            sanitized.isBlank() -> "Ingresa la cantidad de discos (mín. 1)"
            parsed == null || parsed < 1 -> "Ingresa una cantidad válida (mín. 1)"
            else -> null
        }
        _uiState.update {
            it.copy(
                cameraSystemDraft = it.cameraSystemDraft.copy(
                    hddQuantityInput = sanitized,
                    hddQuantityError = error
                )
            )
        }
    }

    fun addCameraSystemToQuoteCart() {
        val draft = _uiState.value.cameraSystemDraft
        val cameraCount = draft.cameraCountInput.trim().toIntOrNull()
        val cameraCountError = when {
            draft.cameraCountInput.isBlank() -> "Ingresa la cantidad de cámaras (mín. 3)"
            cameraCount == null -> "Ingresa un número entero válido"
            cameraCount < CameraSystemQuoteDraft.MIN_CAMERA_COUNT ->
                "Mínimo 3 cámaras para instalación con DVR"
            cameraCount > CameraSystemQuoteDraft.MAX_CAMERA_COUNT ->
                "Máximo 16 cámaras por DVR"
            else -> null
        }

        val hddQty = draft.hddQuantityInput.trim().toIntOrNull()
        val hddQtyError = when {
            draft.hddQuantityInput.isBlank() || hddQty == null || hddQty < 1 ->
                "Ingresa al menos 1 disco duro"
            else -> null
        }

        if (cameraCountError != null || hddQtyError != null) {
            _uiState.update {
                it.copy(
                    cameraSystemDraft = it.cameraSystemDraft.copy(
                        cameraCountError = cameraCountError,
                        hddQuantityError = hddQtyError
                    )
                )
            }
            return
        }

        val validCount = requireNotNull(cameraCount)
        val validHddQty = requireNotNull(hddQty)
        val resolvedChannels = if (
            CatalogSpecParser.isDvrChannelEnabled(draft.dvrChannels, validCount)
        ) {
            draft.dvrChannels
        } else {
            CatalogSpecParser.allowedDvrChannels(validCount).firstOrNull() ?: return
        }

        val item = QuoteCartItem(
            id = UUID.randomUUID().toString(),
            category = QuoteOptionCategory.CAMERA_SYSTEM,
            title = "Sistema de $validCount cámaras (${draft.cameraResolution})",
            summary = "Cableado: ${draft.wiringType} · DVR ${resolvedChannels}CH (${draft.dvrResolution}) · " +
                "Disco WD Purple ${draft.hddCapacity} ×$validHddQty · Incluye accesorios y materiales",
            quantity = 1,
            unitPriceCop = 0L,
            specs = mapOf(
                "wiring" to draft.wiringType,
                "cameraCount" to validCount.toString(),
                "cameraResolution" to draft.cameraResolution,
                "dvrChannels" to "${resolvedChannels}CH",
                "dvrResolution" to draft.dvrResolution,
                "hddBrand" to CatalogSpecParser.WD_PURPLE_BRAND,
                "hddCapacity" to draft.hddCapacity,
                "hddQuantity" to validHddQty.toString()
            )
        )

        _uiState.update {
            it.copy(
                quoteCart = it.quoteCart + item,
                cameraSystemDraft = it.cameraSystemDraft.copy(
                    cameraCountError = null,
                    hddQuantityError = null,
                    dvrChannels = resolvedChannels
                )
            )
        }
        _effects.tryEmit(ClientRequestEffect.ShowMessage("Sistema de cámaras agregado al carrito de cotización"))
    }

    // 2.2 Instalación de cámaras inalámbricas (EZVIZ)
    fun onWirelessTypeChange(type: String) {
        _uiState.update {
            it.copy(wirelessCameraDraft = it.wirelessCameraDraft.copy(connectionType = type))
        }
    }

    fun onWirelessQuantityChange(raw: String) {
        val sanitized = sanitizeDigits(raw, maxDigits = 3)
        val parsed = sanitized.toIntOrNull()
        val error = if (sanitized.isBlank() || parsed == null || parsed < 1) {
            "Ingresa una cantidad válida (mín. 1)"
        } else {
            null
        }
        _uiState.update {
            it.copy(
                wirelessCameraDraft = it.wirelessCameraDraft.copy(
                    quantityInput = sanitized,
                    quantityError = error
                )
            )
        }
    }

    fun addWirelessCameraToQuoteCart() {
        val draft = _uiState.value.wirelessCameraDraft
        val qty = draft.quantityInput.trim().toIntOrNull()
        if (qty == null || qty < 1) {
            _uiState.update {
                it.copy(
                    wirelessCameraDraft = it.wirelessCameraDraft.copy(
                        quantityError = "Ingresa al menos 1 cámara"
                    )
                )
            }
            return
        }

        val item = QuoteCartItem(
            id = UUID.randomUUID().toString(),
            category = QuoteOptionCategory.WIRELESS_CAMERA,
            title = "Cámaras inalámbricas ${WirelessCameraQuoteDraft.BRAND} (${draft.connectionType})",
            summary = "Marca: ${WirelessCameraQuoteDraft.BRAND} · Tipo: ${draft.connectionType} · " +
                "Cantidad: $qty · Incluye accesorios y materiales",
            quantity = qty,
            unitPriceCop = 0L,
            specs = mapOf(
                "brand" to WirelessCameraQuoteDraft.BRAND,
                "connectionType" to draft.connectionType,
                "quantity" to qty.toString()
            )
        )
        _uiState.update {
            it.copy(
                quoteCart = it.quoteCart + item,
                wirelessCameraDraft = it.wirelessCameraDraft.copy(
                    quantityInput = "1",
                    quantityError = null
                )
            )
        }
        _effects.tryEmit(ClientRequestEffect.ShowMessage("Cámaras inalámbricas EZVIZ agregadas al carrito"))
    }

    // 2.3 Instalación de sistema de alarma
    fun onAlarmSensorsChange(raw: String) {
        val sanitized = sanitizeDigits(raw, maxDigits = 3)
        val parsed = sanitized.toIntOrNull()
        val error = if (sanitized.isBlank() || parsed == null || parsed < 1) {
            "Ingresa al menos 1 sensor"
        } else {
            null
        }
        _uiState.update {
            it.copy(
                alarmSystemDraft = it.alarmSystemDraft.copy(
                    sensorsQuantityInput = sanitized,
                    sensorsQuantityError = error
                )
            )
        }
    }

    fun onAlarmDialerChange(included: Boolean) {
        _uiState.update {
            it.copy(alarmSystemDraft = it.alarmSystemDraft.copy(dialerIncluded = included))
        }
    }

    fun onAlarmSirensChange(raw: String) {
        val sanitized = sanitizeDigits(raw, maxDigits = 2)
        val parsed = sanitized.toIntOrNull()
        val error = if (sanitized.isBlank() || parsed == null || parsed < 1) {
            "Ingresa al menos 1 corneta (sirena)"
        } else {
            null
        }
        _uiState.update {
            it.copy(
                alarmSystemDraft = it.alarmSystemDraft.copy(
                    sirensQuantityInput = sanitized,
                    sirensQuantityError = error
                )
            )
        }
    }

    fun addAlarmSystemToQuoteCart() {
        val draft = _uiState.value.alarmSystemDraft
        val sensors = draft.sensorsQuantityInput.trim().toIntOrNull()
        val sirens = draft.sirensQuantityInput.trim().toIntOrNull()
        val sensorsError = if (sensors == null || sensors < 1) "Ingresa al menos 1 sensor" else null
        val sirensError = if (sirens == null || sirens < 1) "Ingresa al menos 1 corneta" else null

        if (sensorsError != null || sirensError != null) {
            _uiState.update {
                it.copy(
                    alarmSystemDraft = it.alarmSystemDraft.copy(
                        sensorsQuantityError = sensorsError,
                        sirensQuantityError = sirensError
                    )
                )
            }
            return
        }

        val validSensors = requireNotNull(sensors)
        val validSirens = requireNotNull(sirens)
        val dialerLabel = if (draft.dialerIncluded) "Incluido" else "No requerido"

        val item = QuoteCartItem(
            id = UUID.randomUUID().toString(),
            category = QuoteOptionCategory.ALARM_SYSTEM,
            title = "Sistema de alarma",
            summary = "Sensores: $validSensors · Discador: $dialerLabel · Cornetas (sirenas): $validSirens",
            quantity = 1,
            unitPriceCop = 0L,
            specs = mapOf(
                "sensors" to validSensors.toString(),
                "dialer" to dialerLabel,
                "sirens" to validSirens.toString()
            )
        )
        _uiState.update {
            it.copy(
                quoteCart = it.quoteCart + item,
                alarmSystemDraft = it.alarmSystemDraft.copy(
                    sensorsQuantityError = null,
                    sirensQuantityError = null
                )
            )
        }
        _effects.tryEmit(ClientRequestEffect.ShowMessage("Sistema de alarma agregado al carrito"))
    }

    // 2.4 Instalación de infraestructura de red
    fun onNetworkBrandChange(brand: String) {
        _uiState.update {
            it.copy(networkInfraDraft = it.networkInfraDraft.copy(equipmentBrand = brand))
        }
    }

    fun onNetworkConduitChange(conduit: String) {
        _uiState.update {
            it.copy(networkInfraDraft = it.networkInfraDraft.copy(conduitMaterial = conduit))
        }
    }

    fun onNetworkPointsChange(raw: String) {
        val sanitized = sanitizeDigits(raw, maxDigits = 3)
        val parsed = sanitized.toIntOrNull()
        val error = if (sanitized.isBlank() || parsed == null || parsed < 1) {
            "Ingresa al menos 1 punto de red"
        } else {
            null
        }
        _uiState.update {
            it.copy(
                networkInfraDraft = it.networkInfraDraft.copy(
                    networkPointsInput = sanitized,
                    networkPointsError = error
                )
            )
        }
    }

    fun addNetworkInfraToQuoteCart() {
        val draft = _uiState.value.networkInfraDraft
        val points = draft.networkPointsInput.trim().toIntOrNull()
        if (points == null || points < 1) {
            _uiState.update {
                it.copy(
                    networkInfraDraft = it.networkInfraDraft.copy(
                        networkPointsError = "Ingresa al menos 1 punto de red"
                    )
                )
            }
            return
        }

        val item = QuoteCartItem(
            id = UUID.randomUUID().toString(),
            category = QuoteOptionCategory.NETWORK_INFRASTRUCTURE,
            title = "Infraestructura de red (${draft.equipmentBrand})",
            summary = "Equipos: ${draft.equipmentBrand} · Material: ${draft.conduitMaterial} · " +
                "Puntos de red: $points · Incluye accesorios y materiales",
            quantity = points,
            unitPriceCop = 0L,
            specs = mapOf(
                "brand" to draft.equipmentBrand,
                "conduit" to draft.conduitMaterial,
                "networkPoints" to points.toString()
            )
        )
        _uiState.update {
            it.copy(
                quoteCart = it.quoteCart + item,
                networkInfraDraft = it.networkInfraDraft.copy(
                    networkPointsInput = "1",
                    networkPointsError = null
                )
            )
        }
        _effects.tryEmit(ClientRequestEffect.ShowMessage("Infraestructura de red agregada al carrito"))
    }

    // 2.5 Instalación de lámpara LED
    fun onLedQuantityChange(raw: String) {
        val sanitized = sanitizeDigits(raw, maxDigits = 3)
        val parsed = sanitized.toIntOrNull()
        val error = if (sanitized.isBlank() || parsed == null || parsed < 1) {
            "Ingresa al menos 1 bombilla LED"
        } else {
            null
        }
        _uiState.update {
            it.copy(
                ledLampDraft = it.ledLampDraft.copy(
                    quantityInput = sanitized,
                    quantityError = error
                )
            )
        }
    }

    fun onLedSizeChange(size: String) {
        _uiState.update {
            it.copy(ledLampDraft = it.ledLampDraft.copy(size = size))
        }
    }

    fun onLedShapeChange(shape: String) {
        _uiState.update {
            it.copy(ledLampDraft = it.ledLampDraft.copy(shape = shape))
        }
    }

    fun addLedLampToQuoteCart() {
        val draft = _uiState.value.ledLampDraft
        val qty = draft.quantityInput.trim().toIntOrNull()
        if (qty == null || qty < 1) {
            _uiState.update {
                it.copy(
                    ledLampDraft = it.ledLampDraft.copy(
                        quantityError = "Ingresa al menos 1 bombilla LED"
                    )
                )
            }
            return
        }

        val item = QuoteCartItem(
            id = UUID.randomUUID().toString(),
            category = QuoteOptionCategory.LED_LAMP,
            title = "Lámpara LED ${draft.shape} (${draft.size})",
            summary = "Cantidad: $qty · Tamaño: ${draft.size} · Forma: ${draft.shape} · " +
                "Incluye mano de obra, bombilla LED y materiales",
            quantity = qty,
            unitPriceCop = 0L,
            specs = mapOf(
                "quantity" to qty.toString(),
                "size" to draft.size,
                "shape" to draft.shape
            )
        )
        _uiState.update {
            it.copy(
                quoteCart = it.quoteCart + item,
                ledLampDraft = it.ledLampDraft.copy(
                    quantityInput = "1",
                    quantityError = null
                )
            )
        }
        _effects.tryEmit(ClientRequestEffect.ShowMessage("Lámpara LED agregada al carrito de cotización"))
    }

    fun removeQuoteCartItem(itemId: String) {
        _uiState.update { state ->
            state.copy(quoteCart = state.quoteCart.filterNot { it.id == itemId })
        }
    }

    fun submitQuotationRequest() {
        val state = _uiState.value
        if (state.isSubmitting) return

        if (state.quoteCart.isEmpty()) {
            _effects.tryEmit(
                ClientRequestEffect.ShowError(
                    "Agrega al menos una instalación al carrito de cotización"
                )
            )
            return
        }

        val items = state.quoteCart
        val combinedDescription = items.joinToString(" | ") { "${it.title}: ${it.summary}" }

        submitOrderInternal(
            requestType = ServiceRequestType.QUOTATION,
            successMessage = "Solicitud de cotización enviada. Un técnico te enviará los precios pronto."
        ) { profile, now, dateLabel ->
            ServiceOrder(
                clientId = profile.uid,
                clientName = profile.displayName.ifBlank { profile.email },
                clientEmail = profile.email,
                clientPhone = pendingPhoneSyncManager.effectivePhoneFor(profile.uid, profile.phone).orEmpty(),
                problemDescription = combinedDescription,
                address = "",
                neighborhood = "",
                status = ServiceStatus.PENDING_QUOTE,
                requestType = ServiceRequestType.QUOTATION,
                quoteItems = items,
                createdAt = now,
                dateLabel = dateLabel
            )
        }
    }

    // -------------------------------------------------------------------------
    // Categoría 3: Venta de productos (Tienda física)
    // -------------------------------------------------------------------------

    fun onStoreSearchQueryChange(query: String) {
        _uiState.update { it.copy(store = it.store.copy(searchQuery = query)) }
    }

    fun onStoreCategoryFilterChange(filter: StoreCategoryFilter) {
        _uiState.update { it.copy(store = it.store.copy(selectedFilter = filter)) }
    }

    fun onStoreWdCapacityChange(capacity: String) {
        _uiState.update {
            it.copy(
                store = it.store.copy(
                    wdCapacity = capacity,
                    wdQuantityError = null
                )
            )
        }
    }

    fun onStoreWdQuantityChange(raw: String) {
        val sanitized = sanitizeDigits(raw, maxDigits = 3)
        val parsed = sanitized.toIntOrNull()
        val error = if (sanitized.isBlank() || parsed == null || parsed < 1) {
            "Ingresa una cantidad válida (mín. 1)"
        } else {
            null
        }
        _uiState.update {
            it.copy(
                store = it.store.copy(
                    wdQuantityInput = sanitized,
                    wdQuantityError = error
                )
            )
        }
    }

    fun addFeaturedWdPurpleToStoreCart() {
        val store = _uiState.value.store
        val qty = store.wdQuantityInput.trim().toIntOrNull()
        if (qty == null || qty < 1) {
            _uiState.update {
                it.copy(
                    store = it.store.copy(
                        wdQuantityError = "Ingresa una cantidad válida (mín. 1)"
                    )
                )
            }
            return
        }

        val capacity = store.wdCapacity
        val matched = store.matchedWdProductFor(capacity)
        val matchedProduct = matched?.product
        val existingIndex = store.cart.indexOfFirst { item ->
            (matchedProduct != null && item.productId == matchedProduct.id) ||
                (item.specs["brand"] == CatalogSpecParser.WD_PURPLE_BRAND &&
                    item.specs["capacity"] == capacity)
        }
        val existingQty = if (existingIndex >= 0) store.cart[existingIndex].quantity else 0
        val combinedQty = existingQty + qty

        if (matchedProduct != null && combinedQty > matchedProduct.quantity) {
            val stockMessage = if (existingQty > 0) {
                "Ya tienes $existingQty en el carrito. Stock disponible: ${matchedProduct.quantity}"
            } else {
                "Stock máximo disponible: ${matchedProduct.quantity}"
            }
            _uiState.update {
                it.copy(store = it.store.copy(wdQuantityError = stockMessage))
            }
            return
        }

        val unitPriceCop = StorePricingPolicy.wdPurpleSalePriceCop(capacity)

        val newItem = QuoteCartItem(
            id = if (existingIndex >= 0) store.cart[existingIndex].id else UUID.randomUUID().toString(),
            category = QuoteOptionCategory.PRODUCT_PURCHASE,
            title = "Disco ${CatalogSpecParser.WD_PURPLE_BRAND} $capacity",
            summary = "Capacidad: $capacity · Cantidad: $combinedQty",
            quantity = combinedQty,
            productId = matchedProduct?.id.orEmpty(),
            unitPriceCop = unitPriceCop,
            specs = mapOf(
                "brand" to CatalogSpecParser.WD_PURPLE_BRAND,
                "capacity" to capacity
            )
        )

        val updatedCart = if (existingIndex >= 0) {
            store.cart.toMutableList().apply { set(existingIndex, newItem) }
        } else {
            store.cart + newItem
        }

        _uiState.update {
            it.copy(
                store = it.store.copy(
                    cart = updatedCart,
                    wdQuantityInput = "1",
                    wdQuantityError = null
                )
            )
        }
        _effects.tryEmit(
            ClientRequestEffect.ShowMessage(
                "Disco ${CatalogSpecParser.WD_PURPLE_BRAND} $capacity agregado al carrito"
            )
        )
    }

    fun onCatalogProductQuantityChange(productId: String, raw: String) {
        val sanitized = sanitizeDigits(raw, maxDigits = 3)
        _uiState.update { state ->
            val updatedInputs = state.store.productQuantityInputs.toMutableMap().apply {
                put(productId, sanitized)
            }
            val updatedErrors = state.store.productQuantityErrors.toMutableMap().apply {
                remove(productId)
            }
            state.copy(
                store = state.store.copy(
                    productQuantityInputs = updatedInputs,
                    productQuantityErrors = updatedErrors
                )
            )
        }
    }

    fun addCatalogProductToStoreCart(spec: ParsedProductSpec) {
        val product = spec.product
        val store = _uiState.value.store
        val rawQty = store.productQuantityInputs[product.id] ?: "1"
        val qty = rawQty.trim().toIntOrNull()

        if (qty == null || qty < 1) {
            setProductQuantityError(product.id, "Ingresa una cantidad válida (mín. 1)")
            return
        }

        val existingIndex = store.cart.indexOfFirst { it.productId == product.id }
        val existingQty = if (existingIndex >= 0) store.cart[existingIndex].quantity else 0
        val combinedQty = existingQty + qty

        if (combinedQty > product.quantity) {
            val stockMessage = if (existingQty > 0) {
                "Ya tienes $existingQty en el carrito. Stock disponible: ${product.quantity}"
            } else {
                "Máximo disponible: ${product.quantity}"
            }
            setProductQuantityError(product.id, stockMessage)
            return
        }

        val unitPriceCop = StorePricingPolicy.calculateRetailPriceCop(spec)
        val summaryParts = buildList {
            spec.brand?.let { add("Marca: $it") }
            spec.dvrChannels?.let { add("${it}CH") }
            spec.resolution?.let { add(it) }
            add("Cantidad: $combinedQty")
        }
        val specsMap = buildMap {
            spec.brand?.let { put("brand", it) }
            spec.resolution?.let { put("resolution", it) }
            spec.dvrChannels?.let { put("dvrChannels", "${it}CH") }
            if (product.modelOrBarcode.isNotBlank()) {
                put("model", product.modelOrBarcode)
            }
        }

        val item = QuoteCartItem(
            id = if (existingIndex >= 0) store.cart[existingIndex].id else UUID.randomUUID().toString(),
            category = QuoteOptionCategory.PRODUCT_PURCHASE,
            title = product.name,
            summary = summaryParts.joinToString(" · "),
            quantity = combinedQty,
            productId = product.id,
            unitPriceCop = unitPriceCop,
            specs = specsMap
        )

        val updatedCart = if (existingIndex >= 0) {
            store.cart.toMutableList().apply { set(existingIndex, item) }
        } else {
            store.cart + item
        }

        _uiState.update { state ->
            val updatedInputs = state.store.productQuantityInputs.toMutableMap().apply {
                put(product.id, "1")
            }
            val updatedErrors = state.store.productQuantityErrors.toMutableMap().apply {
                remove(product.id)
            }
            state.copy(
                store = state.store.copy(
                    cart = updatedCart,
                    productQuantityInputs = updatedInputs,
                    productQuantityErrors = updatedErrors
                )
            )
        }
        _effects.tryEmit(ClientRequestEffect.ShowMessage("${product.name} agregado al carrito"))
    }

    private fun setProductQuantityError(productId: String, message: String) {
        _uiState.update { state ->
            val updatedErrors = state.store.productQuantityErrors.toMutableMap().apply {
                put(productId, message)
            }
            state.copy(store = state.store.copy(productQuantityErrors = updatedErrors))
        }
    }

    fun removeStoreCartItem(itemId: String) {
        _uiState.update { state ->
            state.copy(
                store = state.store.copy(
                    cart = state.store.cart.filterNot { it.id == itemId }
                )
            )
        }
    }

    fun onStoreDeliveryAddressChange(value: String) {
        _uiState.update {
            it.copy(
                store = it.store.copy(
                    deliveryAddress = value,
                    deliveryAddressError = null
                )
            )
        }
    }

    fun onStoreDeliveryNeighborhoodChange(value: String) {
        _uiState.update {
            it.copy(
                store = it.store.copy(
                    deliveryNeighborhood = value,
                    deliveryNeighborhoodError = null
                )
            )
        }
    }

    fun onStoreDeliveryLocationSelected(location: GeoPoint?) {
        _uiState.update {
            it.copy(
                store = it.store.copy(
                    deliveryLocation = location
                )
            )
        }
    }

    fun submitProductSaleOrder() {
        val state = _uiState.value
        if (state.isSubmitting) return

        val store = state.store
        if (store.cart.isEmpty()) {
            _effects.tryEmit(
                ClientRequestEffect.ShowError("Agrega al menos un producto al carrito")
            )
            return
        }

        val addressError = if (store.deliveryAddress.isBlank()) {
            "Ingresa la dirección de entrega"
        } else {
            null
        }
        val neighborhoodError = if (store.deliveryNeighborhood.isBlank()) {
            "Ingresa tu barrio o condominio"
        } else {
            null
        }

        _uiState.update {
            it.copy(
                store = it.store.copy(
                    deliveryAddressError = addressError,
                    deliveryNeighborhoodError = neighborhoodError
                )
            )
        }

        if (addressError != null || neighborhoodError != null) return

        val items = store.cart
        val summary = items.joinToString(" | ") { "${it.title} (x${it.quantity})" }
        val estimatedTotal = store.estimatedTotalCop

        submitOrderInternal(
            requestType = ServiceRequestType.PRODUCT_SALE,
            successMessage = "Pedido de productos confirmado correctamente"
        ) { profile, now, dateLabel ->
            ServiceOrder(
                clientId = profile.uid,
                clientName = profile.displayName.ifBlank { profile.email },
                clientEmail = profile.email,
                clientPhone = pendingPhoneSyncManager.effectivePhoneFor(profile.uid, profile.phone).orEmpty(),
                problemDescription = "Compra de productos: $summary",
                address = store.deliveryAddress.trim(),
                neighborhood = store.deliveryNeighborhood.trim(),
                clientLocation = store.deliveryLocation ?: GeoPoint(),
                status = ServiceStatus.PENDING,
                requestType = ServiceRequestType.PRODUCT_SALE,
                quoteItems = items,
                paidAmountCop = estimatedTotal,
                createdAt = now,
                dateLabel = dateLabel
            )
        }
    }

    // -------------------------------------------------------------------------
    // Envío unificado hacia ServiceRepository
    // -------------------------------------------------------------------------

    private fun submitOrderInternal(
        requestType: ServiceRequestType,
        successMessage: String,
        buildOrder: (profile: UserProfile, now: Long, dateLabel: String) -> ServiceOrder
    ) {
        _uiState.update { it.copy(isSubmitting = true) }
        viewModelScope.launch {
            val profile = _uiState.value.currentUser ?: userRepository.getCurrentProfile()
            if (profile == null) {
                _uiState.update { it.copy(isSubmitting = false) }
                _effects.tryEmit(
                    ClientRequestEffect.ShowError(
                        "No se encontró una sesión activa. Inicia sesión nuevamente."
                    )
                )
                return@launch
            }

            val now = System.currentTimeMillis()
            val dateLabel = formatColombianDateTime(now)
            val order = buildOrder(profile, now, dateLabel)

            val result = serviceRepository.createServiceOrder(order)
            _uiState.update { it.copy(isSubmitting = false) }

            result
                .onSuccess {
                    clearSubmittedSection(requestType)
                    _effects.tryEmit(
                        ClientRequestEffect.RequestSubmitted(
                            requestType = requestType,
                            message = successMessage
                        )
                    )
                }
                .onFailure { error ->
                    _effects.tryEmit(
                        ClientRequestEffect.ShowError(
                            error.message ?: "No se pudo enviar tu solicitud. Intenta nuevamente."
                        )
                    )
                }
        }
    }

    private fun clearSubmittedSection(requestType: ServiceRequestType) {
        _uiState.update { state ->
            when (requestType) {
                ServiceRequestType.MAINTENANCE -> state.copy(
                    maintenance = MaintenanceFormState()
                )
                ServiceRequestType.QUOTATION -> state.copy(
                    quoteCart = emptyList(),
                    expandedQuoteCategory = null
                )
                ServiceRequestType.PRODUCT_SALE -> state.copy(
                    store = state.store.copy(
                        cart = emptyList(),
                        deliveryAddress = "",
                        deliveryNeighborhood = "",
                        deliveryLocation = null,
                        deliveryAddressError = null,
                        deliveryNeighborhoodError = null
                    )
                )
            }
        }
    }

    private fun sanitizeDigits(raw: String, maxDigits: Int): String =
        raw.filter { it.isDigit() }.take(maxDigits)

    private fun formatColombianDateTime(timestampMillis: Long): String {
        val locale = Locale.forLanguageTag("es-CO")
        val formatter = SimpleDateFormat("dd MMM yyyy · h:mm a", locale)
        return formatter.format(Date(timestampMillis))
    }
}

private val SEARCH_DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")

private fun normalizeForSearch(input: String): String {
    val decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
    return SEARCH_DIACRITICS_REGEX.replace(decomposed, "")
        .lowercase(Locale.ROOT)
        .trim()
}
