package com.vanvault.android.domain.model

import com.vanvault.android.domain.repository.ServiceRepository
import org.junit.Assert.*
import org.junit.Test

/**
 * Tests unitarios para [ServiceStatus], [ServiceOrder], [GeoPoint] y
 * los datos de respaldo de [ServiceRepository.sampleOrdersForDemo].
 */
class ServiceOrderTest {

    @Test
    fun `ServiceStatus fromKey resolves all 6 keys case-insensitively`() {
        assertEquals(ServiceStatus.PENDING, ServiceStatus.fromKey("pending"))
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
    fun `sampleOrdersForDemo provides valid non-empty orders covering pending transit and completed`() {
        val orders = ServiceRepository.sampleOrdersForDemo()
        assertTrue(orders.isNotEmpty())
        assertTrue(orders.any { it.status == ServiceStatus.PENDING })
        assertTrue(orders.any { it.status == ServiceStatus.IN_TRANSIT })
        assertTrue(orders.any { it.status == ServiceStatus.COMPLETED })
        assertTrue(orders.all { it.id.isNotBlank() && it.clientName.isNotBlank() && it.address.isNotBlank() })
        assertTrue(orders.all { it.clientLocation.lat != 0.0 && it.clientLocation.lng != 0.0 })
    }
}
