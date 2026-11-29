package com.vanvault.android.data.navigation

import com.vanvault.android.domain.model.GeoPoint
import com.vanvault.android.domain.navigation.CalculatedRoute
import com.vanvault.android.domain.navigation.GeoMath
import com.vanvault.android.domain.navigation.ManeuverDirection
import com.vanvault.android.domain.navigation.NavigationManeuverStep
import com.vanvault.android.domain.navigation.RouteProvider
import com.vanvault.android.domain.navigation.RouteRenderMode
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Estrategia de respaldo para zonas sin vías cartografiadas en OpenStreetMap o sin conectividad
 * con OSRM: traza un vector directo entre [origin] y [destination] en modo
 * [RouteRenderMode.DIRECT_UNMAPPED].
 */
@Singleton
class DirectUnmappedRouteProvider @Inject constructor() : RouteProvider {

    override suspend fun calculateRoute(
        origin: GeoPoint,
        destination: GeoPoint
    ): CalculatedRoute? {
        if (!GeoMath.isValidCoordinate(origin) || !GeoMath.isValidCoordinate(destination)) {
            return null
        }

        val directDistance = GeoMath.haversineMeters(origin, destination)
        val estimatedDurationSeconds = (directDistance / URBAN_AVERAGE_SPEED_MPS).coerceAtLeast(MIN_DURATION_SECONDS)

        return CalculatedRoute(
            origin = origin,
            destination = destination,
            mode = RouteRenderMode.DIRECT_UNMAPPED,
            roadPoints = emptyList(),
            unmappedTailPoints = listOf(origin, destination),
            totalDistanceMeters = directDistance,
            totalDurationSeconds = estimatedDurationSeconds,
            steps = listOf(
                NavigationManeuverStep(
                    direction = ManeuverDirection.ARRIVE,
                    instructionEs = INSTRUCTION_ES,
                    instructionEn = INSTRUCTION_EN,
                    streetName = "",
                    distanceMeters = directDistance,
                    durationSeconds = estimatedDurationSeconds,
                    location = destination
                )
            ),
            snappedDestinationGapMeters = directDistance
        )
    }

    companion object {
        private const val URBAN_AVERAGE_SPEED_MPS = 8.33
        private const val MIN_DURATION_SECONDS = 60.0
        private const val INSTRUCTION_ES =
            "Dirígete al marcador exacto del cliente (zona sin ruta cartografiada)"
        private const val INSTRUCTION_EN =
            "Head toward exact client pin (unmapped zone)"
    }
}
