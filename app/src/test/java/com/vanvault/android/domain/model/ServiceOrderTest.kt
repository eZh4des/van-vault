package com.vanvault.android.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests unitarios para [ServiceStatus], [ServiceRequestType], [QuoteOptionCategory],
 * [InvoiceLineItem], [ServiceOrder] y [GeoPoint].
 */
class ServiceOrderTest {

    @Test
    fun `ServiceStatus fromKey resolves all 8 keys case-insensitively`() {
        assertEquals(ServiceStatus.PENDING, ServiceStatus.fromKey("pending"))
        assertEquals(ServiceStatus.PENDING_QUOTE, ServiceStatus.fromKey("pending_quote"))
        assertEquals(ServiceStatus.PENDING_QUOTE, ServiceStatus.fromKey("PENDING_QUOTE"))
        assertEquals(ServiceStatus.QUOTED, ServiceStatus.fromKey("quoted"))
        assertEquals(ServiceStatus.QUOTED, ServiceStatus.fromKey("QUOTED"))
        assertEquals(ServiceStatus.ACCEPTED, ServiceStatus.fromKey("accepted"))
        assertEquals(ServiceStatus.IN_TRANSIT, ServiceStatus.fromKey("in_transit"))
        assertEquals(ServiceStatus.IN_TRANSIT, ServiceStatus.fromKey("IN_TRANSIT"))
        assertEquals(ServiceStatus.ARRIVED, ServiceStatus.fromKey("arrived"))
        assertEquals(ServiceStatus.COMPLETED, ServiceStatus.fromKey("completed"))
        assertEquals(ServiceStatus.CANCELLED, ServiceStatus.fromKey("cancelled"))
    }

    @Test
    fun `ServiceStatus fromKey defaults to PENDING on null or unknown`() {
        assertEquals(ServiceStatus.PENDING, ServiceStatus.fromKey(null))
        assertEquals(ServiceStatus.PENDING, ServiceStatus.fromKey(""))
        assertEquals(ServiceStatus.PENDING, ServiceStatus.fromKey("invalid_status"))
    }

    @Test
    fun `ServiceRequestType fromKey resolves all types and defaults to MAINTENANCE`() {
        assertEquals(ServiceRequestType.MAINTENANCE, ServiceRequestType.fromKey("maintenance"))
        assertEquals(ServiceRequestType.QUOTATION, ServiceRequestType.fromKey("quotation"))
        assertEquals(ServiceRequestType.QUOTATION, ServiceRequestType.fromKey("QUOTATION"))
        assertEquals(ServiceRequestType.PRODUCT_SALE, ServiceRequestType.fromKey("product_sale"))
        assertEquals(ServiceRequestType.PRODUCT_SALE, ServiceRequestType.fromKey("PRODUCT_SALE"))
        assertEquals(ServiceRequestType.MAINTENANCE, ServiceRequestType.fromKey(null))
        assertEquals(ServiceRequestType.MAINTENANCE, ServiceRequestType.fromKey("unknown"))
    }

    @Test
    fun `QuoteOptionCategory fromKey resolves all 6 categories and preserves Spanish labels`() {
        assertEquals(QuoteOptionCategory.CAMERA_SYSTEM, QuoteOptionCategory.fromKey("camera_system"))
        assertEquals(QuoteOptionCategory.WIRELESS_CAMERA, QuoteOptionCategory.fromKey("wireless_camera"))
        assertEquals(QuoteOptionCategory.ALARM_SYSTEM, QuoteOptionCategory.fromKey("alarm_system"))
        assertEquals(
            QuoteOptionCategory.NETWORK_INFRASTRUCTURE,
            QuoteOptionCategory.fromKey("NETWORK_INFRASTRUCTURE")
        )
        assertEquals(QuoteOptionCategory.LED_LAMP, QuoteOptionCategory.fromKey("led_lamp"))
        assertEquals(QuoteOptionCategory.PRODUCT_PURCHASE, QuoteOptionCategory.fromKey("product_purchase"))
        assertEquals(QuoteOptionCategory.CAMERA_SYSTEM, QuoteOptionCategory.fromKey(null))
        assertEquals(QuoteOptionCategory.CAMERA_SYSTEM, QuoteOptionCategory.fromKey("unknown"))
        assertEquals("Venta de productos", QuoteOptionCategory.PRODUCT_PURCHASE.labelEs)
        assertEquals("Instalación de lámpara LED", QuoteOptionCategory.LED_LAMP.labelEs)
    }

    @Test
    fun `InvoiceLineItem computes lineTotalCop safely for positive, zero and negative quantities`() {
        val regular = InvoiceLineItem(
            productId = "cam-1",
            productName = "CAMARA 2MP",
            quantity = 4,
            unitPriceCop = 75_000L
        )
        assertEquals(300_000L, regular.lineTotalCop)

        val zeroQty = regular.copy(quantity = 0)
        assertEquals(0L, zeroQty.lineTotalCop)

        val negativeQty = regular.copy(quantity = -3)
        assertEquals(0L, negativeQty.lineTotalCop)
    }

    @Test
    fun `ServiceOrder fullAddress formats address and neighborhood cleanly`() {
        val both = ServiceOrder(address = " Calle 10 #5-20 ", neighborhood = " Laureles ")
        assertEquals("Calle 10 #5-20 · Laureles", both.fullAddress)

        val onlyAddress = ServiceOrder(address = "Carrera 45 #12-30", neighborhood = "   ")
        assertEquals("Carrera 45 #12-30", onlyAddress.fullAddress)

        val onlyNeighborhood = ServiceOrder(address = "", neighborhood = "Condominio El Pinar")
        assertEquals("Condominio El Pinar", onlyNeighborhood.fullAddress)

        val neither = ServiceOrder(address = " ", neighborhood = "")
        assertEquals("", neither.fullAddress)
    }

    @Test
    fun `ServiceOrder defaults preserve backward compatibility and initialize new fields`() {
        val order = ServiceOrder(
            id = "srv-001",
            clientId = "client-1",
            clientName = "Laura Gomez",
            problemDescription = "Instalacion de 4 camaras 2MP con DVR",
            address = "Calle 10 #5-20"
        )
        assertEquals(ServiceStatus.PENDING, order.status)
        assertEquals(ServiceRequestType.MAINTENANCE, order.requestType)
        assertEquals(0L, order.paidAmountCop)
        assertEquals(0L, order.laborCostCop)
        assertEquals(0L, order.quotedTotalCop)
        assertEquals(0L, order.completedAt)
        assertEquals("", order.technicianId)
        assertEquals("", order.clientEmail)
        assertEquals("", order.clientPhone)
        assertEquals("", order.neighborhood)
        assertTrue(order.quoteItems.isEmpty())
        assertTrue(order.invoiceItems.isEmpty())
    }
}
