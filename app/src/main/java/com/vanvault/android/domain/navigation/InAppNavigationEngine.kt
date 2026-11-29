package com.vanvault.android.domain.navigation

import com.vanvault.android.domain.model.GeoPoint
import kotlin.math.roundToInt

/**
 * Motor puro de navegación visual in-app (patrones State y Observer).
 *
 * No posee dependencias de Android ni de red: procesa rutas calculadas y lecturas GPS
 * para producir instantáneas [NavigationSnapshot] deterministas y 100 % verificables
 * mediante pruebas unitarias.
 */
class InAppNavigationEngine(
    private val offRouteThresholdMeters: Double = 45.0,
    private val rerouteCooldownMs: Long = 12_000L,
    private val arrivalThresholdMeters: Double = 35.0,
    private val stepAdvanceThresholdMeters: Double = 30.0
) {

    private var snapshot: NavigationSnapshot = NavigationSnapshot()
    private var lastRerouteAtMs: Long? = null

    /**
     * Devuelve la instantánea actual del estado de navegación.
     */
    fun currentSnapshot(): NavigationSnapshot = snapshot

    /**
     * Reinicia el motor al estado inicial [NavigationPhase.IDLE].
     */
    fun reset(): NavigationSnapshot {
        lastRerouteAtMs = null
        snapshot = NavigationSnapshot()
        return snapshot
    }

    /**
     * Transiciona el motor a cálculo inicial ([NavigationPhase.CALCULATING]) o recálculo
     * ([NavigationPhase.REROUTING]), conservando la ruta activa durante el recálculo para
     * mantener el mapa utilizable mientras llega la nueva ruta.
     */
    fun onRouteCalculating(isReroute: Boolean = false): NavigationSnapshot {
        snapshot = if (isReroute && snapshot.activeRoute != null) {
            snapshot.copy(
                phase = NavigationPhase.REROUTING,
                shouldTriggerReroute = false
            )
        } else {
            NavigationSnapshot(
                phase = if (isReroute) NavigationPhase.REROUTING else NavigationPhase.CALCULATING
            )
        }
        return snapshot
    }

    /**
     * Carga una nueva [CalculatedRoute] activa, selecciona el paso inicial visible,
     * reinicia banderas de desvío y establece la ventana de enfriamiento para recálculo.
     */
    fun onRouteLoaded(
        route: CalculatedRoute,
        nowMs: Long = System.currentTimeMillis()
    ): NavigationSnapshot {
        val initialStepIndex = if (
            route.steps.size > 1 &&
            route.steps.first().direction == ManeuverDirection.START
        ) {
            1
        } else {
            0
        }

        val currentManeuver = route.steps.getOrNull(initialStepIndex)
        val initialDistanceToNext = when {
            route.mode == RouteRenderMode.DIRECT_UNMAPPED -> route.totalDistanceMeters
            initialStepIndex == 1 &&
                route.steps.first().direction == ManeuverDirection.START &&
                route.steps.first().distanceMeters > 0.0 -> route.steps.first().distanceMeters
            currentManeuver != null -> GeoMath.haversineMeters(route.origin, currentManeuver.location)
            else -> route.totalDistanceMeters
        }

        val initialDurationSeconds = route.totalDurationSeconds
            .takeIf { it.isFinite() && it >= 0.0 }
            ?.roundToInt()
            ?.coerceAtLeast(if (route.totalDistanceMeters > 0.0) 1 else 0)
            ?: estimateDurationSeconds(route.totalDistanceMeters)

        val phase = if (route.mode == RouteRenderMode.DIRECT_UNMAPPED) {
            NavigationPhase.UNMAPPED_DIRECT
        } else {
            NavigationPhase.NAVIGATING
        }

        lastRerouteAtMs = nowMs
        snapshot = NavigationSnapshot(
            phase = phase,
            activeRoute = route,
            currentStepIndex = initialStepIndex,
            currentManeuver = currentManeuver,
            distanceToNextManeuverMeters = initialDistanceToNext,
            remainingDistanceMeters = route.totalDistanceMeters.coerceAtLeast(0.0),
            remainingDurationSeconds = initialDurationSeconds,
            isOffRoute = false,
            shouldTriggerReroute = false,
            isUnmappedZone = route.isUnmappedZone
        )
        return snapshot
    }

    /**
     * Procesa una nueva lectura GPS [currentLocation] y actualiza fase, paso activo,
     * distancia/ETA restantes, desvío fuera de ruta y disparo controlado de recálculo.
     */
    fun onLocationUpdate(
        currentLocation: GeoPoint,
        nowMs: Long = System.currentTimeMillis()
    ): NavigationSnapshot {
        val route = snapshot.activeRoute ?: return snapshot
        if (!GeoMath.isValidCoordinate(currentLocation)) return snapshot

        val distanceToDestination = GeoMath.haversineMeters(currentLocation, route.destination)

        if (distanceToDestination <= arrivalThresholdMeters) {
            val arriveIndex = route.steps.indexOfLast { it.direction == ManeuverDirection.ARRIVE }
                .takeIf { it >= 0 }
                ?: route.steps.lastIndex.coerceAtLeast(0)
            val arriveStep = route.steps.getOrNull(arriveIndex)

            snapshot = NavigationSnapshot(
                phase = NavigationPhase.ARRIVED,
                activeRoute = route,
                currentStepIndex = arriveIndex,
                currentManeuver = arriveStep,
                distanceToNextManeuverMeters = distanceToDestination,
                remainingDistanceMeters = distanceToDestination,
                remainingDurationSeconds = 0,
                isOffRoute = false,
                shouldTriggerReroute = false,
                isUnmappedZone = route.isUnmappedZone
            )
            return snapshot
        }

        if (route.mode == RouteRenderMode.DIRECT_UNMAPPED) {
            val estimatedSeconds = (distanceToDestination / URBAN_AVERAGE_SPEED_MPS)
                .toInt()
                .coerceAtLeast(1)
            val directStep = route.steps.firstOrNull()
            snapshot = NavigationSnapshot(
                phase = NavigationPhase.UNMAPPED_DIRECT,
                activeRoute = route,
                currentStepIndex = 0,
                currentManeuver = directStep,
                distanceToNextManeuverMeters = distanceToDestination,
                remainingDistanceMeters = distanceToDestination,
                remainingDurationSeconds = estimatedSeconds,
                isOffRoute = false,
                shouldTriggerReroute = false,
                isUnmappedZone = true
            )
            return snapshot
        }

        val minDistToRoad = GeoMath.pointToPolylineDistanceMeters(currentLocation, route.roadPoints)
        val minDistToTail = if (route.unmappedTailPoints.size >= 2) {
            GeoMath.pointToPolylineDistanceMeters(currentLocation, route.unmappedTailPoints)
        } else {
            Double.POSITIVE_INFINITY
        }
        val effectiveDeviation = minOf(minDistToRoad, minDistToTail)
        val isOffRoute = effectiveDeviation > offRouteThresholdMeters

        val cooldownElapsed = lastRerouteAtMs?.let { (nowMs - it) >= rerouteCooldownMs } ?: true
        val canReroute = isOffRoute && cooldownElapsed

        val stepIdx = advanceStepIndex(currentLocation, route, snapshot.currentStepIndex)
        val currentManeuver = route.steps.getOrNull(stepIdx)
        val distanceToNextManeuver = currentManeuver?.let {
            GeoMath.haversineMeters(currentLocation, it.location)
        }

        val (remainingDistance, remainingDuration) = computeRemainingMetrics(
            route = route,
            stepIdx = stepIdx,
            distanceToNextManeuver = distanceToNextManeuver,
            distanceToDestination = distanceToDestination
        )

        val nextPhase = if (isOffRoute && snapshot.phase == NavigationPhase.REROUTING) {
            NavigationPhase.REROUTING
        } else {
            NavigationPhase.NAVIGATING
        }

        snapshot = NavigationSnapshot(
            phase = nextPhase,
            activeRoute = route,
            currentStepIndex = stepIdx,
            currentManeuver = currentManeuver,
            distanceToNextManeuverMeters = distanceToNextManeuver,
            remainingDistanceMeters = remainingDistance,
            remainingDurationSeconds = remainingDuration,
            isOffRoute = isOffRoute,
            shouldTriggerReroute = canReroute,
            isUnmappedZone = route.isUnmappedZone
        )
        return snapshot
    }

    /**
     * Registra el instante en que el llamador disparó un recálculo de ruta para activar
     * el enfriamiento ([rerouteCooldownMs]) y evitar solicitudes repetitivas.
     */
    fun markRerouteTriggered(nowMs: Long = System.currentTimeMillis()): NavigationSnapshot {
        lastRerouteAtMs = nowMs
        snapshot = snapshot.copy(
            phase = NavigationPhase.REROUTING,
            shouldTriggerReroute = false
        )
        return snapshot
    }

    private fun advanceStepIndex(
        currentLocation: GeoPoint,
        route: CalculatedRoute,
        currentIndex: Int
    ): Int {
        if (route.steps.isEmpty()) return 0

        var idx = currentIndex.coerceIn(0, route.steps.lastIndex)

        while (idx < route.steps.lastIndex &&
            GeoMath.haversineMeters(currentLocation, route.steps[idx].location) <= stepAdvanceThresholdMeters
        ) {
            idx++
        }

        // Si un salto GPS omitió un vértice intermedio pero ya alcanzó un paso posterior, avanzar hasta ese tramo.
        if (idx < route.steps.lastIndex) {
            var matchedLaterIndex = -1
            for (candidate in (idx + 1)..route.steps.lastIndex) {
                if (GeoMath.haversineMeters(currentLocation, route.steps[candidate].location) <= stepAdvanceThresholdMeters) {
                    matchedLaterIndex = candidate
                }
            }
            if (matchedLaterIndex != -1) {
                idx = if (matchedLaterIndex < route.steps.lastIndex) {
                    matchedLaterIndex + 1
                } else {
                    matchedLaterIndex
                }
                while (idx < route.steps.lastIndex &&
                    GeoMath.haversineMeters(currentLocation, route.steps[idx].location) <= stepAdvanceThresholdMeters
                ) {
                    idx++
                }
            }
        }

        return idx
    }

    private fun computeRemainingMetrics(
        route: CalculatedRoute,
        stepIdx: Int,
        distanceToNextManeuver: Double?,
        distanceToDestination: Double
    ): Pair<Double, Int> {
        val distToNext = distanceToNextManeuver ?: distanceToDestination

        var subsequentDistance = 0.0
        var subsequentDuration = 0.0
        if (route.steps.isNotEmpty() && stepIdx < route.steps.lastIndex) {
            for (i in stepIdx until route.steps.lastIndex) {
                val step = route.steps[i]
                if (step.distanceMeters.isFinite() && step.distanceMeters > 0.0) {
                    subsequentDistance += step.distanceMeters
                }
                if (step.durationSeconds.isFinite() && step.durationSeconds > 0.0) {
                    subsequentDuration += step.durationSeconds
                }
            }
        }

        val rawRemainingDistance = distToNext + subsequentDistance
        val remainingDistance = maxOf(rawRemainingDistance, distanceToDestination)

        val avgSpeedMps = if (route.totalDistanceMeters > 0.0 && route.totalDurationSeconds > 0.0) {
            (route.totalDistanceMeters / route.totalDurationSeconds).coerceIn(MIN_SPEED_MPS, MAX_SPEED_MPS)
        } else {
            URBAN_AVERAGE_SPEED_MPS
        }

        val durationToNext = distToNext / avgSpeedMps
        val rawRemainingDuration = durationToNext + subsequentDuration
        val floorDuration = distanceToDestination / avgSpeedMps
        val remainingDurationSeconds = maxOf(rawRemainingDuration, floorDuration)
            .roundToInt()
            .coerceAtLeast(1)

        return remainingDistance to remainingDurationSeconds
    }

    private fun estimateDurationSeconds(distanceMeters: Double): Int {
        if (!distanceMeters.isFinite() || distanceMeters <= 0.0) return 0
        return (distanceMeters / URBAN_AVERAGE_SPEED_MPS).roundToInt().coerceAtLeast(1)
    }

    companion object {
        private const val URBAN_AVERAGE_SPEED_MPS = 8.33
        private const val MIN_SPEED_MPS = 2.0
        private const val MAX_SPEED_MPS = 35.0
    }
}
