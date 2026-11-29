package com.vanvault.android.data.repository

import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.vanvault.android.domain.model.GeoPoint
import com.vanvault.android.domain.model.InvoiceLineItem
import com.vanvault.android.domain.model.QuoteCartItem
import com.vanvault.android.domain.model.QuoteOptionCategory
import com.vanvault.android.domain.model.ServiceOrder
import com.vanvault.android.domain.model.ServiceRequestType
import com.vanvault.android.domain.model.ServiceStatus
import com.vanvault.android.domain.repository.ServiceRepository
import kotlinx.coroutines.CancellationException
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
 *  - `services/{serviceId}` -> orden de servicio, cotización o venta real
 *  - `users/{uid}/location` -> `{ lat, lng, updatedAt }`
 *
 * Devuelve exclusivamente órdenes reales registradas en RTDB (nunca órdenes demo).
 * Filtra además cualquier nodo residual con prefijo `srv-demo-` de pruebas anteriores.
 */
@Singleton
class ServiceRepositoryImpl @Inject constructor(
    private val database: FirebaseDatabase
) : ServiceRepository {

    override fun observeServices(): Flow<List<ServiceOrder>> = callbackFlow {
        val ref = database.getReference(SERVICES_PATH)
        val listener = ref.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val realOrders = snapshot.children
                    .mapNotNull { it.toServiceOrderOrNull() }
                    .filterNot { it.id.startsWith(LEGACY_DEMO_PREFIX) }
                    .sortedByDescending { it.createdAt }
                trySend(realOrders)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(emptyList())
            }
        })
        awaitClose { ref.removeEventListener(listener) }
    }

    override suspend fun getServiceById(serviceId: String): ServiceOrder? {
        if (serviceId.isBlank() || serviceId.startsWith(LEGACY_DEMO_PREFIX)) return null
        return try {
            val snapshot = database.getReference(SERVICES_PATH).child(serviceId).get().await()
            snapshot.toServiceOrderOrNull()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    override suspend fun createServiceOrder(order: ServiceOrder): Result<String> = runCatching {
        val newRef = database.getReference(SERVICES_PATH).push()
        val serviceId = newRef.key?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("No se pudo generar el identificador del servicio")
        val now = System.currentTimeMillis()
        val createdAt = if (order.createdAt > 0L) order.createdAt else now

        val payload = linkedMapOf<String, Any>(
            "clientId" to order.clientId,
            "clientName" to order.clientName.trim(),
            "clientEmail" to order.clientEmail.trim(),
            "clientPhone" to order.clientPhone.trim(),
            "technicianId" to order.technicianId,
            "technicianName" to order.technicianName.trim(),
            "problemDescription" to order.problemDescription.trim(),
            "address" to order.address.trim(),
            "neighborhood" to order.neighborhood.trim(),
            "clientLocation" to mapOf(
                "lat" to order.clientLocation.lat,
                "lng" to order.clientLocation.lng,
                "updatedAt" to order.clientLocation.updatedAt
            ),
            "status" to order.status.key,
            "requestType" to order.requestType.key,
            "createdAt" to createdAt,
            "dateLabel" to order.dateLabel.trim(),
            "paidAmountCop" to order.paidAmountCop.coerceAtLeast(0L),
            "laborCostCop" to order.laborCostCop.coerceAtLeast(0L),
            "quotedTotalCop" to order.quotedTotalCop.coerceAtLeast(0L),
            "quoteNotes" to order.quoteNotes.trim(),
            "completedAt" to order.completedAt.coerceAtLeast(0L),
            "arrivedNotifiedAt" to order.arrivedNotifiedAt.coerceAtLeast(0L),
            "quoteItems" to order.quoteItems.map { it.toFirebaseMap() },
            "invoiceItems" to order.invoiceItems.map { it.toFirebaseMap() }
        )

        newRef.updateChildren(payload).await()
        serviceId
    }.onFailure { if (it is CancellationException) throw it }

    override suspend fun submitTechnicianQuote(
        serviceId: String,
        technicianId: String,
        technicianName: String,
        invoiceItems: List<InvoiceLineItem>,
        laborCostCop: Long,
        quoteNotes: String
    ): Result<Unit> = runCatching {
        require(serviceId.isNotBlank()) { "El identificador de servicio es obligatorio" }
        val safeLabor = laborCostCop.coerceAtLeast(0L)
        val quotedTotalCop = invoiceItems.sumOf { it.lineTotalCop } + safeLabor
        val updates = mapOf<String, Any>(
            "status" to ServiceStatus.QUOTED.key,
            "technicianId" to technicianId,
            "technicianName" to technicianName.trim(),
            "invoiceItems" to invoiceItems.map { it.toFirebaseMap() },
            "laborCostCop" to safeLabor,
            "quotedTotalCop" to quotedTotalCop,
            "quoteNotes" to quoteNotes.trim()
        )
        database.getReference(SERVICES_PATH)
            .child(serviceId)
            .updateChildren(updates)
            .await()
        Unit
    }.onFailure { if (it is CancellationException) throw it }

    override suspend fun respondToQuote(
        serviceId: String,
        accepted: Boolean,
        address: String,
        neighborhood: String,
        clientLocation: GeoPoint?
    ): Result<Unit> = runCatching {
        require(serviceId.isNotBlank()) { "El identificador de servicio es obligatorio" }
        val updates = linkedMapOf<String, Any>()
        if (accepted) {
            updates["status"] = ServiceStatus.ACCEPTED.key
            if (address.isNotBlank()) {
                updates["address"] = address.trim()
            }
            if (neighborhood.isNotBlank()) {
                updates["neighborhood"] = neighborhood.trim()
            }
            if (clientLocation != null && isValidGeoPoint(clientLocation)) {
                updates["clientLocation"] = mapOf(
                    "lat" to clientLocation.lat,
                    "lng" to clientLocation.lng,
                    "updatedAt" to if (clientLocation.updatedAt > 0L) {
                        clientLocation.updatedAt
                    } else {
                        System.currentTimeMillis()
                    }
                )
            }
        } else {
            updates["status"] = ServiceStatus.CANCELLED.key
        }

        database.getReference(SERVICES_PATH)
            .child(serviceId)
            .updateChildren(updates)
            .await()
        Unit
    }.onFailure { if (it is CancellationException) throw it }

    override suspend fun completeServiceWithInvoice(
        serviceId: String,
        technicianId: String,
        technicianName: String,
        invoiceItems: List<InvoiceLineItem>,
        laborCostCop: Long,
        paidAmountCop: Long
    ): Result<Unit> = runCatching {
        require(serviceId.isNotBlank()) { "El identificador de servicio es obligatorio" }
        val safeLabor = laborCostCop.coerceAtLeast(0L)
        val safePaid = paidAmountCop.coerceAtLeast(0L)
        val updates = mapOf<String, Any>(
            "status" to ServiceStatus.COMPLETED.key,
            "technicianId" to technicianId,
            "technicianName" to technicianName.trim(),
            "invoiceItems" to invoiceItems.map { it.toFirebaseMap() },
            "laborCostCop" to safeLabor,
            "paidAmountCop" to safePaid,
            "completedAt" to System.currentTimeMillis()
        )
        database.getReference(SERVICES_PATH)
            .child(serviceId)
            .updateChildren(updates)
            .await()
        Unit
    }.onFailure { if (it is CancellationException) throw it }

    override suspend fun updateServiceStatus(
        serviceId: String,
        status: ServiceStatus,
        technicianId: String?,
        technicianName: String?
    ): Result<Unit> = runCatching {
        require(serviceId.isNotBlank()) { "El identificador de servicio es obligatorio" }
        val ref = database.getReference(SERVICES_PATH).child(serviceId)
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
        Unit
    }.onFailure { if (it is CancellationException) throw it }

    override suspend fun notifyClientArrival(
        serviceId: String,
        technicianId: String?,
        technicianName: String?
    ): Result<Unit> = runCatching {
        require(serviceId.isNotBlank()) { "El identificador de servicio es obligatorio" }
        val ref = database.getReference(SERVICES_PATH).child(serviceId)
        val updates = linkedMapOf<String, Any>(
            "status" to ServiceStatus.ARRIVED.key,
            "arrivedNotifiedAt" to System.currentTimeMillis()
        )
        if (!technicianId.isNullOrBlank()) {
            updates["technicianId"] = technicianId.trim()
        }
        if (!technicianName.isNullOrBlank()) {
            updates["technicianName"] = technicianName.trim()
        }
        ref.updateChildren(updates).await()
        Unit
    }.onFailure { if (it is CancellationException) throw it }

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
        }.onFailure { if (it is CancellationException) throw it }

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
        val clientLocation = child("clientLocation").toGeoPointOrNull() ?: GeoPoint()
        val quoteItems = child("quoteItems").children.mapNotNull { it.toQuoteCartItemOrNull() }
        val invoiceItems = child("invoiceItems").children.mapNotNull { it.toInvoiceLineItemOrNull() }
        return ServiceOrder(
            id = id,
            clientId = child("clientId").stringValue(),
            clientName = child("clientName").stringValue(),
            technicianId = child("technicianId").stringValue(),
            technicianName = child("technicianName").stringValue(),
            problemDescription = child("problemDescription").stringValue(),
            address = child("address").stringValue(),
            clientLocation = clientLocation,
            status = ServiceStatus.fromKey(child("status").value as? String),
            createdAt = child("createdAt").longValue(),
            dateLabel = child("dateLabel").stringValue(),
            paidAmountCop = child("paidAmountCop").longValue(),
            clientEmail = child("clientEmail").stringValue(),
            clientPhone = child("clientPhone").stringValue(),
            neighborhood = child("neighborhood").stringValue(),
            requestType = ServiceRequestType.fromKey(child("requestType").value as? String),
            quoteItems = quoteItems,
            invoiceItems = invoiceItems,
            laborCostCop = child("laborCostCop").longValue(),
            quotedTotalCop = child("quotedTotalCop").longValue(),
            quoteNotes = child("quoteNotes").stringValue(),
            completedAt = child("completedAt").longValue(),
            arrivedNotifiedAt = child("arrivedNotifiedAt").longValue()
        )
    }

    private fun DataSnapshot.toQuoteCartItemOrNull(): QuoteCartItem? {
        if (!exists()) return null
        val specs = buildMap {
            for (specChild in child("specs").children) {
                val specKey = specChild.key ?: continue
                val specValue = specChild.value?.toString() ?: continue
                put(specKey, specValue)
            }
        }
        return QuoteCartItem(
            id = child("id").stringValue().ifBlank { key.orEmpty() },
            category = QuoteOptionCategory.fromKey(child("category").value as? String),
            title = child("title").stringValue(),
            summary = child("summary").stringValue(),
            quantity = child("quantity").intValue(default = 1).coerceAtLeast(1),
            productId = child("productId").stringValue(),
            unitPriceCop = child("unitPriceCop").longValue(),
            specs = specs
        )
    }

    private fun DataSnapshot.toInvoiceLineItemOrNull(): InvoiceLineItem? {
        if (!exists()) return null
        val isFromInventory = when (val raw = child("isFromInventory").value) {
            is Boolean -> raw
            is String -> raw.toBooleanStrictOrNull() ?: true
            else -> true
        }
        return InvoiceLineItem(
            productId = child("productId").stringValue(),
            productName = child("productName").stringValue(),
            modelOrBarcode = child("modelOrBarcode").stringValue(),
            quantity = child("quantity").intValue(default = 1).coerceAtLeast(0),
            unitPriceCop = child("unitPriceCop").longValue().coerceAtLeast(0L),
            isFromInventory = isFromInventory
        )
    }

    private fun DataSnapshot.toGeoPointOrNull(): GeoPoint? {
        if (!exists()) return null
        val lat = (child("lat").value as? Number)?.toDouble()
        val lng = (child("lng").value as? Number)?.toDouble()
        if (lat == null || lng == null) return null
        val updatedAt = child("updatedAt").longValue()
        return GeoPoint(lat = lat, lng = lng, updatedAt = updatedAt)
    }

    private fun QuoteCartItem.toFirebaseMap(): Map<String, Any> = mapOf(
        "id" to id,
        "category" to category.key,
        "title" to title.trim(),
        "summary" to summary.trim(),
        "quantity" to quantity.coerceAtLeast(1),
        "productId" to productId,
        "unitPriceCop" to unitPriceCop.coerceAtLeast(0L),
        "specs" to specs
    )

    private fun InvoiceLineItem.toFirebaseMap(): Map<String, Any> = mapOf(
        "productId" to productId,
        "productName" to productName.trim(),
        "modelOrBarcode" to modelOrBarcode.trim(),
        "quantity" to quantity.coerceAtLeast(0),
        "unitPriceCop" to unitPriceCop.coerceAtLeast(0L),
        "isFromInventory" to isFromInventory
    )

    private fun isValidGeoPoint(point: GeoPoint): Boolean =
        !point.lat.isNaN() &&
            !point.lng.isNaN() &&
            point.lat in -90.0..90.0 &&
            point.lng in -180.0..180.0 &&
            (point.lat != 0.0 || point.lng != 0.0)

    private fun DataSnapshot.stringValue(): String =
        (value as? String).orEmpty()

    private fun DataSnapshot.longValue(default: Long = 0L): Long = when (val raw = value) {
        is Number -> raw.toLong()
        is String -> raw.trim().toLongOrNull() ?: default
        else -> default
    }

    private fun DataSnapshot.intValue(default: Int = 0): Int = when (val raw = value) {
        is Number -> raw.toInt()
        is String -> raw.trim().toIntOrNull() ?: default
        else -> default
    }

    companion object {
        const val SERVICES_PATH = "services"
        const val USERS_PATH = "users"
        const val LOCATION_PATH = "location"
        private const val LEGACY_DEMO_PREFIX = "srv-demo-"
    }
}
