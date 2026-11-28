package com.vanvault.android.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.vanvault.android.domain.model.GeoPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Servicio de geolocalización de VanVault respaldado por Google Play Services
 * ([FusedLocationProviderClient]).
 *
 * Encapsula la verificación de permisos de ubicación, la obtención puntual de
 * coordenadas con respaldo en última posición conocida y el flujo continuo
 * para seguimiento en tiempo real de técnicos en ruta.
 */
@Singleton
class LocationService @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val fusedLocationClient: FusedLocationProviderClient by lazy {
        LocationServices.getFusedLocationProviderClient(context)
    }

    /**
     * Indica si la aplicación cuenta con permiso de ubicación precisa o aproximada.
     */
    fun hasLocationPermission(): Boolean {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return hasFine || hasCoarse
    }

    /**
     * Obtiene la ubicación actual con [Priority.PRIORITY_HIGH_ACCURACY] y usa
     * [FusedLocationProviderClient.getLastLocation] como respaldo si la lectura
     * fresca expira o no devuelve coordenadas.
     *
     * Devuelve `null` de forma segura cuando faltan permisos o ocurre un error.
     */
    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(): GeoPoint? {
        if (!hasLocationPermission()) return null

        val freshLocation: Location? = try {
            withTimeoutOrNull(CURRENT_LOCATION_TIMEOUT_MS) {
                fusedLocationClient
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

        if (freshLocation != null) {
            return freshLocation.toGeoPoint()
        }

        val fallbackLocation: Location? = try {
            fusedLocationClient.lastLocation.await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: SecurityException) {
            null
        } catch (_: Exception) {
            null
        }

        return fallbackLocation?.toGeoPoint()
    }

    /**
     * Emite actualizaciones continuas de ubicación como un [Flow] frío de [GeoPoint].
     *
     * Si no existen permisos concedidos, el flujo se cierra limpiamente sin emitir
     * excepciones. Al cancelarse el colector, remueve automáticamente el
     * [LocationCallback] en [awaitClose].
     */
    @SuppressLint("MissingPermission")
    fun startLocationUpdates(intervalMs: Long = DEFAULT_UPDATE_INTERVAL_MS): Flow<GeoPoint> =
        callbackFlow {
            if (!hasLocationPermission()) {
                close()
                return@callbackFlow
            }

            val safeIntervalMs = intervalMs.coerceAtLeast(MIN_ALLOWED_INTERVAL_MS)
            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, safeIntervalMs)
                .setMinUpdateIntervalMillis((safeIntervalMs / 2L).coerceAtLeast(MIN_FASTEST_INTERVAL_MS))
                .build()

            val callback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    val location = result.lastLocation ?: return
                    trySend(location.toGeoPoint())
                }
            }

            try {
                fusedLocationClient
                    .requestLocationUpdates(request, callback, Looper.getMainLooper())
                    .addOnFailureListener {
                        close()
                    }
            } catch (_: SecurityException) {
                close()
                return@callbackFlow
            } catch (_: Exception) {
                close()
                return@callbackFlow
            }

            awaitClose {
                fusedLocationClient.removeLocationUpdates(callback)
            }
        }

    private fun Location.toGeoPoint(): GeoPoint = GeoPoint(
        lat = latitude,
        lng = longitude,
        updatedAt = time.takeIf { it > 0L } ?: System.currentTimeMillis()
    )

    companion object {
        private const val DEFAULT_UPDATE_INTERVAL_MS = 10_000L
        private const val MIN_ALLOWED_INTERVAL_MS = 1_000L
        private const val MIN_FASTEST_INTERVAL_MS = 500L
        private const val CURRENT_LOCATION_TIMEOUT_MS = 10_000L
    }
}
