package com.vanvault.android.data.navigation

import com.google.gson.JsonParser
import com.vanvault.android.domain.model.GeoPoint
import com.vanvault.android.domain.navigation.AddressGeocoder
import com.vanvault.android.domain.navigation.GeoMath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Geocodificador de direcciones colombianas respaldado por OpenStreetMap Nominatim ($0 costo).
 *
 * Consulta primero dirección + barrio + Colombia; si no obtiene coincidencia y existe barrio,
 * reintenta con barrio + Colombia como respaldo limpio.
 */
@Singleton
class NominatimAddressGeocoder @Inject constructor() : AddressGeocoder {

    override suspend fun geocodeColombiaAddress(
        address: String,
        neighborhood: String
    ): GeoPoint? {
        val cleanAddress = address.trim()
        val cleanNeighborhood = neighborhood.trim()
        if (cleanAddress.isBlank() && cleanNeighborhood.isBlank()) return null

        val primaryQuery = when {
            cleanAddress.isNotBlank() && cleanNeighborhood.isNotBlank() ->
                "$cleanAddress, $cleanNeighborhood, Colombia"
            cleanAddress.isNotBlank() ->
                "$cleanAddress, Colombia"
            else ->
                "$cleanNeighborhood, Colombia"
        }

        val primaryResult = queryNominatim(primaryQuery)
        if (primaryResult != null) return primaryResult

        if (cleanAddress.isNotBlank() && cleanNeighborhood.isNotBlank()) {
            return queryNominatim("$cleanNeighborhood, Colombia")
        }

        return null
    }

    private suspend fun queryNominatim(query: String): GeoPoint? {
        val encodedQuery = URLEncoder.encode(query, StandardCharsets.UTF_8.name())
        val urlString = "$NOMINATIM_BASE_URL?format=json&limit=1&countrycodes=co&q=$encodedQuery"

        val body = try {
            withContext(Dispatchers.IO) {
                fetchJson(urlString)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } ?: return null

        return parseNominatimJson(body)
    }

    private fun fetchJson(urlString: String): String? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", USER_AGENT)
            }

            if (connection.responseCode !in 200..299) {
                return null
            }

            connection.inputStream.bufferedReader().use { it.readText() }
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    internal fun parseNominatimJson(jsonBody: String): GeoPoint? {
        if (jsonBody.isBlank()) return null

        val array = try {
            JsonParser.parseString(jsonBody)
                .takeIf { it.isJsonArray }
                ?.asJsonArray
        } catch (_: Exception) {
            null
        } ?: return null

        if (array.size() == 0) return null

        val first = array[0].takeIf { it.isJsonObject }?.asJsonObject ?: return null
        val lat = first.get("lat")?.takeIf { it.isJsonPrimitive }?.asString?.toDoubleOrNull() ?: return null
        val lng = first.get("lon")?.takeIf { it.isJsonPrimitive }?.asString?.toDoubleOrNull() ?: return null

        val point = GeoPoint(
            lat = lat,
            lng = lng,
            updatedAt = System.currentTimeMillis()
        )
        return point.takeIf { GeoMath.isValidCoordinate(it) }
    }

    companion object {
        private const val NOMINATIM_BASE_URL = "https://nominatim.openstreetmap.org/search"
        private const val TIMEOUT_MS = 6_000
        private const val USER_AGENT = "VanVaultAndroid/1.0 (contact@vanvault.app)"
    }
}
