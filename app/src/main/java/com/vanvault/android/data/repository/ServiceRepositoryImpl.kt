package com.vanvault.android.data.repository

import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.vanvault.android.domain.model.GeoPoint
import com.vanvault.android.domain.model.ServiceOrder
import com.vanvault.android.domain.model.ServiceStatus
import com.vanvault.android.domain.repository.ServiceRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Implementación Firebase Realtime Database de [ServiceRepository].
 *
 * Rutas RTDB:
 *  - `services/{serviceId}` -> orden de servicio
 *  - `users/{uid}/location` -> `{ lat, lng, updatedAt }`
 *
 * Los registros reales almacenados en RTDB siempre tienen prioridad sobre
 * [sampleOrdersForDemo]. El fallback solo aplica si `services/` está vacío.
 */
@Singleton
class ServiceRepositoryImpl @Inject constructor(
    private val database: FirebaseDatabase
) : ServiceRepository {

    override fun observeServices(): Flow<List<ServiceOrder>> = callbackFlow {
        val ref = database.getReference(SERVICES_PATH)
        val listener = ref.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val realOrders = snapshot.children.mapNotNull { it.toServiceOrderOrNull() }
                val result = if (realOrders.isNotEmpty()) {
                    realOrders.sortedByDescending { it.createdAt }
                } else {
                    sampleOrdersForDemo()
                }
                trySend(result)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(sampleOrdersForDemo())
            }
        })
        awaitClose { ref.removeEventListener(listener) }
    }

    override suspend fun getServiceById(serviceId: String): ServiceOrder? {
        if (serviceId.isBlank()) return null
        return try {
            val snapshot = database.getReference(SERVICES_PATH).child(serviceId).get().await()
            snapshot.toServiceOrderOrNull()
                ?: sampleOrdersForDemo().firstOrNull { it.id == serviceId }
        } catch (e: Exception) {
            sampleOrdersForDemo().firstOrNull { it.id == serviceId }
        }
    }

    override suspend fun updateServiceStatus(
        serviceId: String,
        status: ServiceStatus,
        technicianId: String?,
        technicianName: String?
    ): Result<Unit> = runCatching {
        require(serviceId.isNotBlank()) { "El identificador de servicio es obligatorio" }
        val ref = database.getReference(SERVICES_PATH).child(serviceId)
        val existing = runCatching { ref.get().await() }.getOrNull()

        if (existing != null && existing.exists()) {
            val updates = mutableMapOf<String, Any>(
                "status" to status.key
            )
            if (technicianId != null) {
                updates["technicianId"] = technicianId
            }
            if (technicianName != null) {
                updates["technicianName"] = technicianName
            }
            ref.updateChildren(updates).await()
        } else {
            val demoOrder = sampleOrdersForDemo().firstOrNull { it.id == serviceId }
            if (demoOrder != null) {
                val fullPayload = mapOf<String, Any>(
                    "clientId" to demoOrder.clientId,
                    "clientName" to demoOrder.clientName,
                    "technicianId" to (technicianId ?: demoOrder.technicianId),
                    "technicianName" to (technicianName ?: demoOrder.technicianName),
                    "problemDescription" to demoOrder.problemDescription,
                    "address" to demoOrder.address,
                    "clientLocation" to mapOf(
                        "lat" to demoOrder.clientLocation.lat,
                        "lng" to demoOrder.clientLocation.lng,
                        "updatedAt" to demoOrder.clientLocation.updatedAt
                    ),
                    "status" to status.key,
                    "createdAt" to demoOrder.createdAt,
                    "dateLabel" to demoOrder.dateLabel,
                    "paidAmountCop" to demoOrder.paidAmountCop
                )
                ref.setValue(fullPayload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "status" to status.key
                )
                if (technicianId != null) {
                    updates["technicianId"] = technicianId
                }
                if (technicianName != null) {
                    updates["technicianName"] = technicianName
                }
                ref.updateChildren(updates).await()
            }
        }
        Unit
    }

    override suspend fun updateUserLocation(uid: String, lat: Double, lng: Double): Result<Unit> =
        runCatching {
            require(uid.isNotBlank()) { "El UID de usuario es obligatorio" }
            val payload = mapOf(
                "lat" to lat,
                "lng" to lng,
                "updatedAt" to System.currentTimeMillis()
            )
            database.getReference(USERS_PATH)
                .child(uid)
                .child(LOCATION_PATH)
                .setValue(payload)
                .await()
            Unit
        }

    override fun observeUserLocation(uid: String): Flow<GeoPoint?> = callbackFlow {
        if (uid.isBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val ref = database.getReference(USERS_PATH).child(uid).child(LOCATION_PATH)
        val listener = ref.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(snapshot.toGeoPointOrNull())
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(null)
            }
        })
        awaitClose { ref.removeEventListener(listener) }
    }

    private fun DataSnapshot.toServiceOrderOrNull(): ServiceOrder? {
        if (!exists()) return null
        val id = key?.takeIf { it.isNotBlank() } ?: return null
        val locationSnap = child("clientLocation")
        val clientLocation = locationSnap.toGeoPointOrNull() ?: GeoPoint()
        return ServiceOrder(
            id = id,
            clientId = (child("clientId").value as? String).orEmpty(),
            clientName = (child("clientName").value as? String).orEmpty(),
            technicianId = (child("technicianId").value as? String).orEmpty(),
            technicianName = (child("technicianName").value as? String).orEmpty(),
            problemDescription = (child("problemDescription").value as? String).orEmpty(),
            address = (child("address").value as? String).orEmpty(),
            clientLocation = clientLocation,
            status = ServiceStatus.fromKey(child("status").value as? String),
            createdAt = (child("createdAt").value as? Number)?.toLong() ?: 0L,
            dateLabel = (child("dateLabel").value as? String).orEmpty(),
            paidAmountCop = (child("paidAmountCop").value as? Number)?.toLong() ?: 0L
        )
    }

    private fun DataSnapshot.toGeoPointOrNull(): GeoPoint? {
        if (!exists()) return null
        val lat = (child("lat").value as? Number)?.toDouble()
        val lng = (child("lng").value as? Number)?.toDouble()
        if (lat == null || lng == null) return null
        val updatedAt = (child("updatedAt").value as? Number)?.toLong() ?: 0L
        return GeoPoint(lat = lat, lng = lng, updatedAt = updatedAt)
    }

    companion object {
        const val SERVICES_PATH = "services"
        const val USERS_PATH = "users"
        const val LOCATION_PATH = "location"

        fun sampleOrdersForDemo(): List<ServiceOrder> = ServiceRepository.sampleOrdersForDemo()
    }
}
