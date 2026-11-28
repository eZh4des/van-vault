package com.vanvault.android.domain.model

/**
 * Estado del ciclo de vida de una orden de servicio técnico en VanVault.
 *
 * Persistencia en RTDB: `services/{serviceId}/status` usando [key].
 */
enum class ServiceStatus(val key: String) {
    PENDING("pending"),
    ACCEPTED("accepted"),
    IN_TRANSIT("in_transit"),
    ARRIVED("arrived"),
    COMPLETED("completed"),
    CANCELLED("cancelled");

    companion object {
        /**
         * Resuelve un [ServiceStatus] desde su clave en RTDB (case-insensitive).
         * Si la clave es nula o desconocida, devuelve [PENDING].
         */
        fun fromKey(key: String?): ServiceStatus {
            val normalized = key?.trim()?.lowercase() ?: return PENDING
            return entries.firstOrNull {
                it.key == normalized || it.name.lowercase() == normalized
            } ?: PENDING
        }
    }
}

/**
 * Coordenada geográfica con marca de tiempo de última actualización.
 *
 * Usado para la ubicación del cliente en `services/{serviceId}/clientLocation`
 * y para el seguimiento en tiempo real en `users/{uid}/location`.
 */
data class GeoPoint(
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val updatedAt: Long = 0L
)

/**
 * Orden de servicio técnico contratada por un cliente y atendida por un técnico.
 */
data class ServiceOrder(
    val id: String = "",
    val clientId: String = "",
    val clientName: String = "",
    val technicianId: String = "",
    val technicianName: String = "",
    val problemDescription: String = "",
    val address: String = "",
    val clientLocation: GeoPoint = GeoPoint(),
    val status: ServiceStatus = ServiceStatus.PENDING,
    val createdAt: Long = 0L,
    val dateLabel: String = "",
    val paidAmountCop: Long = 0L
)

/**
 * Resumen financiero y operativo de ventas/inversión de un técnico.
 *
 * Alimenta las gráficas de analítica del panel de técnico y administrador.
 */
data class TechnicianSalesSummary(
    val technicianId: String,
    val technicianName: String,
    val monthlyInvestmentCop: List<Double>,
    val monthlyReturnCop: List<Double>,
    val totalInvestmentCop: Double,
    val totalReturnCop: Double,
    val unitsAcquired: Int,
    val unitsSold: Int
)
