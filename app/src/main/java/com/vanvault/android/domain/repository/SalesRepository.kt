package com.vanvault.android.domain.repository

import com.vanvault.android.domain.model.SaleRecord
import kotlinx.coroutines.flow.Flow

/**
 * Repositorio real de ventas persistidas en Firebase Realtime Database (`/sales`).
 *
 * Nunca devuelve datos ficticios/demo: cuando aún no existen ventas registradas
 * desde la app, emite una lista vacía para mostrar el Empty State correspondiente.
 */
interface SalesRepository {

    /** Observa todas las ventas reales registradas en tiempo real. */
    fun observeSales(): Flow<List<SaleRecord>>

    /** Consulta puntual de todas las ventas reales registradas. */
    suspend fun getSalesOnce(): List<SaleRecord>

    /** Persiste una venta real en `/sales/{saleId}` y devuelve su identificador. */
    suspend fun recordSale(sale: SaleRecord): Result<String>
}
