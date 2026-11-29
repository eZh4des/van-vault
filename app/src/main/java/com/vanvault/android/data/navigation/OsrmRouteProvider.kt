package com.vanvault.android.data.navigation

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.vanvault.android.domain.model.GeoPoint
import com.vanvault.android.domain.navigation.CalculatedRoute
import com.vanvault.android.domain.navigation.GeoMath
import com.vanvault.android.domain.navigation.ManeuverDirection
import com.vanvault.android.domain.navigation.NavigationManeuverStep
import com.vanvault.android.domain.navigation.RouteProvider
import com.vanvault.android.domain.navigation.RouteRenderMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Estrategia de enrutamiento sobre vías cartografiadas de OpenStreetMap usando OSRM ($0 costo).
 *
 * Detecta automáticamente cuando el punto del cliente queda fuera de la red vial pública
 * (> 45 m desde el extremo ajustado por OSRM) y agrega el tramo final punteado
 * ([RouteRenderMode.ROAD_WITH_UNMAPPED_TAIL]) para guiar al técnico hasta el marcador exacto.
 */
@Singleton
class OsrmRouteProvider @Inject constructor() : RouteProvider {

    override suspend fun calculateRoute(
        origin: GeoPoint,
        destination: GeoPoint
    ): CalculatedRoute? {
        if (!GeoMath.isValidCoordinate(origin) || !GeoMath.isValidCoordinate(destination)) {
            return null
        }

        val urlString = String.format(
            Locale.US,
            "%s/%.6f,%.6f;%.6f,%.6f?overview=full&geometries=geojson&steps=true",
            OSRM_BASE_URL,
            origin.lng,
            origin.lat,
            destination.lng,
            destination.lat
        )

        val responseBody = try {
            withContext(Dispatchers.IO) {
                fetchJson(urlString)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } ?: return null

        return parseOsrmJson(responseBody, origin, destination)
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

    /**
     * Parsea una respuesta JSON de OSRM `/route/v1/driving` a un [CalculatedRoute].
     *
     * Expuesto como `internal` para pruebas unitarias puras sin dependencia de red.
     */
    internal fun parseOsrmJson(
        jsonBody: String,
        origin: GeoPoint,
        destination: GeoPoint
    ): CalculatedRoute? {
        if (jsonBody.isBlank()) return null

        val root = try {
            JsonParser.parseString(jsonBody)
                .takeIf { it.isJsonObject }
                ?.asJsonObject
        } catch (_: Exception) {
            null
        } ?: return null

        val statusCode = root.optString("code")
        if (statusCode != null && !statusCode.equals("Ok", ignoreCase = true)) {
            return null
        }

        val routes = root.optArray("routes") ?: return null
        if (routes.size() == 0) return null

        val firstRoute = routes[0].takeIf { it.isJsonObject }?.asJsonObject ?: return null
        val osrmDistance = firstRoute.optDouble("distance") ?: return null
        val osrmDuration = firstRoute.optDouble("duration") ?: return null
        if (!osrmDistance.isFinite() || osrmDistance < 0.0 || !osrmDuration.isFinite() || osrmDuration < 0.0) {
            return null
        }

        val geometry = firstRoute.optObject("geometry") ?: return null
        val coordsArray = geometry.optArray("coordinates") ?: return null
        val roadPoints = parseGeoJsonCoordinates(coordsArray)
        if (roadPoints.size < 2) return null

        val parsedSteps = parseManeuverSteps(firstRoute.optArray("legs"), destination).toMutableList()
        if (parsedSteps.isEmpty()) {
            parsedSteps += NavigationManeuverStep(
                direction = ManeuverDirection.ARRIVE,
                instructionEs = "Has llegado a tu destino",
                instructionEn = "You have arrived at your destination",
                streetName = "",
                distanceMeters = 0.0,
                durationSeconds = 0.0,
                location = roadPoints.last()
            )
        }

        val snappedGap = GeoMath.haversineMeters(roadPoints.last(), destination)
        return if (snappedGap > UNMAPPED_TAIL_THRESHOLD_METERS) {
            val tailDurationSeconds = snappedGap / UNMAPPED_TAIL_SPEED_MPS
            if (parsedSteps.isNotEmpty() && parsedSteps.last().direction == ManeuverDirection.ARRIVE) {
                val roadEndStep = parsedSteps.last()
                parsedSteps[parsedSteps.lastIndex] = roadEndStep.copy(
                    direction = ManeuverDirection.STRAIGHT,
                    instructionEs = "Fin de vía cartografiada · Continúa hacia el cliente",
                    instructionEn = "End of mapped road · Continue toward client",
                    distanceMeters = snappedGap,
                    durationSeconds = tailDurationSeconds,
                    location = roadPoints.last()
                )
            }
            parsedSteps += NavigationManeuverStep(
                direction = ManeuverDirection.ARRIVE,
                instructionEs = UNMAPPED_TAIL_INSTRUCTION_ES,
                instructionEn = UNMAPPED_TAIL_INSTRUCTION_EN,
                streetName = "",
                distanceMeters = 0.0,
                durationSeconds = 0.0,
                location = destination
            )

            CalculatedRoute(
                origin = origin,
                destination = destination,
                mode = RouteRenderMode.ROAD_WITH_UNMAPPED_TAIL,
                roadPoints = roadPoints,
                unmappedTailPoints = listOf(roadPoints.last(), destination),
                totalDistanceMeters = osrmDistance + snappedGap,
                totalDurationSeconds = osrmDuration + tailDurationSeconds,
                steps = parsedSteps,
                snappedDestinationGapMeters = snappedGap
            )
        } else {
            CalculatedRoute(
                origin = origin,
                destination = destination,
                mode = RouteRenderMode.ROAD_ONLY,
                roadPoints = roadPoints,
                unmappedTailPoints = emptyList(),
                totalDistanceMeters = osrmDistance,
                totalDurationSeconds = osrmDuration,
                steps = parsedSteps,
                snappedDestinationGapMeters = snappedGap
            )
        }
    }

    private fun parseGeoJsonCoordinates(coordsArray: JsonArray): List<GeoPoint> {
        val points = ArrayList<GeoPoint>(coordsArray.size())
        for (i in 0 until coordsArray.size()) {
            val pair = coordsArray[i].takeIf { it.isJsonArray }?.asJsonArray ?: continue
            if (pair.size() < 2) continue
            val lng = pair[0].optDoubleValue() ?: continue
            val lat = pair[1].optDoubleValue() ?: continue
            val point = GeoPoint(lat = lat, lng = lng)
            if (GeoMath.isValidCoordinate(point)) {
                points += point
            }
        }
        return points
    }

    private fun parseManeuverSteps(
        legsArray: JsonArray?,
        fallbackLocation: GeoPoint
    ): List<NavigationManeuverStep> {
        if (legsArray == null || legsArray.size() == 0) return emptyList()

        val result = mutableListOf<NavigationManeuverStep>()
        for (legIdx in 0 until legsArray.size()) {
            val leg = legsArray[legIdx].takeIf { it.isJsonObject }?.asJsonObject ?: continue
            val stepsArray = leg.optArray("steps") ?: continue
            for (stepIdx in 0 until stepsArray.size()) {
                val stepObj = stepsArray[stepIdx].takeIf { it.isJsonObject }?.asJsonObject ?: continue
                val maneuver = stepObj.optObject("maneuver") ?: continue

                val type = maneuver.optString("type").orEmpty().trim().lowercase(Locale.US)
                val modifier = maneuver.optString("modifier").orEmpty().trim().lowercase(Locale.US)
                val exitNumber = maneuver.optInt("exit")

                val rawName = stepObj.optString("name").orEmpty().trim()
                val rawRef = stepObj.optString("ref").orEmpty().trim()
                val streetName = rawName.ifBlank { rawRef }

                val distanceMeters = (stepObj.optDouble("distance") ?: 0.0)
                    .takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
                val durationSeconds = (stepObj.optDouble("duration") ?: 0.0)
                    .takeIf { it.isFinite() && it >= 0.0 } ?: 0.0

                val location = parseLocationPair(maneuver.optArray("location")) ?: fallbackLocation
                val direction = resolveDirection(type, modifier)
                val (instructionEs, instructionEn) = buildInstructions(
                    direction = direction,
                    streetName = streetName,
                    exitNumber = exitNumber
                )

                result += NavigationManeuverStep(
                    direction = direction,
                    instructionEs = instructionEs,
                    instructionEn = instructionEn,
                    streetName = streetName,
                    distanceMeters = distanceMeters,
                    durationSeconds = durationSeconds,
                    location = location
                )
            }
        }
        return result
    }

    private fun parseLocationPair(locationArray: JsonArray?): GeoPoint? {
        if (locationArray == null || locationArray.size() < 2) return null
        val lng = locationArray[0].optDoubleValue() ?: return null
        val lat = locationArray[1].optDoubleValue() ?: return null
        val point = GeoPoint(lat = lat, lng = lng)
        return point.takeIf { GeoMath.isValidCoordinate(it) }
    }

    private fun resolveDirection(type: String, modifier: String): ManeuverDirection = when (type) {
        "depart" -> ManeuverDirection.START
        "arrive" -> ManeuverDirection.ARRIVE
        "roundabout", "rotary", "roundabout turn", "exit roundabout", "exit rotary" ->
            ManeuverDirection.ROUNDABOUT
        else -> when (modifier) {
            "uturn" -> ManeuverDirection.UTURN
            "sharp left" -> ManeuverDirection.SHARP_LEFT
            "left" -> ManeuverDirection.LEFT
            "slight left" -> ManeuverDirection.SLIGHT_LEFT
            "sharp right" -> ManeuverDirection.SHARP_RIGHT
            "right" -> ManeuverDirection.RIGHT
            "slight right" -> ManeuverDirection.SLIGHT_RIGHT
            else -> ManeuverDirection.STRAIGHT
        }
    }

    private fun buildInstructions(
        direction: ManeuverDirection,
        streetName: String,
        exitNumber: Int?
    ): Pair<String, String> {
        val hasStreet = streetName.isNotBlank()
        return when (direction) {
            ManeuverDirection.START -> {
                val es = if (hasStreet) "Inicia por $streetName" else "Inicia el recorrido"
                val en = if (hasStreet) "Head along $streetName" else "Start route"
                es to en
            }
            ManeuverDirection.STRAIGHT -> {
                val es = if (hasStreet) "Continúa recto por $streetName" else "Continúa recto"
                val en = if (hasStreet) "Continue straight on $streetName" else "Continue straight"
                es to en
            }
            ManeuverDirection.SLIGHT_LEFT -> {
                val es = if (hasStreet) "Gira levemente a la izquierda en $streetName" else "Gira levemente a la izquierda"
                val en = if (hasStreet) "Keep slight left onto $streetName" else "Keep slight left"
                es to en
            }
            ManeuverDirection.LEFT -> {
                val es = if (hasStreet) "Gira a la izquierda en $streetName" else "Gira a la izquierda"
                val en = if (hasStreet) "Turn left onto $streetName" else "Turn left"
                es to en
            }
            ManeuverDirection.SHARP_LEFT -> {
                val es = if (hasStreet) "Gira cerrado a la izquierda en $streetName" else "Gira cerrado a la izquierda"
                val en = if (hasStreet) "Make a sharp left onto $streetName" else "Make a sharp left"
                es to en
            }
            ManeuverDirection.SLIGHT_RIGHT -> {
                val es = if (hasStreet) "Gira levemente a la derecha en $streetName" else "Gira levemente a la derecha"
                val en = if (hasStreet) "Keep slight right onto $streetName" else "Keep slight right"
                es to en
            }
            ManeuverDirection.RIGHT -> {
                val es = if (hasStreet) "Gira a la derecha en $streetName" else "Gira a la derecha"
                val en = if (hasStreet) "Turn right onto $streetName" else "Turn right"
                es to en
            }
            ManeuverDirection.SHARP_RIGHT -> {
                val es = if (hasStreet) "Gira cerrado a la derecha en $streetName" else "Gira cerrado a la derecha"
                val en = if (hasStreet) "Make a sharp right onto $streetName" else "Make a sharp right"
                es to en
            }
            ManeuverDirection.UTURN -> {
                val es = if (hasStreet) "Realiza un giro en U en $streetName" else "Realiza un giro en U"
                val en = if (hasStreet) "Make a U-turn onto $streetName" else "Make a U-turn"
                es to en
            }
            ManeuverDirection.ROUNDABOUT -> {
                val validExit = exitNumber?.takeIf { it > 0 }
                val es = buildString {
                    append("Toma la glorieta")
                    if (validExit != null) append(" (salida $validExit)")
                    if (hasStreet) append(" hacia $streetName")
                }
                val en = buildString {
                    append("Take the roundabout")
                    if (validExit != null) append(" (exit $validExit)")
                    if (hasStreet) append(" onto $streetName")
                }
                es to en
            }
            ManeuverDirection.ARRIVE -> {
                val es = if (hasStreet) "Has llegado a tu destino en $streetName" else "Has llegado a tu destino"
                val en = if (hasStreet) "You have arrived at your destination on $streetName" else "You have arrived at your destination"
                es to en
            }
        }
    }

    private fun JsonObject.optObject(key: String): JsonObject? =
        get(key)?.takeIf { it.isJsonObject }?.asJsonObject

    private fun JsonObject.optArray(key: String): JsonArray? =
        get(key)?.takeIf { it.isJsonArray }?.asJsonArray

    private fun JsonObject.optString(key: String): String? =
        get(key)?.takeIf { it.isJsonPrimitive }?.asString

    private fun JsonObject.optDouble(key: String): Double? =
        get(key)?.optDoubleValue()

    private fun JsonObject.optInt(key: String): Int? {
        val primitive = get(key)?.takeIf { it.isJsonPrimitive }?.asJsonPrimitive ?: return null
        return if (primitive.isNumber) primitive.asInt else primitive.asString.toIntOrNull()
    }

    private fun com.google.gson.JsonElement.optDoubleValue(): Double? {
        val primitive = takeIf { it.isJsonPrimitive }?.asJsonPrimitive ?: return null
        return if (primitive.isNumber) primitive.asDouble else primitive.asString.toDoubleOrNull()
    }

    companion object {
        private const val OSRM_BASE_URL = "https://router.project-osrm.org/route/v1/driving"
        private const val TIMEOUT_MS = 8_000
        private const val USER_AGENT = "VanVaultAndroid/1.0"
        private const val UNMAPPED_TAIL_THRESHOLD_METERS = 45.0
        private const val UNMAPPED_TAIL_SPEED_MPS = 8.33
        private const val UNMAPPED_TAIL_INSTRUCTION_ES =
            "Zona sin vía cartografiada · Avanza hacia el marcador del cliente"
        private const val UNMAPPED_TAIL_INSTRUCTION_EN =
            "Unmapped zone · Head toward the client marker"
    }
}
