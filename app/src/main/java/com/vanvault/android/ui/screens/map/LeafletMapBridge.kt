package com.vanvault.android.ui.screens.map

import com.vanvault.android.domain.model.GeoPoint
import com.vanvault.android.domain.navigation.CalculatedRoute
import com.vanvault.android.domain.navigation.GeoMath
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Estrategia de capas de mosaicos soportadas por `map.html` sin costo ni API key.
 */
enum class MapTileLayer(
    val jsKey: String,
    val labelEs: String,
    val labelEn: String
) {
    TRANSPORT("transport", "Transporte", "Transport"),
    OSM_STANDARD("osm", "Estándar", "Standard");

    fun label(isEnglish: Boolean): String = if (isEnglish) labelEn else labelEs

    companion object {
        fun fromJsKey(jsKey: String?): MapTileLayer =
            if (jsKey?.trim()?.equals(OSM_STANDARD.jsKey, ignoreCase = true) == true) {
                OSM_STANDARD
            } else {
                TRANSPORT
            }
    }
}

/**
 * Fachada / Bridge tipada entre Jetpack Compose y el motor local de LeafletJS en `map.html`.
 *
 * Centraliza el formateo `Locale.US` y la serialización segura vía `JSONArray`/`JSONObject.quote`
 * para evitar errores de concatenación o inyección JS al invocar `WebView.evaluateJavascript`.
 */
object LeafletMapBridge {

    fun setDarkMode(isDark: Boolean): String = "window.setDarkMode($isDark);"

    fun setTileLayer(layer: MapTileLayer): String =
        "window.setTileLayer(${JSONObject.quote(layer.jsKey)});"

    fun setFollowMode(enabled: Boolean): String = "window.setFollowMode($enabled);"

    fun setClientMarker(point: GeoPoint, label: String): String =
        String.format(
            Locale.US,
            "window.setClientMarker(%.6f, %.6f, %s);",
            point.lat,
            point.lng,
            JSONObject.quote(label)
        )

    fun setTechnicianMarker(point: GeoPoint, label: String): String =
        String.format(
            Locale.US,
            "window.setTechnicianMarker(%.6f, %.6f, %s);",
            point.lat,
            point.lng,
            JSONObject.quote(label)
        )

    fun updateTechnicianPosition(point: GeoPoint, shouldCenter: Boolean): String =
        String.format(
            Locale.US,
            "window.updateTechnicianPosition(%.6f, %.6f, %s);",
            point.lat,
            point.lng,
            shouldCenter
        )

    fun drawHybridRoute(route: CalculatedRoute, shouldFitBounds: Boolean): String {
        val roadJson = JSONObject.quote(serializePoints(route.roadPoints))
        val tailJson = JSONObject.quote(serializePoints(route.unmappedTailPoints))
        return "window.drawHybridRoute($roadJson, $tailJson, $shouldFitBounds);"
    }

    fun fitRouteBounds(): String = "window.fitRouteBounds();"

    fun centerOn(point: GeoPoint, zoom: Int = 15): String =
        String.format(
            Locale.US,
            "window.centerOn(%.6f, %.6f, %d);",
            point.lat,
            point.lng,
            zoom.coerceIn(3, 19)
        )

    fun clearRoute(): String = "window.clearRoute();"

    private fun serializePoints(points: List<GeoPoint>): String {
        val jsonArray = JSONArray()
        points.forEach { point ->
            if (GeoMath.isValidCoordinate(point)) {
                val pair = JSONArray()
                pair.put(point.lat)
                pair.put(point.lng)
                jsonArray.put(pair)
            }
        }
        return jsonArray.toString()
    }
}
