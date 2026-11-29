package com.vanvault.android.data.navigation

import com.vanvault.android.domain.model.GeoPoint
import com.vanvault.android.domain.navigation.CalculatedRoute
import com.vanvault.android.domain.navigation.GeoMath
import com.vanvault.android.domain.navigation.RouteProvider
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Proveedor compuesto (patrón Composite + Strategy) que prioriza rutas viales OSRM sobre
 * OpenStreetMap y recurre limpiamente a [DirectUnmappedRouteProvider] cuando OSRM no puede
 * resolver la ruta (zonas rurales/barrios sin cartografía vial o fallos de red).
 */
@Singleton
class HybridRouteProvider internal constructor(
    private val primaryProvider: RouteProvider,
    private val fallbackProvider: RouteProvider
) : RouteProvider {

    @Inject
    constructor(
        osrmRouteProvider: OsrmRouteProvider,
        directUnmappedRouteProvider: DirectUnmappedRouteProvider
    ) : this(
        primaryProvider = osrmRouteProvider,
        fallbackProvider = directUnmappedRouteProvider
    )

    override suspend fun calculateRoute(
        origin: GeoPoint,
        destination: GeoPoint
    ): CalculatedRoute? {
        if (!GeoMath.isValidCoordinate(origin) || !GeoMath.isValidCoordinate(destination)) {
            return null
        }

        val osrmRoute = try {
            primaryProvider.calculateRoute(origin, destination)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

        return osrmRoute ?: fallbackProvider.calculateRoute(origin, destination)
    }
}
