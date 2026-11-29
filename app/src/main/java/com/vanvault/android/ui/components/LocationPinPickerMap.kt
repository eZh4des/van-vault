package com.vanvault.android.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.vanvault.android.domain.model.GeoPoint
import com.vanvault.android.ui.theme.Dimens
import com.vanvault.android.ui.theme.onSuccessContainerColor
import com.vanvault.android.ui.theme.successContainerColor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.math.abs

private const val PIN_PICKER_ASSET_URL = "file:///android_asset/pin_picker.html"
private const val PIN_PICKER_JS_BRIDGE_NAME = "VanVaultPinBridge"
private const val DEFAULT_PIN_ZOOM = 17
private const val GPS_FETCH_TIMEOUT_MS = 10_000L

/**
 * Mini-mapa interactivo OpenStreetMap (Leaflet local en WebView) para que el cliente
 * marque su ubicación exacta mediante GPS o tocando/arrastrando el pin.
 *
 * Diseñado para incrustarse con seguridad táctil dentro de contenedores con scroll
 * (`LazyColumn`, `ModalBottomSheet`, `AlertDialog`).
 */
@OptIn(ExperimentalPermissionsApi::class, ExperimentalLayoutApi::class)
@Composable
fun LocationPinPickerMap(
    selectedLocation: GeoPoint?,
    onLocationSelected: (GeoPoint?) -> Unit,
    modifier: Modifier = Modifier,
    title: String = "Ubicación exacta en el mapa",
    helperText: String = "Útil para barrios nuevos o zonas sin cartografiar: usa tu GPS o toca/arrastra el pin en el mapa.",
    mapHeight: Dp = 220.dp,
    enabled: Boolean = true
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f

    val currentOnLocationSelected by rememberUpdatedState(onLocationSelected)
    val currentEnabled by rememberUpdatedState(enabled)

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var isPickerReady by remember { mutableStateOf(false) }
    var hasSyncedInitialPin by remember { mutableStateOf(false) }
    var lastBridgeLocation by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var externalPinTrigger by remember { mutableIntStateOf(0) }

    var isFetchingGps by remember { mutableStateOf(false) }
    var gpsErrorHint by remember { mutableStateOf<String?>(null) }
    var pendingGpsAfterPermission by remember { mutableStateOf(false) }

    val locationPermissionsState = rememberMultiplePermissionsState(
        permissions = listOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
    ) { results ->
        val anyGranted = results.values.any { it }
        if (!anyGranted && pendingGpsAfterPermission) {
            pendingGpsAfterPermission = false
            gpsErrorHint = "Permiso de ubicación no concedido. Toca el mapa para fijar tu pin manualmente."
        }
    }

    val hasLocationPermission = locationPermissionsState.permissions.any { it.status.isGranted }
    val validSelectedLocation = selectedLocation?.takeIf { it.lat != 0.0 || it.lng != 0.0 }

    val fetchCurrentGpsLocation: () -> Unit = {
        if (!isFetchingGps && currentEnabled) {
            coroutineScope.launch {
                isFetchingGps = true
                gpsErrorHint = null
                try {
                    val geoPoint = acquireDeviceGeoPoint(context)
                    if (geoPoint != null) {
                        lastBridgeLocation = null
                        externalPinTrigger += 1
                        currentOnLocationSelected(geoPoint)
                    } else {
                        gpsErrorHint = "No se pudo obtener tu GPS. Verifica que la ubicación esté activa o fija el pin tocando el mapa."
                    }
                } finally {
                    isFetchingGps = false
                }
            }
        }
    }

    // Si el usuario otorgó el permiso justo tras tocar "Usar mi ubicación actual", obtener GPS automáticamente
    LaunchedEffect(hasLocationPermission, pendingGpsAfterPermission) {
        if (hasLocationPermission && pendingGpsAfterPermission) {
            pendingGpsAfterPermission = false
            fetchCurrentGpsLocation()
        }
    }

    // Sincronizar tema oscuro con el WebView
    LaunchedEffect(isPickerReady, isDarkTheme, webViewRef) {
        if (isPickerReady) {
            webViewRef?.evaluateJavascript("window.setDarkMode($isDarkTheme);", null)
        }
    }

    // Sincronizar cambios externos de selectedLocation (inicialización, botón GPS o Limpiar)
    LaunchedEffect(isPickerReady, validSelectedLocation, externalPinTrigger, webViewRef) {
        if (!isPickerReady) return@LaunchedEffect
        val wv = webViewRef ?: return@LaunchedEffect

        if (validSelectedLocation == null) {
            lastBridgeLocation = null
            hasSyncedInitialPin = true
            wv.evaluateJavascript("window.clearPin();", null)
        } else {
            val bridgePos = lastBridgeLocation
            val originatedFromMapGesture = hasSyncedInitialPin &&
                bridgePos != null &&
                abs(bridgePos.first - validSelectedLocation.lat) < 1e-7 &&
                abs(bridgePos.second - validSelectedLocation.lng) < 1e-7

            if (!originatedFromMapGesture) {
                wv.evaluateJavascript(
                    String.format(
                        Locale.US,
                        "window.setPin(%.6f, %.6f, %d);",
                        validSelectedLocation.lat,
                        validSelectedLocation.lng,
                        DEFAULT_PIN_ZOOM
                    ),
                    null
                )
            }
            hasSyncedInitialPin = true
        }
    }

    // Limpieza segura del WebView y del bridge JS al salir de composición
    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.let { wv ->
                wv.setOnTouchListener(null)
                wv.removeJavascriptInterface(PIN_PICKER_JS_BRIDGE_NAME)
                wv.stopLoading()
                wv.destroy()
            }
            webViewRef = null
        }
    }

    OutlinedCard(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardGap),
            verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
        ) {
            // Encabezado con ícono, título y texto guía
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Filled.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(20.dp)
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
                        text = helperText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Fila de acciones: GPS actual + Limpiar opcional
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
            ) {
                FilledTonalButton(
                    onClick = {
                        gpsErrorHint = null
                        if (hasLocationPermission) {
                            fetchCurrentGpsLocation()
                        } else {
                            pendingGpsAfterPermission = true
                            locationPermissionsState.launchMultiplePermissionRequest()
                        }
                    },
                    enabled = enabled && !isFetchingGps,
                    modifier = Modifier.heightIn(min = Dimens.MinTouchTarget),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    shape = MaterialTheme.shapes.medium
                ) {
                    if (isFetchingGps) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.MyLocation,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(Dimens.ItemGap))
                    Text(
                        text = if (isFetchingGps) "Obteniendo ubicación..." else "Usar mi ubicación actual",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                if (validSelectedLocation != null) {
                    TextButton(
                        onClick = {
                            gpsErrorHint = null
                            lastBridgeLocation = null
                            currentOnLocationSelected(null)
                        },
                        enabled = enabled && !isFetchingGps,
                        modifier = Modifier.heightIn(min = Dimens.MinTouchTarget)
                    ) {
                        Text(
                            text = "Limpiar",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            if (gpsErrorHint != null) {
                Text(
                    text = gpsErrorHint.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            // Contenedor táctil del mini-mapa OpenStreetMap
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(mapHeight)
                    .clip(MaterialTheme.shapes.small)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        shape = MaterialTheme.shapes.small
                    )
            ) {
                PinPickerLeafletWebView(
                    modifier = Modifier.fillMaxSize(),
                    isEnabledProvider = { currentEnabled },
                    onWebViewCreated = { webViewRef = it },
                    onPickerReady = { isPickerReady = true },
                    onPinChanged = { lat, lng ->
                        if (currentEnabled) {
                            gpsErrorHint = null
                            lastBridgeLocation = lat to lng
                            currentOnLocationSelected(
                                GeoPoint(
                                    lat = lat,
                                    lng = lng,
                                    updatedAt = System.currentTimeMillis()
                                )
                            )
                        }
                    }
                )

                if (!isPickerReady) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 2.5.dp
                        )
                    }
                }
            }

            // Chip inferior con estado de coordenadas
            if (validSelectedLocation != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.successContainerColor,
                    contentColor = MaterialTheme.onSuccessContainerColor
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Dimens.CardGap, vertical = Dimens.ItemGap),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = String.format(
                                Locale.US,
                                "Pin fijado: %.5f, %.5f · Arrastra o toca para ajustar",
                                validSelectedLocation.lat,
                                validSelectedLocation.lng
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            } else {
                Text(
                    text = "Toca cualquier punto del mapa o pulsa «Usar mi ubicación actual»",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
private fun PinPickerLeafletWebView(
    modifier: Modifier = Modifier,
    isEnabledProvider: () -> Boolean,
    onWebViewCreated: (WebView) -> Unit,
    onPickerReady: () -> Unit,
    onPinChanged: (Double, Double) -> Unit
) {
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val currentOnPickerReady by rememberUpdatedState(onPickerReady)
    val currentOnPinChanged by rememberUpdatedState(onPinChanged)
    val currentIsEnabledProvider by rememberUpdatedState(isEnabledProvider)

    val bridge = remember(mainHandler) {
        VanVaultPinPickerJsBridge(
            mainHandler = mainHandler,
            onReady = { currentOnPickerReady() },
            onPinChanged = { lat, lng -> currentOnPinChanged(lat, lng) }
        )
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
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
                webViewClient = WebViewClient()

                // Evita que LazyColumn, ModalBottomSheet o AlertDialog intercepten el gesto al mover el mapa o arrastrar el pin
                setOnTouchListener { v, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN,
                        MotionEvent.ACTION_POINTER_DOWN,
                        MotionEvent.ACTION_MOVE -> {
                            v.parent?.requestDisallowInterceptTouchEvent(true)
                        }
                        MotionEvent.ACTION_UP,
                        MotionEvent.ACTION_CANCEL -> {
                            v.parent?.requestDisallowInterceptTouchEvent(false)
                        }
                    }
                    !currentIsEnabledProvider()
                }

                addJavascriptInterface(bridge, PIN_PICKER_JS_BRIDGE_NAME)
                loadUrl(PIN_PICKER_ASSET_URL)
                onWebViewCreated(this)
            }
        }
    )
}

private class VanVaultPinPickerJsBridge(
    private val mainHandler: Handler,
    private val onReady: () -> Unit,
    private val onPinChanged: (Double, Double) -> Unit
) {
    @JavascriptInterface
    fun onPickerReady() {
        mainHandler.post { onReady() }
    }

    @JavascriptInterface
    fun onPinChanged(lat: Double, lng: Double) {
        if (!lat.isFinite() || !lng.isFinite()) return
        if (lat !in -90.0..90.0 || lng !in -180.0..180.0) return
        mainHandler.post { onPinChanged(lat, lng) }
    }
}

@SuppressLint("MissingPermission")
private suspend fun acquireDeviceGeoPoint(context: Context): GeoPoint? {
    val hasFine = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
    val hasCoarse = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
    if (!hasFine && !hasCoarse) return null

    val fusedClient = LocationServices.getFusedLocationProviderClient(context)

    val freshLocation: Location? = try {
        withTimeoutOrNull(GPS_FETCH_TIMEOUT_MS) {
            fusedClient
                .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .await()
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: SecurityException) {
        return null
    } catch (_: Exception) {
        null
    }

    val resolvedLocation = freshLocation ?: try {
        fusedClient.lastLocation.await()
    } catch (e: CancellationException) {
        throw e
    } catch (_: SecurityException) {
        null
    } catch (_: Exception) {
        null
    }

    if (resolvedLocation == null) return null
    if (resolvedLocation.latitude == 0.0 && resolvedLocation.longitude == 0.0) return null

    return GeoPoint(
        lat = resolvedLocation.latitude,
        lng = resolvedLocation.longitude,
        updatedAt = resolvedLocation.time.takeIf { it > 0L } ?: System.currentTimeMillis()
    )
}
