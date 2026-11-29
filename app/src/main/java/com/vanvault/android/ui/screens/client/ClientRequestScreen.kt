package com.vanvault.android.ui.screens.client

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Dvr
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vanvault.android.domain.model.CatalogSpecParser
import com.vanvault.android.domain.model.GeoPoint
import com.vanvault.android.domain.model.Money
import com.vanvault.android.domain.model.ParsedProductSpec
import com.vanvault.android.domain.model.QuoteCartItem
import com.vanvault.android.domain.model.QuoteOptionCategory
import com.vanvault.android.domain.model.ServiceRequestType
import com.vanvault.android.domain.model.StorePricingPolicy
import com.vanvault.android.ui.components.EmptyState
import com.vanvault.android.ui.components.LoadingButton
import com.vanvault.android.ui.components.LocationPinPickerMap
import com.vanvault.android.ui.components.M3TextField
import com.vanvault.android.ui.components.M3TopBarWithBack
import com.vanvault.android.ui.i18n.LocalAppStrings
import com.vanvault.android.ui.theme.Dimens
import com.vanvault.android.ui.theme.onSuccessContainerColor
import com.vanvault.android.ui.theme.onWarningContainerColor
import com.vanvault.android.ui.theme.successContainerColor
import com.vanvault.android.ui.theme.warningColor
import com.vanvault.android.ui.theme.warningContainerColor
import com.vanvault.android.ui.viewmodel.AlarmSystemQuoteDraft
import com.vanvault.android.ui.viewmodel.CameraSystemQuoteDraft
import com.vanvault.android.ui.viewmodel.ClientRequestEffect
import com.vanvault.android.ui.viewmodel.ClientRequestViewModel
import com.vanvault.android.ui.viewmodel.LedLampQuoteDraft
import com.vanvault.android.ui.viewmodel.MaintenanceFormState
import com.vanvault.android.ui.viewmodel.NetworkInfraQuoteDraft
import com.vanvault.android.ui.viewmodel.ProductStoreState
import com.vanvault.android.ui.viewmodel.StoreCategoryFilter
import com.vanvault.android.ui.viewmodel.WirelessCameraQuoteDraft

/**
 * Pantalla unificada de solicitudes y tienda para clientes VanVault:
 *  1. **Servicio de mantenimiento** ([ServiceRequestType.MAINTENANCE])
 *  2. **Cotización** con carrito multi-instalación ([ServiceRequestType.QUOTATION])
 *  3. **Venta de productos** con inventario real en tienda física ([ServiceRequestType.PRODUCT_SALE])
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientRequestScreen(
    initialMode: ServiceRequestType = ServiceRequestType.MAINTENANCE,
    onBackClick: () -> Unit,
    onRequestSubmitted: () -> Unit,
    viewModel: ClientRequestViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showQuoteCartSheet by remember { mutableStateOf(false) }
    var showStoreCheckoutSheet by remember { mutableStateOf(false) }

    LaunchedEffect(initialMode) {
        viewModel.applyInitialMode(initialMode)
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is ClientRequestEffect.RequestSubmitted -> {
                    showQuoteCartSheet = false
                    showStoreCheckoutSheet = false
                    onRequestSubmitted()
                }
                is ClientRequestEffect.ShowMessage -> {
                    snackbarHostState.showSnackbar(
                        message = effect.message,
                        withDismissAction = true,
                        duration = SnackbarDuration.Short
                    )
                }
                is ClientRequestEffect.ShowError -> {
                    snackbarHostState.showSnackbar(
                        message = effect.message,
                        withDismissAction = true,
                        duration = SnackbarDuration.Short
                    )
                }
            }
        }
    }

    val topBarTitle = when (state.selectedMode) {
        ServiceRequestType.MAINTENANCE -> "Servicio de mantenimiento"
        ServiceRequestType.QUOTATION -> "Cotización"
        ServiceRequestType.PRODUCT_SALE -> "Venta de productos"
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            M3TopBarWithBack(
                title = topBarTitle,
                onBackClick = onBackClick
            )
        },
        bottomBar = {
            when {
                state.selectedMode == ServiceRequestType.QUOTATION && state.quoteCart.isNotEmpty() -> {
                    QuotationBottomCartBar(
                        itemCount = state.quoteCart.size,
                        isSubmitting = state.isSubmitting,
                        onOpenCart = { showQuoteCartSheet = true },
                        onSubmit = viewModel::submitQuotationRequest
                    )
                }
                state.selectedMode == ServiceRequestType.PRODUCT_SALE && state.store.cart.isNotEmpty() -> {
                    StoreBottomCartBar(
                        totalUnits = state.store.totalUnits,
                        estimatedTotalCop = state.store.estimatedTotalCop,
                        hasUnpricedItems = state.store.hasUnpricedItems,
                        onOpenCheckout = { showStoreCheckoutSheet = true }
                    )
                }
            }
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
            verticalArrangement = Arrangement.spacedBy(Dimens.FieldGap)
        ) {
            item(key = "mode_selector") {
                RequestModeSelector(
                    selectedMode = state.selectedMode,
                    quoteCartCount = state.quoteCart.size,
                    storeCartCount = state.store.totalUnits,
                    onModeSelected = viewModel::onModeSelected
                )
            }

            when (state.selectedMode) {
                ServiceRequestType.MAINTENANCE -> {
                    item(key = "maintenance_info_card") {
                        MaintenanceDetailExpandableCard(
                            isExpanded = state.maintenance.isInfoExpanded,
                            onToggle = viewModel::onToggleMaintenanceInfo
                        )
                    }
                    item(key = "maintenance_form_card") {
                        MaintenanceFormSection(
                            state = state.maintenance,
                            isSubmitting = state.isSubmitting,
                            onContextChange = viewModel::onMaintenanceContextChange,
                            onAddressChange = viewModel::onMaintenanceAddressChange,
                            onNeighborhoodChange = viewModel::onMaintenanceNeighborhoodChange,
                            onLocationSelected = viewModel::onMaintenanceLocationSelected,
                            onSubmit = viewModel::submitMaintenanceRequest
                        )
                    }
                }

                ServiceRequestType.QUOTATION -> {
                    item(key = "quotation_banner") {
                        InfoBannerCard(
                            text = "Selecciona una o varias instalaciones, configura sus opciones y agrégalas al carrito. " +
                                "Un técnico asignará los precios y te notificará la cotización para tu aprobación."
                        )
                    }
                    item(key = "quote_opt_camera_system") {
                        CameraSystemQuoteCard(
                            isExpanded = state.expandedQuoteCategory == QuoteOptionCategory.CAMERA_SYSTEM,
                            draft = state.cameraSystemDraft,
                            onToggle = { viewModel.onToggleQuoteCategory(QuoteOptionCategory.CAMERA_SYSTEM) },
                            onWiringChange = viewModel::onCameraWiringChange,
                            onCameraCountChange = viewModel::onCameraCountChange,
                            onCameraResolutionChange = viewModel::onCameraResolutionChange,
                            onDvrChannelsChange = viewModel::onDvrChannelsChange,
                            onDvrResolutionChange = viewModel::onDvrResolutionChange,
                            onHddCapacityChange = viewModel::onQuoteHddCapacityChange,
                            onHddQuantityChange = viewModel::onQuoteHddQuantityChange,
                            onAddToCart = viewModel::addCameraSystemToQuoteCart
                        )
                    }
                    item(key = "quote_opt_wireless_camera") {
                        WirelessCameraQuoteCard(
                            isExpanded = state.expandedQuoteCategory == QuoteOptionCategory.WIRELESS_CAMERA,
                            draft = state.wirelessCameraDraft,
                            onToggle = { viewModel.onToggleQuoteCategory(QuoteOptionCategory.WIRELESS_CAMERA) },
                            onTypeChange = viewModel::onWirelessTypeChange,
                            onQuantityChange = viewModel::onWirelessQuantityChange,
                            onAddToCart = viewModel::addWirelessCameraToQuoteCart
                        )
                    }
                    item(key = "quote_opt_alarm") {
                        AlarmSystemQuoteCard(
                            isExpanded = state.expandedQuoteCategory == QuoteOptionCategory.ALARM_SYSTEM,
                            draft = state.alarmSystemDraft,
                            onToggle = { viewModel.onToggleQuoteCategory(QuoteOptionCategory.ALARM_SYSTEM) },
                            onSensorsChange = viewModel::onAlarmSensorsChange,
                            onDialerChange = viewModel::onAlarmDialerChange,
                            onSirensChange = viewModel::onAlarmSirensChange,
                            onAddToCart = viewModel::addAlarmSystemToQuoteCart
                        )
                    }
                    item(key = "quote_opt_network") {
                        NetworkInfraQuoteCard(
                            isExpanded = state.expandedQuoteCategory == QuoteOptionCategory.NETWORK_INFRASTRUCTURE,
                            draft = state.networkInfraDraft,
                            onToggle = { viewModel.onToggleQuoteCategory(QuoteOptionCategory.NETWORK_INFRASTRUCTURE) },
                            onBrandChange = viewModel::onNetworkBrandChange,
                            onConduitChange = viewModel::onNetworkConduitChange,
                            onPointsChange = viewModel::onNetworkPointsChange,
                            onAddToCart = viewModel::addNetworkInfraToQuoteCart
                        )
                    }
                    item(key = "quote_opt_led") {
                        LedLampQuoteCard(
                            isExpanded = state.expandedQuoteCategory == QuoteOptionCategory.LED_LAMP,
                            draft = state.ledLampDraft,
                            onToggle = { viewModel.onToggleQuoteCategory(QuoteOptionCategory.LED_LAMP) },
                            onQuantityChange = viewModel::onLedQuantityChange,
                            onSizeChange = viewModel::onLedSizeChange,
                            onShapeChange = viewModel::onLedShapeChange,
                            onAddToCart = viewModel::addLedLampToQuoteCart
                        )
                    }
                    item(key = "quote_cart_inline") {
                        QuotationCartSection(
                            items = state.quoteCart,
                            isSubmitting = state.isSubmitting,
                            onRemoveItem = viewModel::removeQuoteCartItem,
                            onSubmit = viewModel::submitQuotationRequest
                        )
                    }
                }

                ServiceRequestType.PRODUCT_SALE -> {
                    val store = state.store

                    if (store.showFeaturedWdCard) {
                        item(key = "store_featured_wd_purple") {
                            FeaturedWdPurpleCard(
                                store = store,
                                onCapacitySelected = viewModel::onStoreWdCapacityChange,
                                onQuantityChange = viewModel::onStoreWdQuantityChange,
                                onAddToCart = viewModel::addFeaturedWdPurpleToStoreCart
                            )
                        }
                    }

                    item(key = "store_search_and_filters") {
                        StoreSearchAndFilterSection(
                            searchQuery = store.searchQuery,
                            selectedFilter = store.selectedFilter,
                            onSearchQueryChange = viewModel::onStoreSearchQueryChange,
                            onFilterSelected = viewModel::onStoreCategoryFilterChange
                        )
                    }

                    if (store.isLoadingInventory) {
                        item(key = "store_loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = Dimens.SectionGap),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                                ) {
                                    CircularProgressIndicator()
                                    Text(
                                        text = "Cargando productos disponibles...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else if (store.inventoryError != null) {
                        item(key = "store_error") {
                            EmptyState(
                                icon = Icons.Filled.Storefront,
                                title = "No se pudo cargar el catálogo",
                                description = store.inventoryError,
                                scrollable = false
                            )
                        }
                    } else {
                        val cameras = store.filteredCameras
                        val dvrs = store.filteredDvrs
                        val others = store.filteredOthers

                        // Sección Cámaras
                        if (cameras.isNotEmpty()) {
                            item(key = "section_header_cameras") {
                                StoreSectionHeader(
                                    icon = Icons.Filled.Videocam,
                                    title = "Cámaras",
                                    count = cameras.size
                                )
                            }
                            items(
                                items = cameras,
                                key = { "cam_${it.product.id}" }
                            ) { spec ->
                                StoreProductCard(
                                    spec = spec,
                                    quantityInput = store.productQuantityInputs[spec.product.id] ?: "1",
                                    quantityError = store.productQuantityErrors[spec.product.id],
                                    onQuantityChange = {
                                        viewModel.onCatalogProductQuantityChange(spec.product.id, it)
                                    },
                                    onAddClick = { viewModel.addCatalogProductToStoreCart(spec) }
                                )
                            }
                        }

                        // Sección DVR + Tarjeta de Garantía obligatoria de 1 año
                        if (store.showDvrWarrantyBanner) {
                            item(key = "section_header_dvr") {
                                StoreSectionHeader(
                                    icon = Icons.AutoMirrored.Filled.Dvr,
                                    title = "Equipos DVR",
                                    count = dvrs.size
                                )
                            }
                            item(key = "dvr_warranty_card") {
                                DvrWarrantyInfoCard()
                            }
                            if (dvrs.isNotEmpty()) {
                                items(
                                    items = dvrs,
                                    key = { "dvr_${it.product.id}" }
                                ) { spec ->
                                    StoreProductCard(
                                        spec = spec,
                                        quantityInput = store.productQuantityInputs[spec.product.id] ?: "1",
                                        quantityError = store.productQuantityErrors[spec.product.id],
                                        onQuantityChange = {
                                            viewModel.onCatalogProductQuantityChange(spec.product.id, it)
                                        },
                                        onAddClick = { viewModel.addCatalogProductToStoreCart(spec) }
                                    )
                                }
                            } else if (store.selectedFilter == StoreCategoryFilter.DVR) {
                                item(key = "dvr_empty") {
                                    EmptyState(
                                        icon = Icons.AutoMirrored.Filled.Dvr,
                                        title = "Sin DVR disponibles",
                                        description = "No hay equipos DVR en stock para tu búsqueda actual.",
                                        scrollable = false
                                    )
                                }
                            }
                        }

                        // Sección Otros productos
                        if (others.isNotEmpty()) {
                            item(key = "section_header_others") {
                                StoreSectionHeader(
                                    icon = Icons.Filled.Devices,
                                    title = "Otros productos",
                                    count = others.size
                                )
                            }
                            items(
                                items = others,
                                key = { "other_${it.product.id}" }
                            ) { spec ->
                                StoreProductCard(
                                    spec = spec,
                                    quantityInput = store.productQuantityInputs[spec.product.id] ?: "1",
                                    quantityError = store.productQuantityErrors[spec.product.id],
                                    onQuantityChange = {
                                        viewModel.onCatalogProductQuantityChange(spec.product.id, it)
                                    },
                                    onAddClick = { viewModel.addCatalogProductToStoreCart(spec) }
                                )
                            }
                        }

                        // Estado vacío si no hay resultados para la búsqueda o filtro
                        val noCatalogResults = cameras.isEmpty() && dvrs.isEmpty() && others.isEmpty()
                        if (noCatalogResults && !store.showFeaturedWdCard && store.selectedFilter != StoreCategoryFilter.DVR) {
                            item(key = "store_empty_search") {
                                EmptyState(
                                    icon = Icons.Filled.Search,
                                    title = "Sin resultados",
                                    description = "No encontramos productos en stock que coincidan con tu filtro o búsqueda.",
                                    scrollable = false
                                )
                            }
                        }
                    }

                    // Carrito y checkout de productos en línea
                    item(key = "store_checkout_inline") {
                        StoreCheckoutSection(
                            store = store,
                            isSubmitting = state.isSubmitting,
                            onRemoveItem = viewModel::removeStoreCartItem,
                            onAddressChange = viewModel::onStoreDeliveryAddressChange,
                            onNeighborhoodChange = viewModel::onStoreDeliveryNeighborhoodChange,
                            onLocationSelected = viewModel::onStoreDeliveryLocationSelected,
                            onConfirmOrder = viewModel::submitProductSaleOrder
                        )
                    }
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(Dimens.SectionGap))
            }
        }
    }

    if (showQuoteCartSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQuoteCartSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(
                        horizontal = Dimens.HorizontalPadding,
                        vertical = Dimens.CardPadding
                    ),
                verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
            ) {
                QuotationCartSection(
                    items = state.quoteCart,
                    isSubmitting = state.isSubmitting,
                    onRemoveItem = viewModel::removeQuoteCartItem,
                    onSubmit = viewModel::submitQuotationRequest
                )
            }
        }
    }

    if (showStoreCheckoutSheet) {
        ModalBottomSheet(
            onDismissRequest = { showStoreCheckoutSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(
                        horizontal = Dimens.HorizontalPadding,
                        vertical = Dimens.CardPadding
                    ),
                verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
            ) {
                StoreCheckoutSection(
                    store = state.store,
                    isSubmitting = state.isSubmitting,
                    onRemoveItem = viewModel::removeStoreCartItem,
                    onAddressChange = viewModel::onStoreDeliveryAddressChange,
                    onNeighborhoodChange = viewModel::onStoreDeliveryNeighborhoodChange,
                    onLocationSelected = viewModel::onStoreDeliveryLocationSelected,
                    onConfirmOrder = viewModel::submitProductSaleOrder
                )
            }
        }
    }
}

// =============================================================================
// Selector superior de las 3 categorías principales
// =============================================================================

@Composable
private fun RequestModeSelector(
    selectedMode: ServiceRequestType,
    quoteCartCount: Int,
    storeCartCount: Int,
    onModeSelected: (ServiceRequestType) -> Unit
) {
    val isLargeFont = LocalDensity.current.fontScale > 1.3f

    val options = listOf(
        Triple(ServiceRequestType.MAINTENANCE, "Servicio de mantenimiento", Icons.Filled.Build),
        Triple(ServiceRequestType.QUOTATION, "Cotización", Icons.Filled.RequestQuote),
        Triple(ServiceRequestType.PRODUCT_SALE, "Venta de productos", Icons.Filled.Storefront)
    )

    if (isLargeFont) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
        ) {
            options.forEach { (mode, label, icon) ->
                val badge = when (mode) {
                    ServiceRequestType.QUOTATION -> quoteCartCount
                    ServiceRequestType.PRODUCT_SALE -> storeCartCount
                    ServiceRequestType.MAINTENANCE -> 0
                }
                ModeSelectorTile(
                    label = label,
                    icon = icon,
                    isSelected = selectedMode == mode,
                    badgeCount = badge,
                    horizontalLayout = true,
                    onClick = { onModeSelected(mode) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
        ) {
            options.forEach { (mode, label, icon) ->
                val badge = when (mode) {
                    ServiceRequestType.QUOTATION -> quoteCartCount
                    ServiceRequestType.PRODUCT_SALE -> storeCartCount
                    ServiceRequestType.MAINTENANCE -> 0
                }
                ModeSelectorTile(
                    label = label,
                    icon = icon,
                    isSelected = selectedMode == mode,
                    badgeCount = badge,
                    horizontalLayout = false,
                    onClick = { onModeSelected(mode) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }
    }
}

@Composable
private fun ModeSelectorTile(
    label: String,
    icon: ImageVector,
    isSelected: Boolean,
    badgeCount: Int,
    horizontalLayout: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val contentColor = if (isSelected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val border = if (isSelected) {
        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    }

    Surface(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 72.dp)
            .semantics {
                selected = isSelected
                role = Role.Tab
                contentDescription = label
            },
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        contentColor = contentColor,
        border = border
    ) {
        if (horizontalLayout) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.CardPadding, vertical = Dimens.CardGap),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
            ) {
                ModeIconWithBadge(icon = icon, badgeCount = badgeCount)
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = Dimens.ItemGap, vertical = Dimens.CardGap),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                ModeIconWithBadge(icon = icon, badgeCount = badgeCount)
                Spacer(modifier = Modifier.height(Dimens.MicroGap))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ModeIconWithBadge(
    icon: ImageVector,
    badgeCount: Int
) {
    if (badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Text(badgeCount.toString())
                }
            }
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(Dimens.IconSize)
            )
        }
    } else {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(Dimens.IconSize)
        )
    }
}

// =============================================================================
// Categoría 1: Servicio de mantenimiento
// =============================================================================

@Composable
private fun MaintenanceDetailExpandableCard(
    isExpanded: Boolean,
    onToggle: () -> Unit
) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .heightIn(min = Dimens.MinTouchTarget)
                    .padding(Dimens.CardPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
            ) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(Dimens.IconSize)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "¿Cómo funciona el costo del mantenimiento?",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Toca para ${if (isExpanded) "ocultar" else "ver"} el detalle",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (isExpanded) "Contraer detalle" else "Expandir detalle",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = Dimens.CardPadding,
                            end = Dimens.CardPadding,
                            bottom = Dimens.CardPadding
                        ),
                    verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "El costo final depende de lo que el técnico encuentre en el sitio durante la revisión e incluye:",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    MaintenanceBulletPoint(
                        title = "Mano de obra",
                        description = "Diagnóstico técnico, corrección de fallas y puesta a punto."
                    )
                    MaintenanceBulletPoint(
                        title = "Equipos o accesorios que requieren cambio",
                        description = "Cámara, DVR, disco duro, sensor, discador, borneras, video balun, regulador de voltaje, UPS, baterías (DVR, UPS, sensores, etc.) u otro."
                    )
                    MaintenanceBulletPoint(
                        title = "Materiales que se deban instalar de nuevo",
                        description = "Cable UTP, condiflex, etc."
                    )
                }
            }
        }
    }
}

@Composable
private fun MaintenanceBulletPoint(
    title: String,
    description: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MaintenanceFormSection(
    state: MaintenanceFormState,
    isSubmitting: Boolean,
    onContextChange: (String) -> Unit,
    onAddressChange: (String) -> Unit,
    onNeighborhoodChange: (String) -> Unit,
    onLocationSelected: (GeoPoint?) -> Unit,
    onSubmit: () -> Unit
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val addressFocus = remember { FocusRequester() }
    val neighborhoodFocus = remember { FocusRequester() }
    val strings = LocalAppStrings.current

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.FieldGap)
        ) {
            Text(
                text = "Datos de tu solicitud de mantenimiento",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Campo 1: Contexto corto de lo ocurrido (máx. 300 caracteres con contador en vivo)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
            ) {
                M3TextField(
                    value = state.contextText,
                    onValueChange = onContextChange,
                    label = "Contexto corto de lo ocurrido",
                    singleLine = false,
                    minLines = 4,
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next,
                    keyboardActions = KeyboardActions(
                        onNext = { addressFocus.requestFocus() }
                    ),
                    isError = state.contextError != null,
                    errorMessage = state.contextError,
                    enabled = !isSubmitting
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Describe brevemente la falla presentada",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${state.contextText.length} / ${MaintenanceFormState.MAX_CONTEXT_LENGTH}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (state.contextText.length >= MaintenanceFormState.MAX_CONTEXT_LENGTH) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            // Campo 2 (fila nueva debajo): Dirección de su residencia
            M3TextField(
                value = state.address,
                onValueChange = onAddressChange,
                label = "Dirección de su residencia",
                modifier = Modifier.focusRequester(addressFocus),
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Next,
                keyboardActions = KeyboardActions(
                    onNext = { neighborhoodFocus.requestFocus() }
                ),
                isError = state.addressError != null,
                errorMessage = state.addressError,
                enabled = !isSubmitting
            )

            // Campo 3 (fila nueva debajo): Barrio o condominio
            M3TextField(
                value = state.neighborhood,
                onValueChange = onNeighborhoodChange,
                label = "Barrio o condominio",
                modifier = Modifier.focusRequester(neighborhoodFocus),
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Done,
                keyboardActions = KeyboardActions(
                    onDone = {
                        keyboardController?.hide()
                        onSubmit()
                    }
                ),
                isError = state.neighborhoodError != null,
                errorMessage = state.neighborhoodError,
                enabled = !isSubmitting
            )

            LocationPinPickerMap(
                selectedLocation = state.selectedLocation,
                onLocationSelected = onLocationSelected,
                enabled = !isSubmitting
            )

            LoadingButton(
                text = "Enviar solicitud de mantenimiento",
                onClick = {
                    keyboardController?.hide()
                    onSubmit()
                },
                modifier = Modifier.fillMaxWidth(),
                isLoading = isSubmitting,
                enabled = !isSubmitting,
                loadingText = strings.loading
            )
        }
    }
}

// =============================================================================
// Categoría 2: Cotización (5 tarjetas expandibles + carrito de cotización)
// =============================================================================

@Composable
private fun InfoBannerCard(text: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardPadding),
            horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = null,
                modifier = Modifier.size(Dimens.IconSize)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun ExpandableQuoteOptionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    onAddToCart: () -> Unit,
    content: @Composable () -> Unit
) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(
            width = if (isExpanded) 1.5.dp else 1.dp,
            color = if (isExpanded) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .heightIn(min = 64.dp)
                    .padding(Dimens.CardPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = if (isExpanded) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (isExpanded) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(Dimens.IconSize)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (isExpanded) "Contraer opción" else "Expandir opción",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = Dimens.CardPadding,
                            end = Dimens.CardPadding,
                            bottom = Dimens.CardPadding
                        ),
                    verticalArrangement = Arrangement.spacedBy(Dimens.FieldGap)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    content()
                    FilledTonalButton(
                        onClick = onAddToCart,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Dimens.MinTouchTarget),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddShoppingCart,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(Dimens.ItemGap))
                        Text(
                            text = "Agregar al carrito",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraSystemQuoteCard(
    isExpanded: Boolean,
    draft: CameraSystemQuoteDraft,
    onToggle: () -> Unit,
    onWiringChange: (String) -> Unit,
    onCameraCountChange: (String) -> Unit,
    onCameraResolutionChange: (String) -> Unit,
    onDvrChannelsChange: (Int) -> Unit,
    onDvrResolutionChange: (String) -> Unit,
    onHddCapacityChange: (String) -> Unit,
    onHddQuantityChange: (String) -> Unit,
    onAddToCart: () -> Unit
) {
    ExpandableQuoteOptionCard(
        icon = Icons.Filled.Videocam,
        title = "Instalación de sistemas de cámaras",
        subtitle = "3 en adelante + DVR + disco duro + accesorios + materiales",
        isExpanded = isExpanded,
        onToggle = onToggle,
        onAddToCart = onAddToCart
    ) {
        // 1. Cableado de red de las cámaras
        OptionGroupLabel("Cableado de red de las cámaras")
        SingleChoiceOptionRow(
            options = CameraSystemQuoteDraft.WIRING_OPTIONS,
            selectedOption = draft.wiringType,
            onSelect = onWiringChange
        )

        // 2. Número de cámaras (manual numeric input, min 3, max 16)
        M3TextField(
            value = draft.cameraCountInput,
            onValueChange = onCameraCountChange,
            label = "Número de cámaras (mínimo 3)",
            keyboardType = KeyboardType.Number,
            imeAction = ImeAction.Next,
            isError = draft.cameraCountError != null,
            errorMessage = draft.cameraCountError,
            supportingText = "Ingresa entre 3 y 16 cámaras"
        )

        // 3. Resolución de cámaras
        OptionGroupLabel("Resolución de cámaras")
        SingleChoiceChipGroup(
            options = CatalogSpecParser.CAMERA_RESOLUTIONS,
            selectedOption = draft.cameraResolution,
            onSelect = onCameraResolutionChange
        )

        // 4. Cantidad de canales del DVR (regla automática técnica según cámaras)
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)) {
            OptionGroupLabel("Cantidad de canales del DVR")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
            ) {
                CatalogSpecParser.DVR_CHANNEL_OPTIONS.forEach { channels ->
                    val enabled = CatalogSpecParser.isDvrChannelEnabled(
                        channels = channels,
                        cameraCount = draft.effectiveCameraCountForDvr
                    )
                    val isSelected = draft.dvrChannels == channels && enabled
                    SelectableOptionTile(
                        label = "$channels canales",
                        isSelected = isSelected,
                        enabled = enabled,
                        onClick = { onDvrChannelsChange(channels) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            val allowedChannels = CatalogSpecParser.allowedDvrChannels(draft.effectiveCameraCountForDvr)
            if (draft.effectiveCameraCountForDvr > 4 && allowedChannels.isNotEmpty()) {
                Text(
                    text = "Con ${draft.effectiveCameraCountForDvr} cámaras necesitas un DVR de " +
                        "${allowedChannels.joinToString(" o ")} canales.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // 5. Resolución del DVR
        OptionGroupLabel("Resolución del DVR")
        SingleChoiceOptionRow(
            options = CatalogSpecParser.DVR_RESOLUTIONS,
            selectedOption = draft.dvrResolution,
            onSelect = onDvrResolutionChange
        )

        // 6. Disco duro Western Digital Purple (24/7)
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)) {
            OptionGroupLabel("Disco duro ${CatalogSpecParser.WD_PURPLE_BRAND} (24/7)")
            Text(
                text = "Capacidad del disco duro",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            WdPurpleCapacityGrid(
                selectedCapacity = draft.hddCapacity,
                onSelectCapacity = onHddCapacityChange
            )
            M3TextField(
                value = draft.hddQuantityInput,
                onValueChange = onHddQuantityChange,
                label = "Cantidad de discos duros",
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done,
                isError = draft.hddQuantityError != null,
                errorMessage = draft.hddQuantityError,
                supportingText = "1 o más unidades"
            )
        }
    }
}

@Composable
private fun WirelessCameraQuoteCard(
    isExpanded: Boolean,
    draft: WirelessCameraQuoteDraft,
    onToggle: () -> Unit,
    onTypeChange: (String) -> Unit,
    onQuantityChange: (String) -> Unit,
    onAddToCart: () -> Unit
) {
    ExpandableQuoteOptionCard(
        icon = Icons.Filled.Wifi,
        title = "Instalación de cámaras inalámbricas",
        subtitle = "Accesorios + materiales incluidos",
        isExpanded = isExpanded,
        onToggle = onToggle,
        onAddToCart = onAddToCart
    ) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
        ) {
            Row(
                modifier = Modifier.padding(horizontal = Dimens.CardGap, vertical = Dimens.ItemGap),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
            ) {
                Icon(
                    imageVector = Icons.Filled.VerifiedUser,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Marca: ${WirelessCameraQuoteDraft.BRAND}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        OptionGroupLabel("Tipo de conexión")
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)) {
            DescriptiveRadioOptionCard(
                title = WirelessCameraQuoteDraft.TYPE_WIFI,
                description = WirelessCameraQuoteDraft.WIFI_DESCRIPTION,
                isSelected = draft.connectionType == WirelessCameraQuoteDraft.TYPE_WIFI,
                onClick = { onTypeChange(WirelessCameraQuoteDraft.TYPE_WIFI) }
            )
            DescriptiveRadioOptionCard(
                title = WirelessCameraQuoteDraft.TYPE_WIRED,
                description = WirelessCameraQuoteDraft.WIRED_DESCRIPTION,
                isSelected = draft.connectionType == WirelessCameraQuoteDraft.TYPE_WIRED,
                onClick = { onTypeChange(WirelessCameraQuoteDraft.TYPE_WIRED) }
            )
        }

        M3TextField(
            value = draft.quantityInput,
            onValueChange = onQuantityChange,
            label = "Cantidad de cámaras",
            keyboardType = KeyboardType.Number,
            imeAction = ImeAction.Done,
            isError = draft.quantityError != null,
            errorMessage = draft.quantityError,
            supportingText = "1 o más cámaras EZVIZ"
        )
    }
}

@Composable
private fun AlarmSystemQuoteCard(
    isExpanded: Boolean,
    draft: AlarmSystemQuoteDraft,
    onToggle: () -> Unit,
    onSensorsChange: (String) -> Unit,
    onDialerChange: (Boolean) -> Unit,
    onSirensChange: (String) -> Unit,
    onAddToCart: () -> Unit
) {
    ExpandableQuoteOptionCard(
        icon = Icons.Filled.NotificationsActive,
        title = "Instalación de sistema de alarma",
        subtitle = "Sensores, discador y corneta(s) (1 o más)",
        isExpanded = isExpanded,
        onToggle = onToggle,
        onAddToCart = onAddToCart
    ) {
        Text(
            text = "Incluye instalación y configuración de sensores, discador telefónico/módulo y corneta(s) de alerta.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        M3TextField(
            value = draft.sensorsQuantityInput,
            onValueChange = onSensorsChange,
            label = "Cantidad de sensores",
            keyboardType = KeyboardType.Number,
            imeAction = ImeAction.Next,
            isError = draft.sensorsQuantityError != null,
            errorMessage = draft.sensorsQuantityError,
            supportingText = "1 o más sensores"
        )

        OptionGroupLabel("Discador telefónico / módulo")
        SingleChoiceOptionRow(
            options = listOf("Incluido", "No requerido"),
            selectedOption = if (draft.dialerIncluded) "Incluido" else "No requerido",
            onSelect = { onDialerChange(it == "Incluido") }
        )

        M3TextField(
            value = draft.sirensQuantityInput,
            onValueChange = onSirensChange,
            label = "Cantidad de cornetas (sirenas)",
            keyboardType = KeyboardType.Number,
            imeAction = ImeAction.Done,
            isError = draft.sirensQuantityError != null,
            errorMessage = draft.sirensQuantityError,
            supportingText = "1 o más cornetas"
        )
    }
}

@Composable
private fun NetworkInfraQuoteCard(
    isExpanded: Boolean,
    draft: NetworkInfraQuoteDraft,
    onToggle: () -> Unit,
    onBrandChange: (String) -> Unit,
    onConduitChange: (String) -> Unit,
    onPointsChange: (String) -> Unit,
    onAddToCart: () -> Unit
) {
    ExpandableQuoteOptionCard(
        icon = Icons.Filled.Router,
        title = "Instalación de infraestructura de red",
        subtitle = "Accesorios + materiales + equipos a instalar",
        isExpanded = isExpanded,
        onToggle = onToggle,
        onAddToCart = onAddToCart
    ) {
        OptionGroupLabel("Equipos a instalar")
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)) {
            DescriptiveRadioOptionCard(
                title = NetworkInfraQuoteDraft.BRAND_TP_LINK,
                description = NetworkInfraQuoteDraft.TP_LINK_DESCRIPTION,
                isSelected = draft.equipmentBrand == NetworkInfraQuoteDraft.BRAND_TP_LINK,
                onClick = { onBrandChange(NetworkInfraQuoteDraft.BRAND_TP_LINK) }
            )
            DescriptiveRadioOptionCard(
                title = NetworkInfraQuoteDraft.BRAND_HIKVISION,
                description = NetworkInfraQuoteDraft.HIKVISION_DESCRIPTION,
                isSelected = draft.equipmentBrand == NetworkInfraQuoteDraft.BRAND_HIKVISION,
                onClick = { onBrandChange(NetworkInfraQuoteDraft.BRAND_HIKVISION) }
            )
        }

        OptionGroupLabel("Material de tubería")
        SingleChoiceOptionRow(
            options = NetworkInfraQuoteDraft.CONDUIT_OPTIONS,
            selectedOption = draft.conduitMaterial,
            onSelect = onConduitChange
        )

        // Debajo de las opciones anteriores: Instalación de puntos de red
        M3TextField(
            value = draft.networkPointsInput,
            onValueChange = onPointsChange,
            label = "Instalación de puntos de red",
            keyboardType = KeyboardType.Number,
            imeAction = ImeAction.Done,
            isError = draft.networkPointsError != null,
            errorMessage = draft.networkPointsError,
            supportingText = "Cantidad de puntos de red (1 o más)"
        )
    }
}

@Composable
private fun LedLampQuoteCard(
    isExpanded: Boolean,
    draft: LedLampQuoteDraft,
    onToggle: () -> Unit,
    onQuantityChange: (String) -> Unit,
    onSizeChange: (String) -> Unit,
    onShapeChange: (String) -> Unit,
    onAddToCart: () -> Unit
) {
    ExpandableQuoteOptionCard(
        icon = Icons.Filled.Lightbulb,
        title = "Instalación de lámpara LED",
        subtitle = "Bombilla/panel LED moderno para hogares en Colombia",
        isExpanded = isExpanded,
        onToggle = onToggle,
        onAddToCart = onAddToCart
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceContainerHighest
        ) {
            Column(
                modifier = Modifier.padding(Dimens.CardGap),
                verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
            ) {
                Text(
                    text = "Incluye:",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "• Mano de obra\n• Bombilla LED\n• Materiales (si es necesario emplear)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        M3TextField(
            value = draft.quantityInput,
            onValueChange = onQuantityChange,
            label = "Cantidad de bombillas",
            keyboardType = KeyboardType.Number,
            imeAction = ImeAction.Done,
            isError = draft.quantityError != null,
            errorMessage = draft.quantityError,
            supportingText = "1 o más bombillas LED"
        )

        OptionGroupLabel("Tamaño")
        SingleChoiceChipGroup(
            options = CatalogSpecParser.LED_SIZES,
            selectedOption = draft.size,
            onSelect = onSizeChange
        )

        OptionGroupLabel("Forma")
        SingleChoiceOptionRow(
            options = CatalogSpecParser.LED_SHAPES,
            selectedOption = draft.shape,
            onSelect = onShapeChange
        )
    }
}

@Composable
private fun QuotationCartSection(
    items: List<QuoteCartItem>,
    isSubmitting: Boolean,
    onRemoveItem: (String) -> Unit,
    onSubmit: () -> Unit
) {
    val strings = LocalAppStrings.current

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
            ) {
                Icon(
                    imageVector = Icons.Filled.ShoppingCart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Carrito de cotización (${items.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (items.isEmpty()) {
                Text(
                    text = "Aún no has agregado instalaciones al carrito. Expande cualquiera de las 5 opciones anteriores, configúrala y presiona «Agregar al carrito».",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                items.forEachIndexed { index, item ->
                    if (index > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = item.category.labelEs,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = item.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { onRemoveItem(item.id) },
                            modifier = Modifier.size(Dimens.MinTouchTarget)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Quitar ${item.title} del carrito",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Text(
                    text = "No necesitas ingresar dirección en este paso. Podrás indicar tu dirección y barrio cuando apruebes el valor cotizado por el técnico.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                LoadingButton(
                    text = "Enviar solicitud de cotización",
                    onClick = onSubmit,
                    modifier = Modifier.fillMaxWidth(),
                    isLoading = isSubmitting,
                    enabled = !isSubmitting,
                    loadingText = strings.loading
                )
            }
        }
    }
}

@Composable
private fun QuotationBottomCartBar(
    itemCount: Int,
    isSubmitting: Boolean,
    onOpenCart: () -> Unit,
    onSubmit: () -> Unit
) {
    Surface(
        tonalElevation = 3.dp,
        shadowElevation = 6.dp,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = Dimens.HorizontalPadding, vertical = Dimens.CardGap),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Carrito de cotización",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "$itemCount ${if (itemCount == 1) "ítem agregado" else "ítems agregados"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedButton(
                onClick = onOpenCart,
                modifier = Modifier.heightIn(min = Dimens.MinTouchTarget),
                shape = MaterialTheme.shapes.medium
            ) {
                Text("Ver carrito")
            }
            Button(
                onClick = onSubmit,
                enabled = !isSubmitting,
                modifier = Modifier.heightIn(min = Dimens.MinTouchTarget),
                shape = MaterialTheme.shapes.medium
            ) {
                Text("Enviar")
            }
        }
    }
}

// =============================================================================
// Categoría 3: Venta de productos (Tienda física)
// =============================================================================

@Composable
private fun FeaturedWdPurpleCard(
    store: ProductStoreState,
    onCapacitySelected: (String) -> Unit,
    onQuantityChange: (String) -> Unit,
    onAddToCart: () -> Unit
) {
    val matched = remember(store.allAvailableProducts, store.wdCapacity) {
        store.matchedWdProductFor(store.wdCapacity)
    }
    val wdPriceMoney = remember(store.wdCapacity) {
        StorePricingPolicy.wdPurpleSalePriceMoney(store.wdCapacity)
    }

    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Storage,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(Dimens.IconSize)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Disco ${CatalogSpecParser.WD_PURPLE_BRAND}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Dedicado para grabación 24/7 — Disponible en tienda física",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OptionGroupLabel("Capacidad disponible")
            WdPurpleCapacityGrid(
                selectedCapacity = store.wdCapacity,
                onSelectCapacity = onCapacitySelected
            )

            // Información de precio público WD Purple y disponibilidad
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.successContainerColor
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.CardGap, vertical = Dimens.ItemGap),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Precio: ${wdPriceMoney.toDisplayString()}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.onSuccessContainerColor
                    )
                    Text(
                        text = if (matched != null) {
                            "Disponible: ${matched.product.quantity}"
                        } else {
                            "Disponible en tienda física"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.onSuccessContainerColor,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            M3TextField(
                value = store.wdQuantityInput,
                onValueChange = onQuantityChange,
                label = "Cantidad de discos",
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done,
                isError = store.wdQuantityError != null,
                errorMessage = store.wdQuantityError,
                supportingText = "1 o más unidades"
            )

            Button(
                onClick = onAddToCart,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Dimens.MinTouchTarget),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(
                    imageVector = Icons.Filled.AddShoppingCart,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(Dimens.ItemGap))
                Text(
                    text = "Agregar disco al carrito",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun StoreSearchAndFilterSection(
    searchQuery: String,
    selectedFilter: StoreCategoryFilter,
    onSearchQueryChange: (String) -> Unit,
    onFilterSelected: (StoreCategoryFilter) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Buscar cámaras, DVR, marca, resolución...") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null
                )
            },
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        modifier = Modifier.size(Dimens.MinTouchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Limpiar búsqueda"
                        )
                    }
                }
            },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline
            )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
        ) {
            StoreCategoryFilter.entries.forEach { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { onFilterSelected(filter) },
                    label = { Text(filter.labelEs) },
                    modifier = Modifier.heightIn(min = Dimens.MinTouchTarget),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
            }
        }
    }
}

@Composable
private fun StoreSectionHeader(
    icon: ImageVector,
    title: String,
    count: Int
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = Dimens.MicroGap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(Dimens.IconSize)
        )
        Text(
            text = "$title ($count)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
private fun DvrWarrantyInfoCard() {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.warningContainerColor
        ),
        border = BorderStroke(1.dp, MaterialTheme.warningColor)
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
                    imageVector = Icons.Filled.VerifiedUser,
                    contentDescription = null,
                    tint = MaterialTheme.onWarningContainerColor,
                    modifier = Modifier.size(Dimens.IconSize)
                )
                Text(
                    text = CatalogSpecParser.DVR_WARRANTY_TITLE,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.onWarningContainerColor
                )
            }
            Text(
                text = CatalogSpecParser.DVR_WARRANTY_TEXT,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.onWarningContainerColor
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StoreProductCard(
    spec: ParsedProductSpec,
    quantityInput: String,
    quantityError: String?,
    onQuantityChange: (String) -> Unit,
    onAddClick: () -> Unit
) {
    val product = spec.product
    val retailPriceMoney = remember(spec) {
        StorePricingPolicy.calculateRetailPriceMoney(spec)
    }
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (product.modelOrBarcode.isNotBlank()) {
                    Text(
                        text = "Ref: ${product.modelOrBarcode}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Chips de especificaciones detectadas por CatalogSpecParser
            val specChips = buildList {
                spec.dvrChannels?.let { add("${it}CH") }
                spec.resolution?.let { add(it) }
                spec.brand?.let { add(it) }
            }
            if (specChips.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                    verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                ) {
                    specChips.forEach { label ->
                        Surface(
                            shape = MaterialTheme.shapes.extraSmall,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(
                                    horizontal = Dimens.ItemGap,
                                    vertical = Dimens.MicroGap
                                )
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Precio: ${retailPriceMoney.toDisplayString()}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(Dimens.ItemGap))
                Surface(
                    shape = MaterialTheme.shapes.extraSmall,
                    color = MaterialTheme.successContainerColor
                ) {
                    Text(
                        text = "Disponible: ${product.quantity}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.onSuccessContainerColor,
                        modifier = Modifier.padding(
                            horizontal = Dimens.ItemGap,
                            vertical = Dimens.MicroGap
                        )
                    )
                }
            }

            // Entrada numérica manual + botón Agregar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
            ) {
                OutlinedTextField(
                    value = quantityInput,
                    onValueChange = onQuantityChange,
                    modifier = Modifier.weight(1f),
                    label = { Text("Cantidad") },
                    singleLine = true,
                    isError = quantityError != null,
                    supportingText = quantityError?.let { msg ->
                        { Text(msg, color = MaterialTheme.colorScheme.error) }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    shape = MaterialTheme.shapes.small,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        errorBorderColor = MaterialTheme.colorScheme.error
                    )
                )

                FilledTonalButton(
                    onClick = onAddClick,
                    modifier = Modifier
                        .padding(top = Dimens.MicroGap)
                        .heightIn(min = Dimens.ButtonHeight),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddShoppingCart,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(Dimens.MicroGap))
                    Text("Agregar")
                }
            }
        }
    }
}

@Composable
private fun StoreCheckoutSection(
    store: ProductStoreState,
    isSubmitting: Boolean,
    onRemoveItem: (String) -> Unit,
    onAddressChange: (String) -> Unit,
    onNeighborhoodChange: (String) -> Unit,
    onLocationSelected: (GeoPoint?) -> Unit,
    onConfirmOrder: () -> Unit
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val neighborhoodFocus = remember { FocusRequester() }
    val strings = LocalAppStrings.current

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
            ) {
                Icon(
                    imageVector = Icons.Filled.ShoppingCart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Carrito de productos (${store.totalUnits})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (store.cart.isEmpty()) {
                Text(
                    text = "Agrega discos duros, cámaras, DVR u otros productos del catálogo para realizar tu pedido.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                store.cart.forEachIndexed { index, item ->
                    if (index > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    val unitPriceLabel = if (item.unitPriceCop > 0L) {
                        Money.ofCop(item.unitPriceCop).toDisplayString()
                    } else {
                        "Precio por confirmar"
                    }
                    val subtotalLabel = if (item.unitPriceCop > 0L) {
                        Money.ofCop(item.unitPriceCop * item.quantity).toDisplayString()
                    } else {
                        "Por confirmar"
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Cant.: ${item.quantity} · Unit.: $unitPriceLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Subtotal: $subtotalLabel",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { onRemoveItem(item.id) },
                            modifier = Modifier.size(Dimens.MinTouchTarget)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Quitar ${item.title} del carrito",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Total estimado (COP)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = Money.ofCop(store.estimatedTotalCop).toDisplayString(),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (store.hasUnpricedItems) {
                    Text(
                        text = "*Algunos artículos sin precio en inventario se confirmarán antes del despacho.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Text(
                    text = "Datos de entrega",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                M3TextField(
                    value = store.deliveryAddress,
                    onValueChange = onAddressChange,
                    label = "Dirección de entrega",
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next,
                    keyboardActions = KeyboardActions(
                        onNext = { neighborhoodFocus.requestFocus() }
                    ),
                    isError = store.deliveryAddressError != null,
                    errorMessage = store.deliveryAddressError,
                    enabled = !isSubmitting
                )

                M3TextField(
                    value = store.deliveryNeighborhood,
                    onValueChange = onNeighborhoodChange,
                    label = "Barrio o condominio",
                    modifier = Modifier.focusRequester(neighborhoodFocus),
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Done,
                    keyboardActions = KeyboardActions(
                        onDone = {
                            keyboardController?.hide()
                            onConfirmOrder()
                        }
                    ),
                    isError = store.deliveryNeighborhoodError != null,
                    errorMessage = store.deliveryNeighborhoodError,
                    enabled = !isSubmitting
                )

                LocationPinPickerMap(
                    selectedLocation = store.deliveryLocation,
                    onLocationSelected = onLocationSelected,
                    mapHeight = 200.dp,
                    enabled = !isSubmitting
                )

                LoadingButton(
                    text = "Confirmar pedido de productos",
                    onClick = {
                        keyboardController?.hide()
                        onConfirmOrder()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    isLoading = isSubmitting,
                    enabled = !isSubmitting,
                    loadingText = strings.loading
                )
            }
        }
    }
}

@Composable
private fun StoreBottomCartBar(
    totalUnits: Int,
    estimatedTotalCop: Long,
    hasUnpricedItems: Boolean,
    onOpenCheckout: () -> Unit
) {
    Surface(
        tonalElevation = 3.dp,
        shadowElevation = 6.dp,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = Dimens.HorizontalPadding, vertical = Dimens.CardGap),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$totalUnits ${if (totalUnits == 1) "producto" else "productos"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = buildString {
                        append(Money.ofCop(estimatedTotalCop).toDisplayString())
                        if (hasUnpricedItems) append(" + por confirmar")
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Button(
                onClick = onOpenCheckout,
                modifier = Modifier.heightIn(min = Dimens.MinTouchTarget),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(
                    imageVector = Icons.Filled.ShoppingCart,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(Dimens.ItemGap))
                Text("Finalizar pedido")
            }
        }
    }
}

// =============================================================================
// Componentes reutilizables M3 internos (botones cuadrados WD, selectores, etc.)
// =============================================================================

/**
 * Selector en botones cuadrados (`RoundedCornerShape(8.dp)`) para capacidades de disco duro
 * Western Digital Purple (`1TB`, `2TB`, `4TB`, `6TB`, `8TB`).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WdPurpleCapacityGrid(
    selectedCapacity: String,
    onSelectCapacity: (String) -> Unit
) {
    val isLargeFont = LocalDensity.current.fontScale > 1.25f

    if (isLargeFont) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
            verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
        ) {
            CatalogSpecParser.WD_PURPLE_CAPACITIES.forEach { capacity ->
                WdCapacitySquareTile(
                    capacity = capacity,
                    isSelected = selectedCapacity == capacity,
                    onClick = { onSelectCapacity(capacity) },
                    modifier = Modifier.sizeIn(minWidth = 64.dp, minHeight = 64.dp)
                )
            }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
        ) {
            CatalogSpecParser.WD_PURPLE_CAPACITIES.forEach { capacity ->
                WdCapacitySquareTile(
                    capacity = capacity,
                    isSelected = selectedCapacity == capacity,
                    onClick = { onSelectCapacity(capacity) },
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                        .heightIn(min = Dimens.MinTouchTarget)
                )
            }
        }
    }
}

@Composable
private fun WdCapacitySquareTile(
    capacity: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.semantics {
            selected = isSelected
            role = Role.RadioButton
            contentDescription = "Capacidad $capacity"
        },
        shape = RoundedCornerShape(8.dp),
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        contentColor = if (isSelected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline
            }
        )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(Dimens.MicroGap)
        ) {
            Text(
                text = capacity,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun OptionGroupLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface
    )
}

@Composable
private fun SingleChoiceOptionRow(
    options: List<String>,
    selectedOption: String,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
    ) {
        options.forEach { option ->
            SelectableOptionTile(
                label = option,
                isSelected = selectedOption == option,
                enabled = true,
                onClick = { onSelect(option) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SingleChoiceChipGroup(
    options: List<String>,
    selectedOption: String,
    onSelect: (String) -> Unit
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
        verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
    ) {
        options.forEach { option ->
            val isSelected = selectedOption == option
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(option) },
                label = { Text(option) },
                modifier = Modifier.heightIn(min = Dimens.MinTouchTarget),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    }
}

@Composable
private fun SelectableOptionTile(
    label: String,
    isSelected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor = when {
        !enabled -> MaterialTheme.colorScheme.surfaceContainerHighest
        isSelected -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surface
    }
    val contentColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val borderColor = when {
        !enabled -> MaterialTheme.colorScheme.outlineVariant
        isSelected -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outline
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .heightIn(min = Dimens.MinTouchTarget)
            .semantics {
                selected = isSelected
                role = Role.RadioButton
            },
        shape = MaterialTheme.shapes.small,
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(if (isSelected && enabled) 2.dp else 1.dp, borderColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.CardGap, vertical = Dimens.ItemGap),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isSelected && enabled) FontWeight.Bold else FontWeight.Medium,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun DescriptiveRadioOptionCard(
    title: String,
    description: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.MinTouchTarget)
            .semantics {
                selected = isSelected
                role = Role.RadioButton
            },
        shape = MaterialTheme.shapes.medium,
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardGap),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
        ) {
            RadioButton(
                selected = isSelected,
                onClick = null
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
