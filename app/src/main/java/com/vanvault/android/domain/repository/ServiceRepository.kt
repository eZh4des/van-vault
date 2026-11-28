package com.vanvault.android.domain.repository

import com.vanvault.android.domain.model.GeoPoint
import com.vanvault.android.domain.model.ServiceOrder
import com.vanvault.android.domain.model.ServiceStatus
import kotlinx.coroutines.flow.Flow

/**
 * Repositorio de órdenes de servicio y ubicación en tiempo real.
 *
 * Respaldado en Firebase Realtime Database:
 *  - `services/{serviceId}` para las órdenes de servicio
 *  - `users/{uid}/location` para coordenadas GPS en tiempo real
 */
interface ServiceRepository {

    /** Observa la lista de órdenes de servicio en tiempo real. */
    fun observeServices(): Flow<List<ServiceOrder>>

    /** Obtiene una orden de servicio específica por su identificador. */
    suspend fun getServiceById(serviceId: String): ServiceOrder?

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

    /** Persiste la ubicación GPS actual del usuario en `users/{uid}/location`. */
    suspend fun updateUserLocation(uid: String, lat: Double, lng: Double): Result<Unit>

    /** Escucha en tiempo real la ubicación de un usuario desde `users/{uid}/location`. */
    fun observeUserLocation(uid: String): Flow<GeoPoint?>

    companion object {
        /**
         * Órdenes de ejemplo realistas usadas exclusivamente como fallback
         * cuando el nodo `services/` en RTDB aún está vacío.
         * Los registros reales en RTDB siempre tienen prioridad.
         */
        fun sampleOrdersForDemo(): List<ServiceOrder> {
            val baseTime = 1_760_000_000_000L
            return listOf(
                ServiceOrder(
                    id = "srv-demo-001",
                    clientId = "client-demo-1",
                    clientName = "Laura Gómez",
                    technicianId = "",
                    technicianName = "",
                    problemDescription = "Fuga de refrigerante en compresor industrial de nevera comercial",
                    address = "Cra. 15 #85-32, Chapinero, Bogotá",
                    clientLocation = GeoPoint(
                        lat = 4.6698,
                        lng = -74.0548,
                        updatedAt = baseTime + 3_600_000L
                    ),
                    status = ServiceStatus.PENDING,
                    createdAt = baseTime + 3_600_000L,
                    dateLabel = "Hoy · 10:30 AM",
                    paidAmountCop = 185_000L
                ),
                ServiceOrder(
                    id = "srv-demo-002",
                    clientId = "client-demo-2",
                    clientName = "Andrés Morales",
                    technicianId = "",
                    technicianName = "",
                    problemDescription = "Mantenimiento preventivo y cambio de filtro de aire acondicionado split",
                    address = "Calle 100 #19-61, Usaquén, Bogotá",
                    clientLocation = GeoPoint(
                        lat = 4.6865,
                        lng = -74.0507,
                        updatedAt = baseTime + 7_200_000L
                    ),
                    status = ServiceStatus.PENDING,
                    createdAt = baseTime + 7_200_000L,
                    dateLabel = "Hoy · 11:45 AM",
                    paidAmountCop = 140_000L
                ),
                ServiceOrder(
                    id = "srv-demo-003",
                    clientId = "client-demo-3",
                    clientName = "Mariana Ríos",
                    technicianId = "tech-demo-1",
                    technicianName = "Carlos Ramírez",
                    problemDescription = "Reemplazo de termostato digital y revisión eléctrica en cuarto frío",
                    address = "Av. El Dorado #68C-61, Salitre, Bogotá",
                    clientLocation = GeoPoint(
                        lat = 4.6612,
                        lng = -74.1088,
                        updatedAt = baseTime + 1_800_000L
                    ),
                    status = ServiceStatus.IN_TRANSIT,
                    createdAt = baseTime + 1_800_000L,
                    dateLabel = "Hoy · 09:15 AM",
                    paidAmountCop = 260_000L
                ),
                ServiceOrder(
                    id = "srv-demo-004",
                    clientId = "client-demo-1",
                    clientName = "Laura Gómez",
                    technicianId = "tech-demo-1",
                    technicianName = "Carlos Ramírez",
                    problemDescription = "Instalación de válvula de expansión y calibración de presión",
                    address = "Cra. 7 #72-41, Quinta Camacho, Bogotá",
                    clientLocation = GeoPoint(
                        lat = 4.6558,
                        lng = -74.0575,
                        updatedAt = baseTime - 86_400_000L
                    ),
                    status = ServiceStatus.COMPLETED,
                    createdAt = baseTime - 86_400_000L,
                    dateLabel = "Ayer · 04:20 PM",
                    paidAmountCop = 320_000L
                )
            )
        }
    }
}
