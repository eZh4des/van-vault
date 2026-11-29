package com.vanvault.android.domain.navigation

import com.vanvault.android.data.navigation.DirectUnmappedRouteProvider
import com.vanvault.android.data.navigation.HybridRouteProvider
import com.vanvault.android.data.navigation.NominatimAddressGeocoder
import com.vanvault.android.data.navigation.OsrmRouteProvider
import com.vanvault.android.domain.model.GeoPoint
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas unitarias puras (JVM) para:
 *  - [GeoMath] (validación, Haversine, proyección punto-segmento y punto-polilínea)
 *  - [OsrmRouteProvider.parseOsrmJson] (`ROAD_ONLY` y `ROAD_WITH_UNMAPPED_TAIL`)
 *  - [DirectUnmappedRouteProvider], [HybridRouteProvider] y [NominatimAddressGeocoder]
 *  - [InAppNavigationEngine] (ciclo de vida, progresión de pasos, desvío, cooldown y llegada)
 */
class InAppNavigationEngineTest {

    // ----- GeoMath -----

    @Test
    fun `isValidCoordinate rejects null, zero sentinel, NaN, infinity and out-of-range`() {
        assertFalse(GeoMath.isValidCoordinate(null))
        assertFalse(GeoMath.isValidCoordinate(GeoPoint(0.0, 0.0)))
        assertFalse(GeoMath.isValidCoordinate(GeoPoint(Double.NaN, -74.06)))
        assertFalse(GeoMath.isValidCoordinate(GeoPoint(4.65, Double.POSITIVE_INFINITY)))
        assertFalse(GeoMath.isValidCoordinate(GeoPoint(91.0, -74.06)))
        assertFalse(GeoMath.isValidCoordinate(GeoPoint(-90.5, -74.06)))
        assertFalse(GeoMath.isValidCoordinate(GeoPoint(4.65, 181.0)))
        assertFalse(GeoMath.isValidCoordinate(GeoPoint(4.65, -181.0)))

        assertTrue(GeoMath.isValidCoordinate(GeoPoint(4.6500, -74.0600)))
    }

    @Test
    fun `haversineMeters computes accurate spherical distances`() {
        val origin = GeoPoint(4.6500, -74.0600)
        assertEquals(0.0, GeoMath.haversineMeters(origin, origin), 0.001)

        // 0.001 grados de latitud equivale aproximadamente a 111.19 m.
        val north = GeoPoint(4.6510, -74.0600)
        assertEquals(111.19, GeoMath.haversineMeters(origin, north), 1.5)

        // 0.001 grados de longitud a lat 4.65° equivale aproximadamente a 110.83 m.
        val east = GeoPoint(4.6500, -74.0590)
        assertEquals(110.83, GeoMath.haversineMeters(origin, east), 1.5)
    }

    @Test
    fun `pointToSegmentDistanceMeters projects onto midpoint, clamps endpoints and handles degenerate segment`() {
        val start = GeoPoint(4.6500, -74.0600)
        val end = GeoPoint(4.6500, -74.0500)

        // Punto exactamente sobre el segmento.
        val onSegment = GeoPoint(4.6500, -74.0550)
        assertTrue(GeoMath.pointToSegmentDistanceMeters(onSegment, start, end) < 0.5)

        // Punto desplazado 0.0005° (~55.6 m) al norte del punto medio.
        val northOfMidpoint = GeoPoint(4.6505, -74.0550)
        assertEquals(55.6, GeoMath.pointToSegmentDistanceMeters(northOfMidpoint, start, end), 1.5)

        // Punto más allá del extremo inicial -> distancia al vértice start.
        val beyondStart = GeoPoint(4.6500, -74.0610)
        assertEquals(
            GeoMath.haversineMeters(beyondStart, start),
            GeoMath.pointToSegmentDistanceMeters(beyondStart, start, end),
            0.5
        )

        // Punto más allá del extremo final -> distancia al vértice end.
        val beyondEnd = GeoPoint(4.6500, -74.0490)
        assertEquals(
            GeoMath.haversineMeters(beyondEnd, end),
            GeoMath.pointToSegmentDistanceMeters(beyondEnd, start, end),
            0.5
        )

        // Segmento degenerado (longitud cero).
        assertEquals(
            GeoMath.haversineMeters(northOfMidpoint, start),
            GeoMath.pointToSegmentDistanceMeters(northOfMidpoint, start, start),
            0.5
        )
    }

    @Test
    fun `pointToPolylineDistanceMeters returns nearest segment distance and handles empty or single point`() {
        val probe = GeoPoint(4.6525, -74.0548)
        assertEquals(Double.POSITIVE_INFINITY, GeoMath.pointToPolylineDistanceMeters(probe, emptyList()), 0.0)

        val single = listOf(GeoPoint(4.6500, -74.0600))
        assertEquals(
            GeoMath.haversineMeters(probe, single.first()),
            GeoMath.pointToPolylineDistanceMeters(probe, single),
            0.5
        )

        // Polilínea en L: horizontal hacia el este y luego vertical hacia el norte.
        val polyline = listOf(
            GeoPoint(4.6500, -74.0600),
            GeoPoint(4.6500, -74.0550),
            GeoPoint(4.6550, -74.0550)
        )
        // probe está a 0.0002° (~22.17 m) al este del segundo tramo.
        assertEquals(22.17, GeoMath.pointToPolylineDistanceMeters(probe, polyline), 1.5)
    }

    // ----- OsrmRouteProvider JSON parsing -----

    @Test
    fun `osrm parseOsrmJson parses normal ROAD_ONLY route with Spanish and English instructions`() {
        val provider = OsrmRouteProvider()
        val origin = GeoPoint(4.6500, -74.0600)
        val destination = GeoPoint(4.6540, -74.0550)

        val osrmJson = """
            {
              "code": "Ok",
              "routes": [
                {
                  "distance": 750.0,
                  "duration": 95.0,
                  "geometry": {
                    "type": "LineString",
                    "coordinates": [
                      [-74.0600, 4.6500],
                      [-74.0575, 4.6500],
                      [-74.0550, 4.6520],
                      [-74.0550, 4.6540]
                    ]
                  },
                  "legs": [
                    {
                      "steps": [
                        {
                          "distance": 280.0,
                          "duration": 35.0,
                          "name": "Calle 10",
                          "maneuver": {
                            "type": "depart",
                            "location": [-74.0600, 4.6500]
                          }
                        },
                        {
                          "distance": 250.0,
                          "duration": 30.0,
                          "name": "Carrera 7",
                          "maneuver": {
                            "type": "turn",
                            "modifier": "right",
                            "location": [-74.0575, 4.6500]
                          }
                        },
                        {
                          "distance": 220.0,
                          "duration": 30.0,
                          "name": "Avenida Boyacá",
                          "maneuver": {
                            "type": "roundabout",
                            "exit": 2,
                            "location": [-74.0550, 4.6520]
                          }
                        },
                        {
                          "distance": 0.0,
                          "duration": 0.0,
                          "name": "",
                          "maneuver": {
                            "type": "arrive",
                            "location": [-74.0550, 4.6540]
                          }
                        }
                      ]
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val route = provider.parseOsrmJson(osrmJson, origin, destination)
        assertNotNull(route)
        route!!

        assertEquals(RouteRenderMode.ROAD_ONLY, route.mode)
        assertFalse(route.isUnmappedZone)
        assertTrue(route.unmappedTailPoints.isEmpty())
        assertEquals(4, route.roadPoints.size)
        assertEquals(4.6500, route.roadPoints[0].lat, 1e-6)
        assertEquals(-74.0600, route.roadPoints[0].lng, 1e-6)
        assertEquals(750.0, route.totalDistanceMeters, 0.01)
        assertEquals(95.0, route.totalDurationSeconds, 0.01)
        assertTrue(route.snappedDestinationGapMeters < 5.0)

        assertEquals(4, route.steps.size)
        assertEquals(ManeuverDirection.START, route.steps[0].direction)
        assertEquals("Inicia por Calle 10", route.steps[0].instructionEs)
        assertEquals("Head along Calle 10", route.steps[0].instructionEn)

        assertEquals(ManeuverDirection.RIGHT, route.steps[1].direction)
        assertEquals("Gira a la derecha en Carrera 7", route.steps[1].instructionEs)
        assertEquals("Turn right onto Carrera 7", route.steps[1].instructionEn)

        assertEquals(ManeuverDirection.ROUNDABOUT, route.steps[2].direction)
        assertEquals("Toma la glorieta (salida 2) hacia Avenida Boyacá", route.steps[2].instructionEs)
        assertEquals("Take the roundabout (exit 2) onto Avenida Boyacá", route.steps[2].instructionEn)

        assertEquals(ManeuverDirection.ARRIVE, route.steps[3].direction)
        assertEquals("Has llegado a tu destino", route.steps[3].instructionEs)
        assertEquals("You have arrived at your destination", route.steps[3].instructionEn)
    }

    @Test
    fun `osrm parseOsrmJson detects unmapped tail when snapped road end is over 45m from destination`() {
        val provider = OsrmRouteProvider()
        val origin = GeoPoint(4.6500, -74.0600)
        val snappedEnd = GeoPoint(4.6550, -74.0600)
        // Destino ~200 m al norte del último punto cartografiado.
        val clientPin = GeoPoint(4.6568, -74.0600)

        val osrmJson = """
            {
              "code": "Ok",
              "routes": [
                {
                  "distance": 555.0,
                  "duration": 70.0,
                  "geometry": {
                    "type": "LineString",
                    "coordinates": [
                      [-74.0600, 4.6500],
                      [-74.0600, 4.6550]
                    ]
                  },
                  "legs": [
                    {
                      "steps": [
                        {
                          "distance": 555.0,
                          "duration": 70.0,
                          "name": "Vía Veredal",
                          "maneuver": {
                            "type": "depart",
                            "location": [-74.0600, 4.6500]
                          }
                        },
                        {
                          "distance": 0.0,
                          "duration": 0.0,
                          "name": "Vía Veredal",
                          "maneuver": {
                            "type": "arrive",
                            "location": [-74.0600, 4.6550]
                          }
                        }
                      ]
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val route = provider.parseOsrmJson(osrmJson, origin, clientPin)
        assertNotNull(route)
        route!!

        val expectedGap = GeoMath.haversineMeters(snappedEnd, clientPin)
        assertTrue(expectedGap > 190.0)
        assertEquals(RouteRenderMode.ROAD_WITH_UNMAPPED_TAIL, route.mode)
        assertTrue(route.isUnmappedZone)
        assertEquals(expectedGap, route.snappedDestinationGapMeters, 0.5)
        assertEquals(listOf(snappedEnd, clientPin), route.unmappedTailPoints)
        assertEquals(555.0 + expectedGap, route.totalDistanceMeters, 0.5)
        assertTrue(route.totalDurationSeconds > 70.0)

        val finalStep = route.steps.last()
        assertEquals(ManeuverDirection.ARRIVE, finalStep.direction)
        assertEquals(
            "Zona sin vía cartografiada · Avanza hacia el marcador del cliente",
            finalStep.instructionEs
        )
        assertEquals(clientPin, finalStep.location)
    }

    @Test
    fun `osrm parseOsrmJson returns null for malformed JSON or NoRoute`() {
        val provider = OsrmRouteProvider()
        val origin = GeoPoint(4.6500, -74.0600)
        val destination = GeoPoint(4.6550, -74.0550)

        assertNull(provider.parseOsrmJson("", origin, destination))
        assertNull(provider.parseOsrmJson("{invalid-json", origin, destination))
        assertNull(provider.parseOsrmJson("""{"code":"NoRoute","routes":[]}""", origin, destination))
    }

    // ----- DirectUnmappedRouteProvider & HybridRouteProvider -----

    @Test
    fun `directUnmappedRouteProvider builds DIRECT_UNMAPPED route and rejects invalid coords`() = runBlocking {
        val provider = DirectUnmappedRouteProvider()
        val origin = GeoPoint(4.6500, -74.0600)
        val destination = GeoPoint(4.6520, -74.0600)

        val route = provider.calculateRoute(origin, destination)
        assertNotNull(route)
        route!!

        assertEquals(RouteRenderMode.DIRECT_UNMAPPED, route.mode)
        assertTrue(route.isUnmappedZone)
        assertTrue(route.roadPoints.isEmpty())
        assertEquals(listOf(origin, destination), route.unmappedTailPoints)
        assertEquals(GeoMath.haversineMeters(origin, destination), route.totalDistanceMeters, 0.1)
        assertEquals(route.totalDistanceMeters, route.snappedDestinationGapMeters, 0.1)
        assertTrue(route.totalDurationSeconds >= 60.0)
        assertEquals(1, route.steps.size)
        assertEquals(ManeuverDirection.ARRIVE, route.steps.first().direction)
        assertEquals(
            "Dirígete al marcador exacto del cliente (zona sin ruta cartografiada)",
            route.steps.first().instructionEs
        )
        assertEquals(
            "Head toward exact client pin (unmapped zone)",
            route.steps.first().instructionEn
        )

        assertNull(provider.calculateRoute(GeoPoint(0.0, 0.0), destination))
    }

    @Test
    fun `hybridRouteProvider falls back to DirectUnmappedRouteProvider when primary returns null or throws`() =
        runBlocking {
            val origin = GeoPoint(4.6500, -74.0600)
            val destination = GeoPoint(4.6600, -74.0600)
            val directFallback = DirectUnmappedRouteProvider()

            // Caso 1: OSRM devuelve null -> fallback directo.
            val nullPrimary = object : RouteProvider {
                override suspend fun calculateRoute(origin: GeoPoint, destination: GeoPoint): CalculatedRoute? = null
            }
            val hybridFromNull = HybridRouteProvider(nullPrimary, directFallback)
            val fallbackRoute1 = hybridFromNull.calculateRoute(origin, destination)
            assertNotNull(fallbackRoute1)
            assertEquals(RouteRenderMode.DIRECT_UNMAPPED, fallbackRoute1!!.mode)

            // Caso 2: OSRM lanza excepción -> fallback directo sin propagar fallo.
            val throwingPrimary = object : RouteProvider {
                override suspend fun calculateRoute(origin: GeoPoint, destination: GeoPoint): CalculatedRoute? {
                    throw IllegalStateException("OSRM unreachable")
                }
            }
            val hybridFromError = HybridRouteProvider(throwingPrimary, directFallback)
            val fallbackRoute2 = hybridFromError.calculateRoute(origin, destination)
            assertNotNull(fallbackRoute2)
            assertEquals(RouteRenderMode.DIRECT_UNMAPPED, fallbackRoute2!!.mode)

            // Caso 3: OSRM exitoso -> retorna ruta vial sin invocar fallback.
            val roadRoute = buildSampleRoadRoute()
            val okPrimary = object : RouteProvider {
                override suspend fun calculateRoute(origin: GeoPoint, destination: GeoPoint): CalculatedRoute = roadRoute
            }
            val hybridSuccess = HybridRouteProvider(okPrimary, directFallback)
            val primaryResult = hybridSuccess.calculateRoute(origin, destination)
            assertEquals(roadRoute, primaryResult)
        }

    @Test
    fun `nominatim parseNominatimJson parses coordinates and handles empty responses`() {
        val geocoder = NominatimAddressGeocoder()
        val validJson = """[{"lat":"4.7109886","lon":"-74.072092","display_name":"Bogotá, Colombia"}]"""

        val point = geocoder.parseNominatimJson(validJson)
        assertNotNull(point)
        assertEquals(4.7109886, point!!.lat, 1e-6)
        assertEquals(-74.072092, point.lng, 1e-6)

        assertNull(geocoder.parseNominatimJson("[]"))
        assertNull(geocoder.parseNominatimJson("not-json"))
    }

    // ----- InAppNavigationEngine -----

    @Test
    fun `engine progresses through steps and detects arrival within 35m`() {
        val engine = InAppNavigationEngine()
        assertEquals(NavigationPhase.IDLE, engine.currentSnapshot().phase)

        val calculating = engine.onRouteCalculating(isReroute = false)
        assertEquals(NavigationPhase.CALCULATING, calculating.phase)
        assertNull(calculating.activeRoute)

        val route = buildSampleRoadRoute()
        val loaded = engine.onRouteLoaded(route, nowMs = 1_000L)
        assertEquals(NavigationPhase.NAVIGATING, loaded.phase)
        assertEquals(1, loaded.currentStepIndex) // Omite START para mostrar la primera maniobra.
        assertEquals(ManeuverDirection.RIGHT, loaded.currentManeuver?.direction)
        assertFalse(loaded.isOffRoute)
        assertFalse(loaded.shouldTriggerReroute)
        assertFalse(loaded.isUnmappedZone)

        // A medio camino hacia el primer giro (~222 m antes de turn1).
        val midLeg1 = engine.onLocationUpdate(GeoPoint(4.6520, -74.0600), nowMs = 5_000L)
        assertEquals(NavigationPhase.NAVIGATING, midLeg1.phase)
        assertEquals(1, midLeg1.currentStepIndex)
        assertEquals(ManeuverDirection.RIGHT, midLeg1.currentManeuver?.direction)
        assertFalse(midLeg1.isOffRoute)
        assertNotNull(midLeg1.distanceToNextManeuverMeters)
        assertTrue(midLeg1.distanceToNextManeuverMeters!! in 200.0..240.0)

        // A ~22 m de turn1 (<= 30 m) -> avanza automáticamente al paso 2 (LEFT).
        val nearTurn1 = engine.onLocationUpdate(GeoPoint(4.6538, -74.0600), nowMs = 10_000L)
        assertEquals(2, nearTurn1.currentStepIndex)
        assertEquals(ManeuverDirection.LEFT, nearTurn1.currentManeuver?.direction)

        // A ~11 m de turn2 (<= 30 m) -> avanza al paso 3 (ARRIVE).
        val nearTurn2 = engine.onLocationUpdate(GeoPoint(4.6540, -74.0561), nowMs = 15_000L)
        assertEquals(3, nearTurn2.currentStepIndex)
        assertEquals(ManeuverDirection.ARRIVE, nearTurn2.currentManeuver?.direction)

        // A ~22 m del destino (<= 35 m) -> fase ARRIVED con 0s restantes.
        val arrived = engine.onLocationUpdate(GeoPoint(4.6568, -74.0560), nowMs = 20_000L)
        assertEquals(NavigationPhase.ARRIVED, arrived.phase)
        assertEquals(0, arrived.remainingDurationSeconds)
        assertFalse(arrived.isOffRoute)
        assertFalse(arrived.shouldTriggerReroute)
        assertEquals(ManeuverDirection.ARRIVE, arrived.currentManeuver?.direction)

        val reset = engine.reset()
        assertEquals(NavigationPhase.IDLE, reset.phase)
        assertNull(reset.activeRoute)
    }

    @Test
    fun `engine detects off-route over 45m and enforces 12s reroute cooldown without spam`() {
        val engine = InAppNavigationEngine()
        val route = buildSampleRoadRoute()
        engine.onRouteLoaded(route, nowMs = 1_000L)

        // Desvío leve de ~22 m (<= 45 m): sigue en ruta.
        val slightDrift = engine.onLocationUpdate(GeoPoint(4.6520, -74.0598), nowMs = 20_000L)
        assertFalse(slightDrift.isOffRoute)
        assertFalse(slightDrift.shouldTriggerReroute)

        // Desvío real de ~89 m al oeste (> 45 m) con cooldown cumplido (19 s >= 12 s).
        val offRoutePoint = GeoPoint(4.6520, -74.0608)
        val firstOffRoute = engine.onLocationUpdate(offRoutePoint, nowMs = 20_000L)
        assertTrue(firstOffRoute.isOffRoute)
        assertTrue(firstOffRoute.shouldTriggerReroute)

        // Llamador dispara recálculo -> entra en REROUTING conservando activeRoute y reinicia cooldown.
        val rerouting = engine.markRerouteTriggered(nowMs = 20_000L)
        assertEquals(NavigationPhase.REROUTING, rerouting.phase)
        assertFalse(rerouting.shouldTriggerReroute)
        assertNotNull(rerouting.activeRoute)

        // Actualizaciones dentro de los 12 s no deben disparar recálculo repetitivo.
        val duringCooldown1 = engine.onLocationUpdate(offRoutePoint, nowMs = 25_000L)
        assertTrue(duringCooldown1.isOffRoute)
        assertFalse(duringCooldown1.shouldTriggerReroute)

        val duringCooldown2 = engine.onLocationUpdate(offRoutePoint, nowMs = 31_999L)
        assertTrue(duringCooldown2.isOffRoute)
        assertFalse(duringCooldown2.shouldTriggerReroute)

        // Cumplidos exactamente 12 s -> habilita nuevo disparo de recálculo.
        val afterCooldown = engine.onLocationUpdate(offRoutePoint, nowMs = 32_000L)
        assertTrue(afterCooldown.isOffRoute)
        assertTrue(afterCooldown.shouldTriggerReroute)

        // onRouteCalculating(isReroute = true) mantiene la ruta previa visible en el mapa.
        val calculatingReroute = engine.onRouteCalculating(isReroute = true)
        assertEquals(NavigationPhase.REROUTING, calculatingReroute.phase)
        assertEquals(route, calculatingReroute.activeRoute)

        // Al volver sobre la vía, limpia offRoute y regresa a NAVIGATING.
        val backOnRoute = engine.onLocationUpdate(GeoPoint(4.6520, -74.0600), nowMs = 35_000L)
        assertFalse(backOnRoute.isOffRoute)
        assertFalse(backOnRoute.shouldTriggerReroute)
        assertEquals(NavigationPhase.NAVIGATING, backOnRoute.phase)
    }

    @Test
    fun `engine treats unmapped tail corridor as valid route without false off-route`() {
        val origin = GeoPoint(4.6500, -74.0600)
        val roadEnd = GeoPoint(4.6540, -74.0600)
        val destination = GeoPoint(4.6560, -74.0600) // 222 m al norte del fin de vía.

        val tailRoute = CalculatedRoute(
            origin = origin,
            destination = destination,
            mode = RouteRenderMode.ROAD_WITH_UNMAPPED_TAIL,
            roadPoints = listOf(origin, roadEnd),
            unmappedTailPoints = listOf(roadEnd, destination),
            totalDistanceMeters = 667.0,
            totalDurationSeconds = 80.0,
            steps = listOf(
                NavigationManeuverStep(
                    direction = ManeuverDirection.START,
                    instructionEs = "Inicia por Vía Rural",
                    instructionEn = "Head along Vía Rural",
                    streetName = "Vía Rural",
                    distanceMeters = 445.0,
                    durationSeconds = 53.0,
                    location = origin
                ),
                NavigationManeuverStep(
                    direction = ManeuverDirection.STRAIGHT,
                    instructionEs = "Fin de vía cartografiada · Continúa hacia el cliente",
                    instructionEn = "End of mapped road · Continue toward client",
                    streetName = "",
                    distanceMeters = 222.0,
                    durationSeconds = 27.0,
                    location = roadEnd
                ),
                NavigationManeuverStep(
                    direction = ManeuverDirection.ARRIVE,
                    instructionEs = "Zona sin vía cartografiada · Avanza hacia el marcador del cliente",
                    instructionEn = "Unmapped zone · Head toward the client marker",
                    streetName = "",
                    distanceMeters = 0.0,
                    durationSeconds = 0.0,
                    location = destination
                )
            ),
            snappedDestinationGapMeters = 222.0
        )

        val engine = InAppNavigationEngine()
        engine.onRouteLoaded(tailRoute, nowMs = 1_000L)

        // Técnico sobre el tramo punteado (111 m pasado roadEnd, pero 0 m respecto a unmappedTailPoints).
        val onUnmappedTail = engine.onLocationUpdate(GeoPoint(4.6550, -74.0600), nowMs = 30_000L)
        assertEquals(NavigationPhase.NAVIGATING, onUnmappedTail.phase)
        assertTrue(onUnmappedTail.isUnmappedZone)
        assertFalse(onUnmappedTail.isOffRoute)
        assertFalse(onUnmappedTail.shouldTriggerReroute)
    }

    @Test
    fun `engine in DIRECT_UNMAPPED mode never spams reroutes and still detects arrival`() = runBlocking {
        val origin = GeoPoint(4.6500, -74.0600)
        val destination = GeoPoint(4.6600, -74.0600)
        val directRoute = DirectUnmappedRouteProvider().calculateRoute(origin, destination)!!

        val engine = InAppNavigationEngine()
        val loaded = engine.onRouteLoaded(directRoute, nowMs = 1_000L)
        assertEquals(NavigationPhase.UNMAPPED_DIRECT, loaded.phase)
        assertTrue(loaded.isUnmappedZone)
        assertFalse(loaded.isOffRoute)
        assertFalse(loaded.shouldTriggerReroute)

        // Incluso desviado ~550 m al este de la línea recta, nunca dispara off-route ni reroute.
        val farOffLine = engine.onLocationUpdate(GeoPoint(4.6550, -74.0550), nowMs = 40_000L)
        assertEquals(NavigationPhase.UNMAPPED_DIRECT, farOffLine.phase)
        assertTrue(farOffLine.isUnmappedZone)
        assertFalse(farOffLine.isOffRoute)
        assertFalse(farOffLine.shouldTriggerReroute)
        assertNotNull(farOffLine.remainingDistanceMeters)
        assertTrue(farOffLine.remainingDistanceMeters!! > 500.0)
        assertNotNull(farOffLine.remainingDurationSeconds)
        assertTrue(farOffLine.remainingDurationSeconds!! >= 1)

        // Llegada dentro de <= 35 m del marcador del cliente.
        val arrived = engine.onLocationUpdate(GeoPoint(4.6598, -74.0600), nowMs = 80_000L)
        assertEquals(NavigationPhase.ARRIVED, arrived.phase)
        assertEquals(0, arrived.remainingDurationSeconds)
        assertFalse(arrived.isOffRoute)
        assertFalse(arrived.shouldTriggerReroute)
    }

    // ----- Helpers -----

    private fun buildSampleRoadRoute(): CalculatedRoute {
        val origin = GeoPoint(4.6500, -74.0600)
        val turn1 = GeoPoint(4.6540, -74.0600)      // ~445 m al norte
        val turn2 = GeoPoint(4.6540, -74.0560)      // ~443 m al este
        val destination = GeoPoint(4.6570, -74.0560) // ~334 m al norte

        return CalculatedRoute(
            origin = origin,
            destination = destination,
            mode = RouteRenderMode.ROAD_ONLY,
            roadPoints = listOf(origin, turn1, turn2, destination),
            unmappedTailPoints = emptyList(),
            totalDistanceMeters = 1222.0,
            totalDurationSeconds = 150.0,
            steps = listOf(
                NavigationManeuverStep(
                    direction = ManeuverDirection.START,
                    instructionEs = "Inicia por Carrera 7",
                    instructionEn = "Head along Carrera 7",
                    streetName = "Carrera 7",
                    distanceMeters = 445.0,
                    durationSeconds = 55.0,
                    location = origin
                ),
                NavigationManeuverStep(
                    direction = ManeuverDirection.RIGHT,
                    instructionEs = "Gira a la derecha en Calle 63",
                    instructionEn = "Turn right onto Calle 63",
                    streetName = "Calle 63",
                    distanceMeters = 443.0,
                    durationSeconds = 55.0,
                    location = turn1
                ),
                NavigationManeuverStep(
                    direction = ManeuverDirection.LEFT,
                    instructionEs = "Gira a la izquierda en Avenida Caracas",
                    instructionEn = "Turn left onto Avenida Caracas",
                    streetName = "Avenida Caracas",
                    distanceMeters = 334.0,
                    durationSeconds = 40.0,
                    location = turn2
                ),
                NavigationManeuverStep(
                    direction = ManeuverDirection.ARRIVE,
                    instructionEs = "Has llegado a tu destino",
                    instructionEn = "You have arrived at your destination",
                    streetName = "",
                    distanceMeters = 0.0,
                    durationSeconds = 0.0,
                    location = destination
                )
            ),
            snappedDestinationGapMeters = 0.0
        )
    }
}
