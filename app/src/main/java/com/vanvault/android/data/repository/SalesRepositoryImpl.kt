package com.vanvault.android.data.repository

import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.vanvault.android.domain.model.SaleLineItem
import com.vanvault.android.domain.model.SaleRecord
import com.vanvault.android.domain.model.SaleType
import com.vanvault.android.domain.repository.SalesRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Implementación Firebase Realtime Database (plan Spark $0) de [SalesRepository].
 *
 * Nodo RTDB: `/sales/{saleId}`.
 * Si no existen registros o el nodo aún no se ha creado, retorna siempre `emptyList()`
 * (sin datos de ejemplo/demo).
 */
@Singleton
class SalesRepositoryImpl @Inject constructor(
    private val database: FirebaseDatabase
) : SalesRepository {

    override fun observeSales(): Flow<List<SaleRecord>> = callbackFlow {
        val ref = database.getReference(SALES_PATH)
        val listener = ref.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val sales = snapshot.children
                    .mapNotNull { it.toSaleRecordOrNull() }
                    .sortedByDescending { it.createdAt }
                trySend(sales)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(emptyList())
            }
        })
        awaitClose { ref.removeEventListener(listener) }
    }

    override suspend fun getSalesOnce(): List<SaleRecord> {
        return try {
            val snapshot = database.getReference(SALES_PATH).get().await()
            snapshot.children
                .mapNotNull { it.toSaleRecordOrNull() }
                .sortedByDescending { it.createdAt }
        } catch (_: Exception) {
            emptyList()
        }
    }

    override suspend fun recordSale(sale: SaleRecord): Result<String> = runCatching {
        val salesRef = database.getReference(SALES_PATH)
        val saleId = sale.id.takeIf { it.isNotBlank() }
            ?: salesRef.push().key
            ?: "sale_${System.currentTimeMillis()}"
        val now = sale.createdAt.takeIf { it > 0L } ?: System.currentTimeMillis()

        val itemsPayload = sale.items.mapIndexed { index, item ->
            index.toString() to mapOf<String, Any>(
                "productId" to item.productId,
                "productName" to item.productName,
                "modelOrBarcode" to item.modelOrBarcode,
                "quantity" to item.quantity,
                "unitPriceCop" to item.unitPriceCop,
                "costPriceCop" to item.costPriceCop,
                "isFromInventory" to item.isFromInventory
            )
        }.toMap()

        val payload = mapOf<String, Any>(
            "serviceOrderId" to sale.serviceOrderId,
            "saleType" to sale.saleType.key,
            "technicianId" to sale.technicianId,
            "technicianName" to sale.technicianName,
            "clientId" to sale.clientId,
            "clientName" to sale.clientName,
            "clientEmail" to sale.clientEmail,
            "items" to itemsPayload,
            "laborCostCop" to sale.laborCostCop,
            "totalRevenueCop" to sale.effectiveRevenueCop,
            "totalCostCop" to sale.effectiveCostCop,
            "createdAt" to now
        )

        salesRef.child(saleId).updateChildren(payload).await()
        saleId
    }

    private fun DataSnapshot.toSaleRecordOrNull(): SaleRecord? {
        if (!exists()) return null
        val id = key?.takeIf { it.isNotBlank() } ?: return null
        val itemsSnap = child("items")
        val items = itemsSnap.children.mapNotNull { itemSnap ->
            val name = (itemSnap.child("productName").value as? String).orEmpty()
            val qty = (itemSnap.child("quantity").value as? Number)?.toInt() ?: 0
            if (name.isBlank() && qty <= 0) return@mapNotNull null
            SaleLineItem(
                productId = (itemSnap.child("productId").value as? String).orEmpty(),
                productName = name,
                modelOrBarcode = (itemSnap.child("modelOrBarcode").value as? String).orEmpty(),
                quantity = qty.coerceAtLeast(1),
                unitPriceCop = (itemSnap.child("unitPriceCop").value as? Number)?.toLong() ?: 0L,
                costPriceCop = (itemSnap.child("costPriceCop").value as? Number)?.toLong() ?: 0L,
                isFromInventory = (itemSnap.child("isFromInventory").value as? Boolean) ?: true
            )
        }

        return SaleRecord(
            id = id,
            serviceOrderId = (child("serviceOrderId").value as? String).orEmpty(),
            saleType = SaleType.fromKey(child("saleType").value as? String),
            technicianId = (child("technicianId").value as? String).orEmpty(),
            technicianName = (child("technicianName").value as? String).orEmpty(),
            clientId = (child("clientId").value as? String).orEmpty(),
            clientName = (child("clientName").value as? String).orEmpty(),
            clientEmail = (child("clientEmail").value as? String).orEmpty(),
            items = items,
            laborCostCop = (child("laborCostCop").value as? Number)?.toLong() ?: 0L,
            totalRevenueCop = (child("totalRevenueCop").value as? Number)?.toLong() ?: 0L,
            totalCostCop = (child("totalCostCop").value as? Number)?.toLong() ?: 0L,
            createdAt = (child("createdAt").value as? Number)?.toLong() ?: 0L
        )
    }

    companion object {
        const val SALES_PATH = "sales"
    }
}
