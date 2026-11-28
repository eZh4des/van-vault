package com.vanvault.android.ui.screens.map

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GpsNotFixed
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WhereToVote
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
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
import com.vanvault.android.domain.model.UserRole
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
import com.vanvault.android.ui.util.rememberIsOnline
import com.vanvault.android.ui.viewmodel.MapUiState
import com.vanvault.android.ui.viewmodel.MapViewModel
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Locale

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

    // Sincronización reactiva Compose -> LeafletJS WebView
    LaunchedEffect(state.isMapReady, mapReadyVersion, isDarkTheme, webViewRef) {
        if (state.isMapReady) {
            webViewRef?.evaluateJavascript("window.setDarkMode($isDarkTheme);", null)
        }
    }

    LaunchedEffect(state.isMapReady, mapReadyVersion, state.followTechnician, webViewRef) {
        if (state.isMapReady) {
            webViewRef?.evaluateJavascript("window.setFollowMode(${state.followTechnician});", null)
        }
    }

    LaunchedEffect(state.isMapReady, mapReadyVersion, state.clientLocation, state.activeService?.clientName, webViewRef) {
        val clientLoc = state.clientLocation
        if (state.isMapReady && clientLoc != null) {
            val label = JSONObject.quote(
                state.activeService?.clientName?.ifBlank { strings.roleClient } ?: strings.roleClient
            )
            webViewRef?.evaluateJavascript(
                String.format(
                    Locale.US,
                    "window.setClientMarker(%.6f, %.6f, %s);",
                    clientLoc.lat,
                    clientLoc.lng,
                    label
                ),
                null
            )
        }
    }

    LaunchedEffect(state.isMapReady, mapReadyVersion, state.technicianLocation, state.activeService?.technicianName, webViewRef) {
        val techLoc = state.technicianLocation
        if (state.isMapReady && techLoc != null) {
            if (!hasPlacedTechMarker) {
                val label = JSONObject.quote(
                    state.activeService?.technicianName?.ifBlank { strings.roleTechnician }
                        ?: strings.roleTechnician
                )
                webViewRef?.evaluateJavascript(
                    String.format(
                        Locale.US,
                        "window.setTechnicianMarker(%.6f, %.6f, %s);",
                        techLoc.lat,
                        techLoc.lng,
                        label
                    ),
                    null
                )
                hasPlacedTechMarker = true
            } else {
                webViewRef?.evaluateJavascript(
                    String.format(
                        Locale.US,
                        "window.updateTechnicianPosition(%.6f, %.6f, %s);",
                        techLoc.lat,
                        techLoc.lng,
                        state.followTechnician
                    ),
                    null
                )
            }
        }
    }

    LaunchedEffect(
        state.isMapReady,
        mapReadyVersion,
        state.routeGeoJsonCoords,
        state.isCalculatingRoute,
        state.technicianLocation,
        state.clientLocation,
        webViewRef
    ) {
        if (!state.isMapReady) return@LaunchedEffect
        val geoJson = state.routeGeoJsonCoords
        val tech = state.technicianLocation
        val client = state.clientLocation

        if (!geoJson.isNullOrBlank()) {
            val quotedGeoJson = JSONObject.quote(geoJson)
            webViewRef?.evaluateJavascript("window.drawRouteGeoJson($quotedGeoJson);", null)
        } else if (!state.isCalculatingRoute && tech != null && client != null) {
            webViewRef?.evaluateJavascript(
                String.format(
                    Locale.US,
                    "window.drawRoute(%.6f, %.6f, %.6f, %.6f);",
                    tech.lat,
                    tech.lng,
                    client.lat,
                    client.lng
                ),
                null
            )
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

    val openExternalMaps: (String, GeoPoint?) -> Unit = { address, point ->
        val launched = openAddressInExternalMaps(context, address, point)
        if (!launched) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    if (isEnglish) "No maps application available on this device."
                    else "No se encontró una aplicación de mapas en este dispositivo."
                )
            }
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
        itemName = state.activeService?.address?.takeIf { it.isNotBlank() },
        isDestructive = false,
        onConfirm = { viewModel.onCompleteJob() },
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
                            viewModel.recalculateRoute()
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

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .then(bodyScrollModifier)
        ) {
            // 1. CRITICAL (User A2): Top high-contrast destination address banner ABOVE the WebView
            DestinationAddressTopBanner(
                order = state.activeService,
                clientLocation = state.clientLocation,
                distanceKm = state.routeDistanceKm,
                durationMin = state.routeDurationMin,
                strings = strings,
                isEnglish = isEnglish,
                onCopyAddress = copyAddressToClipboard,
                onOpenExternalMaps = {
                    val order = state.activeService
                    openExternalMaps(order?.address.orEmpty(), state.clientLocation)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = Dimens.HorizontalPadding,
                        vertical = Dimens.ItemGap
                    )
            )

            // 2. Offline & Map Error banners (Item 12)
            OfflineBanner(
                isOnline = isOnline,
                modifier = Modifier.padding(
                    horizontal = Dimens.HorizontalPadding,
                    vertical = Dimens.MicroGap
                ),
                onRetry = {
                    hasPlacedTechMarker = false
                    webViewRef?.reload()
                    viewModel.recalculateRoute()
                }
            )

            if (state.mapError != null && isOnline) {
                MapErrorBanner(
                    message = state.mapError.orEmpty(),
                    retryLabel = strings.retry,
                    onRetry = {
                        hasPlacedTechMarker = false
                        webViewRef?.reload()
                        viewModel.recalculateRoute()
                    },
                    modifier = Modifier.padding(
                        horizontal = Dimens.HorizontalPadding,
                        vertical = Dimens.MicroGap
                    )
                )
            }

            // 3. Non-blocking location permission card (Accompanist Permissions)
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

            // 4. Indeterminate progress bar while map or route is loading (Item 11)
            if (state.isLoading || !state.isMapReady || state.isCalculatingRoute) {
                val progressLabel = if (state.isCalculatingRoute) {
                    strings.calculatingRoute
                } else {
                    strings.loading
                }
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = progressLabel },
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }

            // 5. Interactive LeafletJS WebView Map Container
            val mapBoxModifier = if (isLargeFont) {
                Modifier
                    .fillMaxWidth()
                    .height(320.dp)
            } else {
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .heightIn(min = 220.dp)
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
                    onRouteCalculated = { dist, dur ->
                        viewModel.onRouteCalculatedFromJs(dist, dur)
                    }
                )

                // Calculating route floating indicator (Item 11)
                if (state.isCalculatingRoute && state.isMapReady) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(Dimens.CardGap)
                            .semantics(mergeDescendants = true) {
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
                                text = strings.calculatingRoute,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                // Accessible 48dp recenter button on map
                val recenterTarget = state.technicianLocation ?: state.clientLocation
                if (state.isMapReady && recenterTarget != null) {
                    FilledTonalIconButton(
                        onClick = {
                            webViewRef?.evaluateJavascript(
                                String.format(
                                    Locale.US,
                                    "window.centerOn(%.6f, %.6f, 15);",
                                    recenterTarget.lat,
                                    recenterTarget.lng
                                ),
                                null
                            )
                        },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(Dimens.CardGap)
                            .size(Dimens.MinTouchTarget),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MyLocation,
                            contentDescription = if (isEnglish) "Center map" else "Centrar mapa"
                        )
                    }
                }
            }

            // 6. Role-aware Bottom Action Panel
            MapBottomActionPanel(
                state = state,
                strings = strings,
                isEnglish = isEnglish,
                isLargeFont = isLargeFont,
                showBackAction = !showBottomBar,
                onStartOnTheWay = {
                    val orderAddress = state.activeService?.address.orEmpty()
                    val body = if (orderAddress.isNotBlank()) {
                        "${strings.notifTechOnWayDesc} · $orderAddress"
                    } else {
                        strings.notifTechOnWayDesc
                    }
                    viewModel.onStartOnTheWay(
                        context = context,
                        notificationTitle = strings.notifTechOnWayTitle,
                        notificationBody = body
                    )
                },
                onMarkArrived = {
                    val orderAddress = state.activeService?.address.orEmpty()
                    val body = if (orderAddress.isNotBlank()) {
                        "${strings.notifTechArrivedDesc} · $orderAddress"
                    } else {
                        strings.notifTechArrivedDesc
                    }
                    viewModel.onMarkArrived(
                        context = context,
                        notificationTitle = strings.notifTechArrivedTitle,
                        notificationBody = body
                    )
                },
                onRequestCompleteJob = { showCompleteConfirmDialog = true },
                onToggleFollow = { viewModel.onToggleFollow() },
                onOpenExternalMaps = {
                    val order = state.activeService
                    openExternalMaps(order?.address.orEmpty(), state.clientLocation)
                },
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DestinationAddressTopBanner(
    order: ServiceOrder?,
    clientLocation: GeoPoint?,
    distanceKm: Double?,
    durationMin: Int?,
    strings: AppStrings,
    isEnglish: Boolean,
    onCopyAddress: (String) -> Unit,
    onOpenExternalMaps: () -> Unit,
    modifier: Modifier = Modifier
) {
    val addressText = order?.address?.takeIf { it.isNotBlank() }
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
                        onClick = { onCopyAddress(order?.address.orEmpty()) },
                        enabled = !order?.address.isNullOrBlank(),
                        modifier = Modifier.size(Dimens.MinTouchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = if (isEnglish) "Copy address" else "Copiar dirección",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    FilledTonalIconButton(
                        onClick = onOpenExternalMaps,
                        enabled = !order?.address.isNullOrBlank() || clientLocation != null,
                        modifier = Modifier.size(Dimens.MinTouchTarget),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Directions,
                            contentDescription = strings.openInMaps
                        )
                    }
                }
            }

            // Full-width high-contrast textual destination address (User A2, reflows cleanly at 200% font scale)
            Text(
                text = addressText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth()
            )

            // Client name + Distance/ETA + Service status metadata (FlowRow for 200% font reflow)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MapBottomActionPanel(
    state: MapUiState,
    strings: AppStrings,
    isEnglish: Boolean,
    isLargeFont: Boolean,
    showBackAction: Boolean,
    onStartOnTheWay: () -> Unit,
    onMarkArrived: () -> Unit,
    onRequestCompleteJob: () -> Unit,
    onToggleFollow: () -> Unit,
    onOpenExternalMaps: () -> Unit,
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
            if (state.currentRole == UserRole.TECHNICIAN || state.currentRole == UserRole.ADMIN) {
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
                                onClick = onOpenExternalMaps,
                                modifier = secondaryBtnModifier
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Directions,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(Dimens.MicroGap))
                                Text(
                                    text = if (isEnglish) "Maps" else "Mapas",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }

                        state.isTrackingLive || status == ServiceStatus.IN_TRANSIT -> {
                            Button(
                                onClick = onMarkArrived,
                                modifier = primaryBtnModifier
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.WhereToVote,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(Dimens.ItemGap))
                                Text(
                                    text = strings.arrivedButton,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            OutlinedButton(
                                onClick = onToggleFollow,
                                modifier = secondaryBtnModifier.semantics {
                                    stateDescription = if (state.followTechnician) {
                                        if (isEnglish) "Following active" else "Seguimiento activado"
                                    } else {
                                        if (isEnglish) "Following paused" else "Seguimiento pausado"
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = if (state.followTechnician) {
                                        Icons.Filled.GpsFixed
                                    } else {
                                        Icons.Filled.GpsNotFixed
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(Dimens.MicroGap))
                                Text(
                                    text = if (isEnglish) "Follow" else "Seguir",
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
                                onClick = onOpenExternalMaps,
                                modifier = secondaryBtnModifier
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Directions,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(Dimens.MicroGap))
                                Text(
                                    text = if (isEnglish) "Maps" else "Mapas",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            } else {
                // Client Live Tracking Panel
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

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun LeafletMapWebView(
    modifier: Modifier = Modifier,
    onWebViewReady: (WebView) -> Unit,
    onMapReady: () -> Unit,
    onMapError: (String) -> Unit,
    onRouteCalculated: (Double, Double) -> Unit
) {
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val bridge = remember(mainHandler) {
        VanVaultMapJsBridge(
            mainHandler = mainHandler,
            onReady = onMapReady,
            onError = onMapError,
            onRoute = onRouteCalculated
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
                                onMapError(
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
    private val onRoute: (Double, Double) -> Unit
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
    fun onRouteCalculated(distanceMeters: Double, durationSeconds: Double) {
        mainHandler.post { onRoute(distanceMeters, durationSeconds) }
    }
}

private fun openAddressInExternalMaps(
    context: Context,
    address: String,
    point: GeoPoint?
): Boolean {
    val query = when {
        address.isNotBlank() -> Uri.encode(address)
        point != null -> String.format(Locale.US, "%.6f,%.6f", point.lat, point.lng)
        else -> return false
    }

    val geoUri = if (point != null && address.isNotBlank()) {
        Uri.parse(
            String.format(
                Locale.US,
                "geo:%.6f,%.6f?q=%s",
                point.lat,
                point.lng,
                query
            )
        )
    } else {
        Uri.parse("geo:0,0?q=$query")
    }

    val mapIntent = Intent(Intent.ACTION_VIEW, geoUri)
    return try {
        context.startActivity(mapIntent)
        true
    } catch (_: ActivityNotFoundException) {
        try {
            val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=$query")
            context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
            true
        } catch (_: Exception) {
            false
        }
    } catch (_: Exception) {
        false
    }
}
