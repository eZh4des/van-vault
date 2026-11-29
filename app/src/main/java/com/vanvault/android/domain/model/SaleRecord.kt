package com.vanvault.android.domain.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Tipo de venta registrada en Firebase Realtime Database (`/sales/{saleId}`).
 */
enum class SaleType(val key: String) {
    MAINTENANCE("maintenance"),
    QUOTATION_INSTALLATION("quotation_installation"),
    PRODUCT_SALE("product_sale");

    companion object {
        fun fromKey(key: String?): SaleType =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) }
                ?: PRODUCT_SALE
    }
}

/**
 * Ítem individual incluido dentro de una venta o factura POS.
 */
data class SaleLineItem(
    val productId: String = "",
    val productName: String = "",
    val modelOrBarcode: String = "",
    val quantity: Int = 1,
    val unitPriceCop: Long = 0L,
    val costPriceCop: Long = 0L,
    val isFromInventory: Boolean = true
) {
    val lineTotalCop: Long get() = unitPriceCop * quantity.coerceAtLeast(0)
    val lineCostCop: Long get() = costPriceCop * quantity.coerceAtLeast(0)
}

/**
 * Registro real de una venta o servicio facturado desde la app (`/sales/{saleId}`).
 */
data class SaleRecord(
    val id: String = "",
    val serviceOrderId: String = "",
    val saleType: SaleType = SaleType.PRODUCT_SALE,
    val technicianId: String = "",
    val technicianName: String = "",
    val clientId: String = "",
    val clientName: String = "",
    val clientEmail: String = "",
    val items: List<SaleLineItem> = emptyList(),
    val laborCostCop: Long = 0L,
    val totalRevenueCop: Long = 0L,
    val totalCostCop: Long = 0L,
    val createdAt: Long = 0L
) {
    val totalUnitsSold: Int
        get() = items.sumOf { it.quantity.coerceAtLeast(0) }

    val effectiveRevenueCop: Long
        get() = if (totalRevenueCop > 0L) {
            totalRevenueCop
        } else {
            items.sumOf { it.lineTotalCop } + laborCostCop
        }

    val effectiveCostCop: Long
        get() = if (totalCostCop > 0L) {
            totalCostCop
        } else {
            items.sumOf { it.lineCostCop }
        }

    /**
     * Proyecta los ítems vendidos a [SoldItem] para historial y pantalla de Vendidos.
     */
    fun toSoldItems(): List<SoldItem> {
        val dateLabel = formatSaleTimestamp(createdAt)
        val buyer = clientName.ifBlank { "Cliente" }

        if (items.isEmpty() && effectiveRevenueCop > 0L) {
            val label = when (saleType) {
                SaleType.MAINTENANCE -> "Servicio de mantenimiento"
                SaleType.QUOTATION_INSTALLATION -> "Instalación de sistema de seguridad"
                SaleType.PRODUCT_SALE -> "Venta de productos"
            }
            return listOf(
                SoldItem(
                    id = "${id}_service",
                    productId = serviceOrderId,
                    productName = label,
                    modelOrBarcode = saleType.key.uppercase(),
                    quantitySold = 1,
                    unitPrice = Money.ofCop(effectiveRevenueCop),
                    total = Money.ofCop(effectiveRevenueCop),
                    buyerLabel = buyer,
                    soldAtLabel = dateLabel
                )
            )
        }

        return items.mapIndexed { index, item ->
            SoldItem(
                id = "${id}_$index",
                productId = item.productId,
                productName = item.productName.ifBlank { "Producto" },
                modelOrBarcode = item.modelOrBarcode.ifBlank { "—" },
                quantitySold = item.quantity.coerceAtLeast(1),
                unitPrice = Money.ofCop(item.unitPriceCop),
                total = Money.ofCop(item.lineTotalCop),
                buyerLabel = buyer,
                soldAtLabel = dateLabel
            )
        }
    }

    companion object {
        private fun formatSaleTimestamp(timestampMs: Long): String {
            if (timestampMs <= 0L) return "—"
            val formatter = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("es", "CO"))
            return formatter.format(Date(timestampMs))
        }
    }
}
