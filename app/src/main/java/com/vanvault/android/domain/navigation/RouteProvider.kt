package com.vanvault.android.domain.navigation

import com.vanvault.android.domain.model.GeoPoint

/**
 * Estrategia de cálculo de rutas (patrón Strategy) para la navegación 100 % in-app.
 */
interface RouteProvider {
    suspend fun calculateRoute(origin: GeoPoint, destination: GeoPoint): CalculatedRoute?
}

/**
 * Estrategia de geocodificación de direcciones en Colombia a coordenadas geográficas.
 */
interface AddressGeocoder {
    suspend fun geocodeColombiaAddress(address: String, neighborhood: String = ""): GeoPoint?
}
