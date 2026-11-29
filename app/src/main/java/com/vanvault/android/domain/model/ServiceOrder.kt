package com.vanvault.android.domain.model

/**
 * Estado del ciclo de vida de una orden de servicio técnico en VanVault.
 *
 * Persistencia en RTDB: `services/{serviceId}/status` usando [key].
 */
enum class ServiceStatus(val key: String) {
    PENDING("pending"),
    PENDING_QUOTE("pending_quote"),
    QUOTED("quoted"),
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
 * Tipo de solicitud creada por el cliente en VanVault.
 *
 * Persistencia en RTDB: `services/{serviceId}/requestType` usando [key].
 */
enum class ServiceRequestType(val key: String) {
    MAINTENANCE("maintenance"),
    QUOTATION("quotation"),
    PRODUCT_SALE("product_sale");

    companion object {
        /**
         * Resuelve un [ServiceRequestType] desde su clave en RTDB (case-insensitive).
         * Si la clave es nula o desconocida, devuelve [MAINTENANCE].
         */
        fun fromKey(key: String?): ServiceRequestType {
            val normalized = key?.trim()?.lowercase() ?: return MAINTENANCE
            return entries.firstOrNull {
                it.key == normalized || it.name.lowercase() == normalized
            } ?: MAINTENANCE
        }
    }
}

/**
 * Categoría de opción elegible en el carrito de cotización o venta de productos.
 */
enum class QuoteOptionCategory(val key: String, val labelEs: String) {
    CAMERA_SYSTEM("camera_system", "Instalación de sistemas de cámaras"),
    WIRELESS_CAMERA("wireless_camera", "Instalación de cámaras inalámbricas"),
    ALARM_SYSTEM("alarm_system", "Instalación de sistema de alarma"),
    NETWORK_INFRASTRUCTURE("network_infrastructure", "Instalación de infraestructura de red"),
    LED_LAMP("led_lamp", "Instalación de lámpara LED"),
    PRODUCT_PURCHASE("product_purchase", "Venta de productos");

    companion object {
        /**
         * Resuelve una [QuoteOptionCategory] desde su clave en RTDB (case-insensitive).
         * Si la clave es nula o desconocida, devuelve [CAMERA_SYSTEM].
         */
        fun fromKey(key: String?): QuoteOptionCategory {
            val normalized = key?.trim()?.lowercase() ?: return CAMERA_SYSTEM
            return entries.firstOrNull {
                it.key == normalized || it.name.lowercase() == normalized
            } ?: CAMERA_SYSTEM
        }
    }
}

/**
 * Ítem configurado por el cliente dentro de una solicitud de cotización o compra de productos.
 */
data class QuoteCartItem(
    val id: String = "",
    val category: QuoteOptionCategory = QuoteOptionCategory.CAMERA_SYSTEM,
    val title: String = "",
    val summary: String = "",
    val quantity: Int = 1,
    val productId: String = "",
    val unitPriceCop: Long = 0L,
    val specs: Map<String, String> = emptyMap()
)

/**
 * Línea de factura o cotización técnica (puede provenir del inventario o de compra externa).
 */
data class InvoiceLineItem(
    val productId: String = "",
    val productName: String = "",
    val modelOrBarcode: String = "",
    val quantity: Int = 1,
    val unitPriceCop: Long = 0L,
    val isFromInventory: Boolean = true
) {
    val lineTotalCop: Long
        get() = unitPriceCop * quantity.coerceAtLeast(0)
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
 * Orden de servicio técnico, cotización o venta contratada por un cliente y atendida por un técnico.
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
    val paidAmountCop: Long = 0L,
    val clientEmail: String = "",
    val clientPhone: String = "",
    val neighborhood: String = "",
    val requestType: ServiceRequestType = ServiceRequestType.MAINTENANCE,
    val quoteItems: List<QuoteCartItem> = emptyList(),
    val invoiceItems: List<InvoiceLineItem> = emptyList(),
    val laborCostCop: Long = 0L,
    val quotedTotalCop: Long = 0L,
    val quoteNotes: String = "",
    val completedAt: Long = 0L,
    val arrivedNotifiedAt: Long = 0L
) {
    val fullAddress: String
        get() = listOf(address.trim(), neighborhood.trim())
            .filter { it.isNotBlank() }
            .joinToString(" · ")
}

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
