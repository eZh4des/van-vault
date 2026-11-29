package com.vanvault.android.domain.navigation

import com.vanvault.android.domain.model.GeoPoint
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Modo de renderizado de una ruta calculada en el mapa OpenStreetMap in-app.
 */
enum class RouteRenderMode {
    /** Ruta completa sobre vías cartografiadas en OpenStreetMap. */
    ROAD_ONLY,

    /** Tramo vial cartografiado más tramo final punteado hacia un punto fuera de vía. */
    ROAD_WITH_UNMAPPED_TAIL,

    /** Enlace directo punteado cuando no existe ruta vial disponible en la zona. */
    DIRECT_UNMAPPED
}

/**
 * Dirección simplificada de una maniobra paso a paso para íconos e instrucciones visuales.
 */
enum class ManeuverDirection {
    START,
    STRAIGHT,
    SLIGHT_LEFT,
    LEFT,
    SHARP_LEFT,
    SLIGHT_RIGHT,
    RIGHT,
    SHARP_RIGHT,
    UTURN,
    ROUNDABOUT,
    ARRIVE
}

/**
 * Paso individual de navegación visual (sin síntesis de voz).
 */
data class NavigationManeuverStep(
    val direction: ManeuverDirection,
    val instructionEs: String,
    val instructionEn: String,
    val streetName: String,
    val distanceMeters: Double,
    val durationSeconds: Double,
    val location: GeoPoint
)

/**
 * Resultado inmutable de un cálculo de ruta entre [origin] y [destination].
 */
data class CalculatedRoute(
    val origin: GeoPoint,
    val destination: GeoPoint,
    val mode: RouteRenderMode,
    val roadPoints: List<GeoPoint>,
    val unmappedTailPoints: List<GeoPoint>,
    val totalDistanceMeters: Double,
    val totalDurationSeconds: Double,
    val steps: List<NavigationManeuverStep>,
    val snappedDestinationGapMeters: Double = 0.0
) {
    val isUnmappedZone: Boolean
        get() = mode != RouteRenderMode.ROAD_ONLY
}

/**
 * Estados del ciclo de vida del motor de navegación in-app (patrón State).
 */
enum class NavigationPhase {
    IDLE,
    CALCULATING,
    NAVIGATING,
    REROUTING,
    UNMAPPED_DIRECT,
    ARRIVED
}

/**
 * Instantánea observable del estado de navegación en tiempo real.
 */
data class NavigationSnapshot(
    val phase: NavigationPhase = NavigationPhase.IDLE,
    val activeRoute: CalculatedRoute? = null,
    val currentStepIndex: Int = 0,
    val currentManeuver: NavigationManeuverStep? = null,
    val distanceToNextManeuverMeters: Double? = null,
    val remainingDistanceMeters: Double? = null,
    val remainingDurationSeconds: Int? = null,
    val isOffRoute: Boolean = false,
    val shouldTriggerReroute: Boolean = false,
    val isUnmappedZone: Boolean = false
)

/**
 * Utilidades puras de geometría esférica y proyección local en metros.
 */
object GeoMath {

    private const val EARTH_RADIUS_METERS = 6_371_000.0
    private const val SEGMENT_EPSILON_SQ = 1e-9

    /**
     * Verifica que [point] tenga coordenadas finitas, dentro del rango geográfico
     * válido y distintas del centinela `(0.0, 0.0)`.
     */
    fun isValidCoordinate(point: GeoPoint?): Boolean =
        point != null &&
            point.lat.isFinite() &&
            point.lng.isFinite() &&
            point.lat in -90.0..90.0 &&
            point.lng in -180.0..180.0 &&
            !(point.lat == 0.0 && point.lng == 0.0)

    /**
     * Distancia geodésica en metros entre [a] y [b] mediante la fórmula de Haversine.
     */
    fun haversineMeters(a: GeoPoint, b: GeoPoint): Double {
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLng = Math.toRadians(b.lng - a.lng)
        val lat1 = Math.toRadians(a.lat)
        val lat2 = Math.toRadians(b.lat)
        val h = (sin(dLat / 2.0).pow(2) + cos(lat1) * cos(lat2) * sin(dLng / 2.0).pow(2))
            .coerceIn(0.0, 1.0)
        return 2.0 * EARTH_RADIUS_METERS * atan2(sqrt(h), sqrt(1.0 - h))
    }

    /**
     * Distancia mínima en metros desde [point] hasta el segmento `[start, end]`
     * proyectado en plano equirectangular local.
     */
    fun pointToSegmentDistanceMeters(
        point: GeoPoint,
        start: GeoPoint,
        end: GeoPoint
    ): Double {
        val refLatRad = Math.toRadians((start.lat + end.lat) / 2.0)
        val metersPerDegLat = Math.toRadians(1.0) * EARTH_RADIUS_METERS
        val metersPerDegLng = metersPerDegLat * cos(refLatRad)

        val px = (point.lng - start.lng) * metersPerDegLng
        val py = (point.lat - start.lat) * metersPerDegLat
        val sx = (end.lng - start.lng) * metersPerDegLng
        val sy = (end.lat - start.lat) * metersPerDegLat

        val segLenSq = sx * sx + sy * sy
        if (segLenSq <= SEGMENT_EPSILON_SQ) {
            return haversineMeters(point, start)
        }

        val t = ((px * sx + py * sy) / segLenSq).coerceIn(0.0, 1.0)
        val projected = GeoPoint(
            lat = start.lat + t * (end.lat - start.lat),
            lng = start.lng + t * (end.lng - start.lng)
        )
        return haversineMeters(point, projected)
    }

    /**
     * Distancia mínima en metros desde [point] hasta cualquier segmento de [polyline].
     * Retorna [Double.POSITIVE_INFINITY] si la polilínea está vacía.
     */
    fun pointToPolylineDistanceMeters(
        point: GeoPoint,
        polyline: List<GeoPoint>
    ): Double {
        if (polyline.isEmpty()) return Double.POSITIVE_INFINITY
        if (polyline.size == 1) return haversineMeters(point, polyline.first())

        var minDistance = Double.POSITIVE_INFINITY
        for (i in 0 until polyline.lastIndex) {
            val segmentDistance = pointToSegmentDistanceMeters(point, polyline[i], polyline[i + 1])
            if (segmentDistance < minDistance) {
                minDistance = segmentDistance
            }
        }
        return minDistance
    }
}
