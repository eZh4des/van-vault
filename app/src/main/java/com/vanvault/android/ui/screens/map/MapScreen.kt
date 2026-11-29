package com.vanvault.android.ui.screens.map

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GpsNotFixed
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RoundaboutRight
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Straight
import androidx.compose.material.icons.filled.TurnLeft
import androidx.compose.material.icons.filled.TurnRight
import androidx.compose.material.icons.filled.TurnSharpLeft
import androidx.compose.material.icons.filled.TurnSharpRight
import androidx.compose.material.icons.filled.TurnSlightLeft
import androidx.compose.material.icons.filled.TurnSlightRight
import androidx.compose.material.icons.filled.UTurnLeft
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WhereToVote
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.vanvault.android.domain.model.GeoPoint
import com.vanvault.android.domain.model.ServiceOrder
import com.vanvault.android.domain.model.ServiceStatus
import com.vanvault.android.domain.navigation.ManeuverDirection
import com.vanvault.android.domain.navigation.NavigationPhase
import com.vanvault.android.domain.navigation.NavigationSnapshot
import com.vanvault.android.ui.components.ConfirmActionDialog
import com.vanvault.android.ui.components.NavItem
import com.vanvault.android.ui.components.OfflineBanner
import com.vanvault.android.ui.components.VanVaultBottomNavBar
import com.vanvault.android.ui.i18n.AppStrings
import com.vanvault.android.ui.i18n.EnglishStrings
import com.vanvault.android.ui.i18n.LocalAppStrings
import com.vanvault.android.ui.theme.Dimens
import com.vanvault.android.ui.theme.onSuccessColor
import com.vanvault.android.ui.theme.onSuccessContainerColor
import com.vanvault.android.ui.theme.onWarningContainerColor
import com.vanvault.android.ui.theme.successColor
import com.vanvault.android.ui.theme.successContainerColor
import com.vanvault.android.ui.theme.warningContainerColor
import com.vanvault.android.ui.util.WhatsAppContactHelper
import com.vanvault.android.ui.util.WhatsAppLaunchResult
import com.vanvault.android.ui.util.rememberIsOnline
import com.vanvault.android.ui.viewmodel.MapUiState
import com.vanvault.android.ui.viewmodel.MapViewModel
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

private const val MAP_ASSET_URL = "file:///android_asset/map.html"
private const val MAP_JS_BRIDGE_NAME = "VanVaultMapBridge"
private const val LARGE_FONT_SCALE_THRESHOLD = 1.35f

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalPermissionsApi::class,
    ExperimentalLayoutApi::class
)
@Composable
fun MapScreen(
    serviceId: String? = null,
    showBottomBar: Boolean = false,
    onNavigate: (NavItem) -> Unit = {},
    onBackClick: () -> Unit = {},
    onOpenPosInvoice: ((String) -> Unit)? = null,
    viewModel: MapViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val isEnglish = strings == EnglishStrings
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val isOnline by rememberIsOnline()
    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val isLargeFont = LocalDensity.current.fontScale >= LARGE_FONT_SCALE_THRESHOLD

    val locationPermissionsState = rememberMultiplePermissionsState(
        permissions = listOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
    )
    val hasLocationPermission = locationPermissionsState.permissions.any { it.status.isGranted }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var mapReadyVersion by remember { mutableIntStateOf(0) }
    var hasPlacedTechMarker by remember(state.activeService?.id, mapReadyVersion) { mutableStateOf(false) }
    var showCompleteConfirmDialog by remember { mutableStateOf(false) }

    LaunchedEffect(serviceId) {
        viewModel.loadService(serviceId)
    }

    LaunchedEffect(hasLocationPermission) {
        if (hasLocationPermission) {
            viewModel.onLocationPermissionGranted()
        }
    }

    LaunchedEffect(state.statusMessage) {
        val message = state.statusMessage
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
            viewModel.onClearMessage()
        }
    }

    // Sincronización reactiva Compose -> LeafletJS WebView (vía Fachada LeafletMapBridge)
    LaunchedEffect(state.isMapReady, mapReadyVersion, isDarkTheme, webViewRef) {
        if (state.isMapReady) {
            webViewRef?.evaluateJavascript(LeafletMapBridge.setDarkMode(isDarkTheme), null)
        }
    }

    LaunchedEffect(state.isMapReady, mapReadyVersion, state.selectedTileLayer, webViewRef) {
        if (state.isMapReady) {
            webViewRef?.evaluateJavascript(
                LeafletMapBridge.setTileLayer(state.selectedTileLayer),
                null
            )
        }
    }

    LaunchedEffect(state.isMapReady, mapReadyVersion, state.followTechnician, webViewRef) {
        if (state.isMapReady) {
            webViewRef?.evaluateJavascript(
                LeafletMapBridge.setFollowMode(state.followTechnician),
                null
            )
        }
    }

    LaunchedEffect(
        state.isMapReady,
        mapReadyVersion,
        state.clientLocation,
        state.activeService?.clientName,
        webViewRef
    ) {
        val clientLoc = state.clientLocation
        if (state.isMapReady && clientLoc != null) {
            val label = state.activeService?.clientName?.ifBlank { strings.roleClient }
                ?: strings.roleClient
            webViewRef?.evaluateJavascript(
                LeafletMapBridge.setClientMarker(clientLoc, label),
                null
            )
        }
    }

    LaunchedEffect(
        state.isMapReady,
        mapReadyVersion,
        state.technicianLocation,
        state.activeService?.technicianName,
        webViewRef
    ) {
        val techLoc = state.technicianLocation
        if (state.isMapReady && techLoc != null) {
            if (!hasPlacedTechMarker) {
                val label = state.activeService?.technicianName?.ifBlank { strings.roleTechnician }
                    ?: strings.roleTechnician
                webViewRef?.evaluateJavascript(
                    LeafletMapBridge.setTechnicianMarker(techLoc, label),
                    null
                )
                hasPlacedTechMarker = true
            } else {
                webViewRef?.evaluateJavascript(
                    LeafletMapBridge.updateTechnicianPosition(techLoc, state.followTechnician),
                    null
                )
            }
        }
    }

    // CRITICAL FIX: Keyed strictly on routeDrawVersion (NEVER on technicianLocation) so live GPS ticks never reset zoom!
    LaunchedEffect(state.isMapReady, mapReadyVersion, state.routeDrawVersion, webViewRef) {
        if (!state.isMapReady) return@LaunchedEffect
        val route = state.activeRoute
        if (route != null) {
            webViewRef?.evaluateJavascript(
                LeafletMapBridge.drawHybridRoute(
                    route = route,
                    shouldFitBounds = state.shouldFitBoundsOnNextDraw
                ),
                null
            )
        } else {
            webViewRef?.evaluateJavascript(LeafletMapBridge.clearRoute(), null)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.let { wv ->
                wv.removeJavascriptInterface(MAP_JS_BRIDGE_NAME)
                wv.stopLoading()
                wv.destroy()
            }
            webViewRef = null
        }
    }

    val traceInAppRoute: () -> Unit = {
        viewModel.onRequestInAppRoute()
        if (state.isMapReady) {
            webViewRef?.evaluateJavascript(LeafletMapBridge.fitRouteBounds(), null)
        }
    }

    val copyAddressToClipboard: (String) -> Unit = { address ->
        if (address.isNotBlank()) {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText(strings.destinationAddress, address))
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    if (isEnglish) "Address copied to clipboard"
                    else "Dirección copiada al portapapeles"
                )
            }
        }
    }

    ConfirmActionDialog(
        showDialog = showCompleteConfirmDialog,
        title = if (isEnglish) "Complete service job?" else "¿Completar trabajo?",
        message = if (isEnglish) {
            "This will mark the service order as completed and notify the client."
        } else {
            "Esta acción marcará la orden de servicio como completada y cerrará el seguimiento."
        },
        confirmLabel = strings.completeJobButton,
        dismissLabel = strings.cancel,
        icon = Icons.Filled.CheckCircle,
        itemName = state.activeService?.fullAddress?.takeIf { it.isNotBlank() },
        isDestructive = false,
        onConfirm = {
            val activeId = state.activeService?.id
            if (onOpenPosInvoice != null && !activeId.isNullOrBlank()) {
                showCompleteConfirmDialog = false
                onOpenPosInvoice(activeId)
            } else {
                viewModel.onCompleteJob()
            }
        },
        onDismiss = { showCompleteConfirmDialog = false }
    )

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = strings.mapTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    if (!showBottomBar) {
                        IconButton(
                            onClick = onBackClick,
                            modifier = Modifier.size(Dimens.MinTouchTarget)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = strings.back
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            hasPlacedTechMarker = false
                            webViewRef?.reload()
                            viewModel.onRequestInAppRoute()
                        },
                        modifier = Modifier.size(Dimens.MinTouchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = strings.retry
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                    actionIconContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        bottomBar = {
            if (showBottomBar) {
                VanVaultBottomNavBar(
                    currentRoute = NavItem.MAP,
                    onNavigate = onNavigate,
                    userRole = state.currentRole
                )
            }
        }
    ) { innerPadding ->
        val bodyScrollModifier = if (isLargeFont) {
            Modifier.verticalScroll(rememberScrollState())
        } else {
            Modifier
        }

        val showManeuverBanner = state.navigationSnapshot.currentManeuver != null &&
            (state.isTrackingLive ||
                state.activeService?.status == ServiceStatus.IN_TRANSIT ||
                state.navigationSnapshot.isUnmappedZone)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .then(bodyScrollModifier)
        ) {
            // 1. High-contrast destination address banner ABOVE the WebView (address + neighborhood)
            DestinationAddressTopBanner(
                order = state.activeService,
                clientLocation = state.clientLocation,
                distanceKm = state.routeDistanceKm,
                durationMin = state.routeDurationMin,
                isUnmappedZone = state.navigationSnapshot.isUnmappedZone && !showManeuverBanner,
                strings = strings,
                isEnglish = isEnglish,
                onCopyAddress = copyAddressToClipboard,
                onTraceInAppRoute = traceInAppRoute,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = Dimens.HorizontalPadding,
                        vertical = Dimens.ItemGap
                    )
            )

            // 2. Offline & Map Error banners
            OfflineBanner(
                isOnline = isOnline,
                modifier = Modifier.padding(
                    horizontal = Dimens.HorizontalPadding,
                    vertical = Dimens.MicroGap
                ),
                onRetry = {
                    hasPlacedTechMarker = false
                    webViewRef?.reload()
                    viewModel.onRequestInAppRoute()
                }
            )

            if (state.mapError != null && isOnline) {
                MapErrorBanner(
                    message = state.mapError.orEmpty(),
                    retryLabel = strings.retry,
                    onRetry = {
                        hasPlacedTechMarker = false
                        webViewRef?.reload()
                        viewModel.onRequestInAppRoute()
                    },
                    modifier = Modifier.padding(
                        horizontal = Dimens.HorizontalPadding,
                        vertical = Dimens.MicroGap
                    )
                )
            }

            // 3. Non-blocking location permission card
            if (!hasLocationPermission) {
                LocationPermissionBanner(
                    message = strings.locationPermissionNeeded,
                    buttonLabel = strings.grantLocationPermission,
                    onRequestPermission = {
                        locationPermissionsState.launchMultiplePermissionRequest()
                    },
                    modifier = Modifier.padding(
                        horizontal = Dimens.HorizontalPadding,
                        vertical = Dimens.MicroGap
                    )
                )
            }

            // 4. Indeterminate progress bar while map, geocoding or route is loading
            if (state.isLoading || !state.isMapReady || state.isCalculatingRoute || state.isGeocodingAddress) {
                val progressLabel = when {
                    state.isCalculatingRoute -> strings.calculatingRoute
                    state.isGeocodingAddress -> if (isEnglish) "Locating address..." else "Ubicando dirección..."
                    else -> strings.loading
                }
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = progressLabel },
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }

            // 5. Interactive Local LeafletJS WebView Map Container + Floating Navigation Overlays
            val mapBoxModifier = if (isLargeFont) {
                Modifier
                    .fillMaxWidth()
                    .height(340.dp)
            } else {
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .heightIn(min = 240.dp)
            }

            Box(modifier = mapBoxModifier) {
                LeafletMapWebView(
                    modifier = Modifier.fillMaxSize(),
                    onWebViewReady = { webViewRef = it },
                    onMapReady = {
                        mapReadyVersion += 1
                        viewModel.onMapReady()
                    },
                    onMapError = { msg -> viewModel.onMapError(msg) },
                    onUserMapDrag = { viewModel.onUserMapDragged() },
                    onTileLayerChanged = { jsKey -> viewModel.onTileLayerSyncedFromJs(jsKey) }
                )

                // Top Overlay Column: Turn-by-Turn Visual Banner + Top-End Tile Layer Switcher
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(Dimens.CardGap),
                    verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                    horizontalAlignment = Alignment.End
                ) {
                    if (showManeuverBanner) {
                        NavigationManeuverBanner(
                            snapshot = state.navigationSnapshot,
                            isEnglish = isEnglish,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (state.isCalculatingRoute && state.isMapReady && !showManeuverBanner) {
                            CalculatingRouteBadge(
                                label = strings.calculatingRoute
                            )
                        }

                        if (state.isMapReady) {
                            TileLayerSwitcherPill(
                                selectedLayer = state.selectedTileLayer,
                                isEnglish = isEnglish,
                                isLargeFont = isLargeFont,
                                onSelectLayer = { layer -> viewModel.onSelectTileLayer(layer) }
                            )
                        }
                    }
                }

                // Bottom-End Stacked Accessible 48dp Controls: Fit Full Route + Center On Me
                val activeOrder = state.activeService
                val showTechMapActions = state.isTechnicianOrAdmin &&
                    activeOrder != null &&
                    activeOrder.status != ServiceStatus.COMPLETED &&
                    activeOrder.status != ServiceStatus.CANCELLED

                val recenterTarget = state.technicianLocation ?: state.clientLocation
                if (state.isMapReady && recenterTarget != null) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(
                                end = Dimens.CardGap,
                                bottom = if (showTechMapActions) 86.dp else 28.dp
                            ),
                        verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                        horizontalAlignment = Alignment.End
                    ) {
                        if (state.activeRoute != null ||
                            (state.technicianLocation != null && state.clientLocation != null)
                        ) {
                            FilledTonalIconButton(
                                onClick = {
                                    webViewRef?.evaluateJavascript(
                                        LeafletMapBridge.fitRouteBounds(),
                                        null
                                    )
                                },
                                modifier = Modifier.size(Dimens.MinTouchTarget),
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ZoomOutMap,
                                    contentDescription = if (isEnglish) "Fit full route" else "Ver ruta completa"
                                )
                            }
                        }

                        FilledTonalIconButton(
                            onClick = {
                                viewModel.onRecenterAndFollow()
                                webViewRef?.evaluateJavascript(
                                    LeafletMapBridge.centerOn(recenterTarget, zoom = 16),
                                    null
                                )
                            },
                            modifier = Modifier.size(Dimens.MinTouchTarget),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = if (state.followTechnician) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                contentColor = if (state.followTechnician) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MyLocation,
                                contentDescription = if (isEnglish) "Center on me" else "Centrar en mí"
                            )
                        }
                    }
                }

                // Bottom-Center Technician Quick Actions Overlay: WhatsApp Contact + Arrival Notification
                if (showTechMapActions && activeOrder != null) {
                    TechnicianMapBottomOverlay(
                        state = state,
                        strings = strings,
                        isEnglish = isEnglish,
                        onContactClient = {
                            val result = WhatsAppContactHelper.openWhatsAppChat(
                                context = context,
                                rawPhone = activeOrder.clientPhone,
                                clientName = activeOrder.clientName,
                                technicianName = state.currentDisplayName.ifBlank { activeOrder.technicianName },
                                address = activeOrder.fullAddress,
                                isEnglish = isEnglish
                            )
                            when (result) {
                                WhatsAppLaunchResult.OPENED -> Unit
                                WhatsAppLaunchResult.INVALID_PHONE -> {
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(strings.clientPhoneMissingToast)
                                    }
                                }
                                WhatsAppLaunchResult.NO_APP_AVAILABLE -> {
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(strings.whatsappUnavailableToast)
                                    }
                                }
                            }
                        },
                        onNotifyClientArrival = {
                            viewModel.onNotifyClientArrival(strings.clientNotifiedToast)
                        },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 10.dp, bottom = 18.dp)
                    )
                }
            }

            // 6. Role-aware Bottom Action Panel (100% In-App Navigation)
            MapBottomActionPanel(
                state = state,
                strings = strings,
                isEnglish = isEnglish,
                isLargeFont = isLargeFont,
                showBackAction = !showBottomBar,
                onStartOnTheWay = { viewModel.onStartOnTheWay() },
                onRequestCompleteJob = { showCompleteConfirmDialog = true },
                onToggleFollow = { viewModel.onToggleFollow() },
                onTraceInAppRoute = traceInAppRoute,
                onBackClick = onBackClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = Dimens.HorizontalPadding,
                        vertical = Dimens.CardGap
                    )
            )
        }
    }
}

@Composable
private fun NavigationManeuverBanner(
    snapshot: NavigationSnapshot,
    isEnglish: Boolean,
    modifier: Modifier = Modifier
) {
    val maneuver = snapshot.currentManeuver ?: return
    val instruction = (if (isEnglish) maneuver.instructionEn else maneuver.instructionEs)
        .ifBlank { if (isEnglish) "Continue toward destination" else "Continúa hacia el destino" }
    val distanceText = formatManeuverDistance(
        snapshot.distanceToNextManeuverMeters ?: maneuver.distanceMeters
    )
    val showStreetSubtitle = maneuver.streetName.isNotBlank() &&
        !instruction.contains(maneuver.streetName, ignoreCase = true)

    val isUnmappedDirect = snapshot.phase == NavigationPhase.UNMAPPED_DIRECT
    val isArrived = snapshot.phase == NavigationPhase.ARRIVED

    val badgeContainerColor = when {
        isArrived -> MaterialTheme.successContainerColor
        isUnmappedDirect -> MaterialTheme.warningContainerColor
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val badgeContentColor = when {
        isArrived -> MaterialTheme.onSuccessContainerColor
        isUnmappedDirect -> MaterialTheme.onWarningContainerColor
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    val borderColor = when {
        isArrived -> MaterialTheme.successColor.copy(alpha = 0.55f)
        isUnmappedDirect -> MaterialTheme.onWarningContainerColor.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    }

    Surface(
        modifier = modifier.semantics(mergeDescendants = true) {
            liveRegion = LiveRegionMode.Polite
        },
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.96f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.5.dp, borderColor),
        tonalElevation = 6.dp,
        shadowElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.CardGap, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = badgeContainerColor,
                    contentColor = badgeContentColor,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = maneuverIconFor(maneuver.direction),
                            contentDescription = null,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                    ) {
                        if (distanceText.isNotBlank()) {
                            Text(
                                text = distanceText,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        if (snapshot.phase == NavigationPhase.REROUTING) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(12.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = if (isEnglish) "Rerouting..." else "Recalculando...",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = instruction,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (showStreetSubtitle) {
                        Text(
                            text = maneuver.streetName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (snapshot.isUnmappedZone) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.warningContainerColor,
                    contentColor = MaterialTheme.onWarningContainerColor,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (isEnglish) {
                                "Unmapped zone · Exact client pin"
                            } else {
                                "Zona sin vía cartografiada · Marcador exacto del cliente"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TileLayerSwitcherPill(
    selectedLayer: MapTileLayer,
    isEnglish: Boolean,
    isLargeFont: Boolean,
    onSelectLayer: (MapTileLayer) -> Unit,
    modifier: Modifier = Modifier
) {
    if (isLargeFont) {
        val nextLayer = if (selectedLayer == MapTileLayer.TRANSPORT) {
            MapTileLayer.OSM_STANDARD
        } else {
            MapTileLayer.TRANSPORT
        }
        Surface(
            modifier = modifier
                .heightIn(min = Dimens.MinTouchTarget)
                .clip(CircleShape)
                .clickable(
                    role = Role.Button,
                    onClickLabel = if (isEnglish) {
                        "Switch map layer to ${nextLayer.label(true)}"
                    } else {
                        "Cambiar capa del mapa a ${nextLayer.label(false)}"
                    }
                ) { onSelectLayer(nextLayer) },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 4.dp,
            shadowElevation = 4.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Layers,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = selectedLayer.label(isEnglish),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        return
    }

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 4.dp,
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Layers,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(start = 8.dp, end = 2.dp)
                    .size(16.dp)
            )
            MapTileLayer.entries.forEach { layer ->
                val isSelected = layer == selectedLayer
                Surface(
                    shape = CircleShape,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        Color.Transparent
                    },
                    contentColor = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier
                        .heightIn(min = Dimens.MinTouchTarget)
                        .widthIn(min = Dimens.MinTouchTarget)
                        .clip(CircleShape)
                        .semantics { selected = isSelected }
                        .clickable(role = Role.Tab) { onSelectLayer(layer) }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Text(
                            text = layer.label(isEnglish),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CalculatingRouteBadge(
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.semantics(mergeDescendants = true) {
            liveRegion = LiveRegionMode.Polite
        },
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 4.dp,
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = Dimens.CardGap,
                vertical = Dimens.ItemGap
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DestinationAddressTopBanner(
    order: ServiceOrder?,
    clientLocation: GeoPoint?,
    distanceKm: Double?,
    durationMin: Int?,
    isUnmappedZone: Boolean,
    strings: AppStrings,
    isEnglish: Boolean,
    onCopyAddress: (String) -> Unit,
    onTraceInAppRoute: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fullAddress = order?.fullAddress.orEmpty()
    val addressText = fullAddress.takeIf { it.isNotBlank() }
        ?: if (isEnglish) "Address pending confirmation" else "Dirección pendiente por confirmar"

    OutlinedCard(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
        ),
        elevation = CardDefaults.outlinedCardElevation(defaultElevation = 2.dp)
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
                    horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                    modifier = Modifier.semantics(mergeDescendants = true) {}
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(Dimens.AvatarMedium)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = null,
                                modifier = Modifier.size(Dimens.IconSize)
                            )
                        }
                    }

                    Text(
                        text = strings.destinationAddress,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { onCopyAddress(fullAddress) },
                        enabled = fullAddress.isNotBlank(),
                        modifier = Modifier.size(Dimens.MinTouchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = if (isEnglish) "Copy address" else "Copiar dirección",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    FilledTonalIconButton(
                        onClick = onTraceInAppRoute,
                        enabled = fullAddress.isNotBlank() || clientLocation != null,
                        modifier = Modifier.size(Dimens.MinTouchTarget),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Route,
                            contentDescription = strings.openInMaps
                        )
                    }
                }
            }

            // Full-width high-contrast textual destination address (address + neighborhood)
            Text(
                text = addressText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth()
            )

            // Client name + Distance/ETA + Service status + Unmapped zone metadata (FlowRow for 200% font reflow)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
            ) {
                if (!order?.clientName.isNullOrBlank()) {
                    MetadataChip(
                        icon = Icons.Filled.Person,
                        text = order?.clientName.orEmpty(),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (distanceKm != null || durationMin != null) {
                    val metricText = buildString {
                        if (distanceKm != null) {
                            append(String.format(Locale.US, "%.1f km", distanceKm))
                        }
                        if (distanceKm != null && durationMin != null) {
                            append(" · ")
                        }
                        if (durationMin != null) {
                            append("$durationMin min")
                        }
                    }
                    MetadataChip(
                        icon = Icons.Filled.Route,
                        text = metricText,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }

                if (order != null) {
                    ServiceStatusBadge(
                        status = order.status,
                        strings = strings,
                        isEnglish = isEnglish
                    )
                }

                if (isUnmappedZone) {
                    MetadataChip(
                        icon = Icons.Filled.Warning,
                        text = if (isEnglish) {
                            "Unmapped zone · Exact client pin"
                        } else {
                            "Zona sin vía cartografiada · Marcador exacto del cliente"
                        },
                        containerColor = MaterialTheme.warningContainerColor,
                        contentColor = MaterialTheme.onWarningContainerColor
                    )
                }
            }
        }
    }
}

@Composable
private fun LocationPermissionBanner(
    message: String,
    buttonLabel: String,
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardGap),
            verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                modifier = Modifier.semantics(mergeDescendants = true) {}
            ) {
                Icon(
                    imageVector = Icons.Filled.LocationOff,
                    contentDescription = null,
                    modifier = Modifier.size(Dimens.IconSize)
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
            }
            FilledTonalButton(
                onClick = onRequestPermission,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Dimens.MinTouchTarget)
            ) {
                Text(
                    text = buttonLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun MapErrorBanner(
    message: String,
    retryLabel: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                liveRegion = LiveRegionMode.Polite
            },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.CardGap, vertical = Dimens.ItemGap),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                modifier = Modifier.size(Dimens.IconSize)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onRetry,
                modifier = Modifier.heightIn(min = Dimens.MinTouchTarget)
            ) {
                Text(
                    text = retryLabel,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun TechnicianMapBottomOverlay(
    state: MapUiState,
    strings: AppStrings,
    isEnglish: Boolean,
    onContactClient: () -> Unit,
    onNotifyClientArrival: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pillShape = RoundedCornerShape(14.dp)
    val pillPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
    val whatsappGreen = Color(0xFF15803D)

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Bottom-Left: Contactar con el cliente (WhatsApp directo)
        Button(
            onClick = onContactClient,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = Dimens.MinTouchTarget)
                .semantics {
                    if (!state.hasValidClientPhone) {
                        stateDescription = strings.clientPhoneMissingToast
                    }
                },
            shape = pillShape,
            contentPadding = pillPadding,
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
            border = if (state.hasValidClientPhone) {
                null
            } else {
                BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = if (state.hasValidClientPhone) {
                    whatsappGreen
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
                contentColor = if (state.hasValidClientPhone) {
                    Color.White
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Chat,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = strings.contactClientButton,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
        }

        // Bottom-Right: Notificar al cliente (3 estados: Notificado / Activo / En espera de inicio de ruta)
        when {
            state.isClientNotified -> {
                Button(
                    onClick = {},
                    enabled = false,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = Dimens.MinTouchTarget)
                        .semantics {
                            liveRegion = LiveRegionMode.Polite
                            stateDescription = strings.clientNotifiedLabel
                        },
                    shape = pillShape,
                    contentPadding = pillPadding,
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = 4.dp,
                        disabledElevation = 2.dp
                    ),
                    border = BorderStroke(1.5.dp, MaterialTheme.successColor),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.successContainerColor,
                        contentColor = MaterialTheme.onSuccessContainerColor,
                        disabledContainerColor = MaterialTheme.successContainerColor,
                        disabledContentColor = MaterialTheme.onSuccessContainerColor
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = strings.clientNotifiedLabel,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            state.canNotifyClient || state.isNotifyingClient -> {
                Button(
                    onClick = onNotifyClientArrival,
                    enabled = state.canNotifyClient,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = Dimens.MinTouchTarget),
                    shape = pillShape,
                    contentPadding = pillPadding,
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = 4.dp,
                        disabledElevation = 4.dp
                    ),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                        disabledContentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    if (state.isNotifyingClient) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = strings.notifyClientButton,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            else -> {
                Button(
                    onClick = {},
                    enabled = false,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = Dimens.MinTouchTarget)
                        .semantics {
                            stateDescription = if (isEnglish) {
                                "Available after starting On the way"
                            } else {
                                "Disponible al iniciar En camino"
                            }
                        },
                    shape = pillShape,
                    contentPadding = pillPadding,
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = 4.dp,
                        disabledElevation = 2.dp
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.94f),
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = strings.notifyClientButton,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MapBottomActionPanel(
    state: MapUiState,
    strings: AppStrings,
    isEnglish: Boolean,
    isLargeFont: Boolean,
    showBackAction: Boolean,
    onStartOnTheWay: () -> Unit,
    onRequestCompleteJob: () -> Unit,
    onToggleFollow: () -> Unit,
    onTraceInAppRoute: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val order = state.activeService
    val status = order?.status ?: ServiceStatus.PENDING

    ElevatedCard(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
        ) {
            if (state.isTechnicianOrAdmin) {
                // Technician / Admin Action Panel
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                    verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                ) {
                    if (state.isTrackingLive || status == ServiceStatus.IN_TRANSIT) {
                        MetadataChip(
                            icon = Icons.Filled.GpsFixed,
                            text = strings.trackingActive,
                            containerColor = MaterialTheme.successContainerColor,
                            contentColor = MaterialTheme.onSuccessContainerColor
                        )
                    } else {
                        ServiceStatusBadge(
                            status = status,
                            strings = strings,
                            isEnglish = isEnglish
                        )
                    }
                }

                if (!order?.problemDescription.isNullOrBlank()) {
                    Text(
                        text = order?.problemDescription.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                    verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                ) {
                    val primaryBtnModifier = if (isLargeFont) {
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = Dimens.MinTouchTarget)
                    } else {
                        Modifier
                            .weight(1f, fill = true)
                            .heightIn(min = Dimens.MinTouchTarget)
                    }
                    val secondaryBtnModifier = if (isLargeFont) {
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = Dimens.MinTouchTarget)
                    } else {
                        Modifier.heightIn(min = Dimens.MinTouchTarget)
                    }

                    when {
                        status == ServiceStatus.COMPLETED || status == ServiceStatus.CANCELLED -> {
                            if (showBackAction) {
                                OutlinedButton(
                                    onClick = onBackClick,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = Dimens.MinTouchTarget)
                                ) {
                                    Text(
                                        text = strings.back,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }

                        status == ServiceStatus.ARRIVED -> {
                            Button(
                                onClick = onRequestCompleteJob,
                                modifier = primaryBtnModifier,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.successColor,
                                    contentColor = MaterialTheme.onSuccessColor
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(Dimens.ItemGap))
                                Text(
                                    text = strings.completeJobButton,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            OutlinedButton(
                                onClick = onTraceInAppRoute,
                                modifier = secondaryBtnModifier
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Route,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(Dimens.MicroGap))
                                Text(
                                    text = if (isEnglish) "Trace route" else "Trazar ruta",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }

                        state.isTrackingLive || status == ServiceStatus.IN_TRANSIT -> {
                            val followSemantics = Modifier.semantics {
                                stateDescription = if (state.followTechnician) {
                                    if (isEnglish) "Following active" else "Seguimiento activado"
                                } else {
                                    if (isEnglish) "Following paused" else "Seguimiento pausado"
                                }
                            }

                            if (state.followTechnician) {
                                FilledTonalButton(
                                    onClick = onToggleFollow,
                                    modifier = primaryBtnModifier.then(followSemantics)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.GpsFixed,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(Dimens.ItemGap))
                                    Text(
                                        text = if (isEnglish) "Follow" else "Seguir",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            } else {
                                OutlinedButton(
                                    onClick = onToggleFollow,
                                    modifier = primaryBtnModifier.then(followSemantics)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.GpsNotFixed,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(Dimens.ItemGap))
                                    Text(
                                        text = if (isEnglish) "Follow" else "Seguir",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = onTraceInAppRoute,
                                modifier = secondaryBtnModifier
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Route,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(Dimens.MicroGap))
                                Text(
                                    text = if (isEnglish) "Trace route" else "Trazar ruta",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }

                        else -> {
                            Button(
                                onClick = onStartOnTheWay,
                                modifier = primaryBtnModifier
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DirectionsCar,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(Dimens.ItemGap))
                                Text(
                                    text = strings.onTheWayButton,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            OutlinedButton(
                                onClick = onTraceInAppRoute,
                                modifier = secondaryBtnModifier
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Route,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(Dimens.MicroGap))
                                Text(
                                    text = if (isEnglish) "Trace route" else "Trazar ruta",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            } else {
                // Client Live Tracking Panel
                if (order?.status == ServiceStatus.ARRIVED) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) {
                                liveRegion = LiveRegionMode.Polite
                            },
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.successContainerColor,
                        contentColor = MaterialTheme.onSuccessContainerColor,
                        border = BorderStroke(1.5.dp, MaterialTheme.successColor)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = Dimens.CardGap, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = strings.clientArrivalBannerTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = strings.clientArrivalBannerDesc,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }

                val technicianName = order?.technicianName?.takeIf { it.isNotBlank() }
                    ?: if (isEnglish) "Pending assignment" else "Por asignar"

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                ) {
                    Column(
                        modifier = Modifier.semantics(mergeDescendants = true) {},
                        verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                    ) {
                        Text(
                            text = strings.assignedTechnicianLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = technicianName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    ServiceStatusBadge(
                        status = status,
                        strings = strings,
                        isEnglish = isEnglish
                    )
                }

                val followStateText = if (state.followTechnician) {
                    if (isEnglish) "Following active" else "Seguimiento activado"
                } else {
                    if (isEnglish) "Following inactive" else "Seguimiento desactivado"
                }

                if (state.followTechnician) {
                    FilledTonalButton(
                        onClick = onToggleFollow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Dimens.MinTouchTarget)
                            .semantics { stateDescription = followStateText }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GpsFixed,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(Dimens.ItemGap))
                        Text(
                            text = "${strings.trackTechnician} · ${if (isEnglish) "Active" else "Activo"}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else {
                    OutlinedButton(
                        onClick = onToggleFollow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Dimens.MinTouchTarget)
                            .semantics { stateDescription = followStateText }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GpsNotFixed,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(Dimens.ItemGap))
                        Text(
                            text = strings.trackTechnician,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ServiceStatusBadge(
    status: ServiceStatus,
    strings: AppStrings,
    isEnglish: Boolean
) {
    val icon: ImageVector
    val label: String
    val containerColor: Color
    val contentColor: Color

    when (status) {
        ServiceStatus.IN_TRANSIT -> {
            icon = Icons.Filled.DirectionsCar
            label = strings.notifTechOnWayTitle
            containerColor = MaterialTheme.colorScheme.primaryContainer
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        }

        ServiceStatus.ARRIVED -> {
            icon = Icons.Filled.WhereToVote
            label = strings.notifTechArrivedTitle
            containerColor = MaterialTheme.successContainerColor
            contentColor = MaterialTheme.onSuccessContainerColor
        }

        ServiceStatus.COMPLETED -> {
            icon = Icons.Filled.CheckCircle
            label = if (isEnglish) "Completed" else "Completado"
            containerColor = MaterialTheme.successContainerColor
            contentColor = MaterialTheme.onSuccessContainerColor
        }

        ServiceStatus.CANCELLED -> {
            icon = Icons.Filled.Cancel
            label = if (isEnglish) "Cancelled" else "Cancelado"
            containerColor = MaterialTheme.colorScheme.errorContainer
            contentColor = MaterialTheme.colorScheme.onErrorContainer
        }

        ServiceStatus.ACCEPTED -> {
            icon = Icons.Filled.Schedule
            label = if (isEnglish) "Accepted" else "Aceptado"
            containerColor = MaterialTheme.colorScheme.secondaryContainer
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
        }

        ServiceStatus.PENDING -> {
            icon = Icons.Filled.Schedule
            label = if (isEnglish) "Pending" else "Pendiente"
            containerColor = MaterialTheme.warningContainerColor
            contentColor = MaterialTheme.onWarningContainerColor
        }

        ServiceStatus.PENDING_QUOTE -> {
            icon = Icons.Filled.Schedule
            label = if (isEnglish) "Pending quote" else "Por cotizar"
            containerColor = MaterialTheme.warningContainerColor
            contentColor = MaterialTheme.onWarningContainerColor
        }

        ServiceStatus.QUOTED -> {
            icon = Icons.Filled.Schedule
            label = if (isEnglish) "Quoted" else "Cotizado"
            containerColor = MaterialTheme.colorScheme.tertiaryContainer
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
        }
    }

    MetadataChip(
        icon = icon,
        text = label,
        containerColor = containerColor,
        contentColor = contentColor
    )
}

@Composable
private fun MetadataChip(
    icon: ImageVector,
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        contentColor = contentColor,
        modifier = Modifier.semantics(mergeDescendants = true) {}
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = Dimens.CardGap,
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
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private fun maneuverIconFor(direction: ManeuverDirection): ImageVector = when (direction) {
    ManeuverDirection.START -> Icons.Filled.Navigation
    ManeuverDirection.STRAIGHT -> Icons.Filled.Straight
    ManeuverDirection.SLIGHT_LEFT -> Icons.Filled.TurnSlightLeft
    ManeuverDirection.LEFT -> Icons.Filled.TurnLeft
    ManeuverDirection.SHARP_LEFT -> Icons.Filled.TurnSharpLeft
    ManeuverDirection.SLIGHT_RIGHT -> Icons.Filled.TurnSlightRight
    ManeuverDirection.RIGHT -> Icons.Filled.TurnRight
    ManeuverDirection.SHARP_RIGHT -> Icons.Filled.TurnSharpRight
    ManeuverDirection.UTURN -> Icons.Filled.UTurnLeft
    ManeuverDirection.ROUNDABOUT -> Icons.Filled.RoundaboutRight
    ManeuverDirection.ARRIVE -> Icons.Filled.Flag
}

private fun formatManeuverDistance(distanceMeters: Double?): String {
    if (distanceMeters == null || !distanceMeters.isFinite() || distanceMeters < 0.0) return ""
    return if (distanceMeters < 1000.0) {
        val meters = if (distanceMeters < 50.0) {
            distanceMeters.roundToInt().coerceAtLeast(0)
        } else {
            ((distanceMeters / 10.0).roundToInt() * 10)
        }
        "$meters m"
    } else {
        String.format(Locale.US, "%.1f km", distanceMeters / 1000.0)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun LeafletMapWebView(
    modifier: Modifier = Modifier,
    onWebViewReady: (WebView) -> Unit,
    onMapReady: () -> Unit,
    onMapError: (String) -> Unit,
    onUserMapDrag: () -> Unit,
    onTileLayerChanged: (String) -> Unit
) {
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val currentOnMapReady by rememberUpdatedState(onMapReady)
    val currentOnMapError by rememberUpdatedState(onMapError)
    val currentOnUserMapDrag by rememberUpdatedState(onUserMapDrag)
    val currentOnTileLayerChanged by rememberUpdatedState(onTileLayerChanged)

    val bridge = remember(mainHandler) {
        VanVaultMapJsBridge(
            mainHandler = mainHandler,
            onReady = { currentOnMapReady() },
            onError = { currentOnMapError(it) },
            onUserDrag = { currentOnUserMapDrag() },
            onTileLayer = { currentOnTileLayerChanged(it) }
        )
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    allowFileAccess = true
                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    builtInZoomControls = false
                    displayZoomControls = false
                }
                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        super.onReceivedError(view, request, error)
                        if (request?.isForMainFrame == true) {
                            val description = error?.description?.toString().orEmpty()
                            mainHandler.post {
                                currentOnMapError(
                                    description.ifBlank { "Error al cargar el mapa." }
                                )
                            }
                        }
                    }
                }
                addJavascriptInterface(bridge, MAP_JS_BRIDGE_NAME)
                loadUrl(MAP_ASSET_URL)
                onWebViewReady(this)
            }
        }
    )
}

private class VanVaultMapJsBridge(
    private val mainHandler: Handler,
    private val onReady: () -> Unit,
    private val onError: (String) -> Unit,
    private val onUserDrag: () -> Unit,
    private val onTileLayer: (String) -> Unit
) {
    @JavascriptInterface
    fun onMapReady() {
        mainHandler.post { onReady() }
    }

    @JavascriptInterface
    fun onMapError(message: String?) {
        mainHandler.post { onError(message.orEmpty()) }
    }

    @JavascriptInterface
    fun onUserMapDrag() {
        mainHandler.post { onUserDrag() }
    }

    @JavascriptInterface
    fun onTileLayerChanged(layerKey: String?) {
        mainHandler.post { onTileLayer(layerKey.orEmpty()) }
    }
}
