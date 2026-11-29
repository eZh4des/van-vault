package com.vanvault.android.domain.repository

import com.vanvault.android.domain.model.GeoPoint
import com.vanvault.android.domain.model.InvoiceLineItem
import com.vanvault.android.domain.model.ServiceOrder
import com.vanvault.android.domain.model.ServiceStatus
import kotlinx.coroutines.flow.Flow

/**
 * Repositorio de órdenes de servicio y ubicación en tiempo real.
 *
 * Respaldado en Firebase Realtime Database:
 *  - `services/{serviceId}` para las órdenes de servicio reales
 *  - `users/{uid}/location` para coordenadas GPS en tiempo real
 *
 * Nunca inyecta órdenes ficticias/demo: si `/services` está vacío,
 * devuelve una lista vacía para mostrar los estados vacíos en la UI.
 */
interface ServiceRepository {

    /** Observa la lista de órdenes de servicio reales en tiempo real. */
    fun observeServices(): Flow<List<ServiceOrder>>

    /** Obtiene una orden de servicio específica por su identificador, o `null` si no existe. */
    suspend fun getServiceById(serviceId: String): ServiceOrder?

    /** Crea una nueva orden de servicio, cotización o venta en `/services` y retorna su ID. */
    suspend fun createServiceOrder(order: ServiceOrder): Result<String>

    /**
     * Envía la cotización preparada por el técnico, marcando la orden como [ServiceStatus.QUOTED].
     */
    suspend fun submitTechnicianQuote(
        serviceId: String,
        technicianId: String,
        technicianName: String,
        invoiceItems: List<InvoiceLineItem>,
        laborCostCop: Long,
        quoteNotes: String
    ): Result<Unit>

    /**
     * Registra la respuesta del cliente a una cotización: si [accepted] es `true`,
     * pasa a [ServiceStatus.ACCEPTED] guardando dirección, barrio y ubicación GPS;
     * en caso contrario pasa a [ServiceStatus.CANCELLED].
     */
    suspend fun respondToQuote(
        serviceId: String,
        accepted: Boolean,
        address: String = "",
        neighborhood: String = "",
        clientLocation: GeoPoint? = null
    ): Result<Unit>

    /**
     * Finaliza una orden de servicio guardando el detalle final de factura, mano de obra y total pagado.
     */
    suspend fun completeServiceWithInvoice(
        serviceId: String,
        technicianId: String,
        technicianName: String,
        invoiceItems: List<InvoiceLineItem>,
        laborCostCop: Long,
        paidAmountCop: Long
    ): Result<Unit>

    /**
     * Actualiza el estado de una orden de servicio y, opcionalmente, asigna el
     * técnico responsable ([technicianId] y [technicianName]).
     */
    suspend fun updateServiceStatus(
        serviceId: String,
        status: ServiceStatus,
        technicianId: String? = null,
        technicianName: String? = null
    ): Result<Unit>

    /**
     * Marca la orden como [ServiceStatus.ARRIVED] y actualiza `arrivedNotifiedAt`
     * para notificar al cliente la llegada del técnico (incluso en re-notificaciones).
     */
    suspend fun notifyClientArrival(
        serviceId: String,
        technicianId: String? = null,
        technicianName: String? = null
    ): Result<Unit>

    /** Persiste la ubicación GPS actual del usuario en `users/{uid}/location`. */
    suspend fun updateUserLocation(uid: String, lat: Double, lng: Double): Result<Unit>

    /** Escucha en tiempo real la ubicación de un usuario desde `users/{uid}/location`. */
    fun observeUserLocation(uid: String): Flow<GeoPoint?>
}
