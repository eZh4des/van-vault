package com.vanvault.android.data.sync

import com.vanvault.android.domain.model.Language
import com.vanvault.android.domain.model.ServiceOrder
import com.vanvault.android.domain.model.ServiceStatus
import com.vanvault.android.domain.model.UserRole
import com.vanvault.android.domain.model.UserSettings
import com.vanvault.android.ui.util.VanVaultNotificationType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests unitarios para [ClientServiceNotificationTracker] y el formateo localizado
 * de eventos de [ClientServiceNotificationObserver].
 */
class ClientServiceNotificationObserverTest {

    private fun sampleOrder(
        id: String = "srv-1",
        clientId: String = "client-1",
        technicianName: String = "Carlos Ruiz",
        address: String = "Calle 10 #5-20",
        neighborhood: String = "Laureles",
        status: ServiceStatus = ServiceStatus.PENDING,
        arrivedNotifiedAt: Long = 0L
    ): ServiceOrder = ServiceOrder(
        id = id,
        clientId = clientId,
        technicianName = technicianName,
        address = address,
        neighborhood = neighborhood,
        status = status,
        arrivedNotifiedAt = arrivedNotifiedAt
    )

    @Test
    fun `cold start seeds existing orders silently without spamming notifications`() {
        val tracker = ClientServiceNotificationTracker()
        val initialOrders = listOf(
            sampleOrder(id = "srv-1", status = ServiceStatus.IN_TRANSIT),
            sampleOrder(id = "srv-2", status = ServiceStatus.ARRIVED, arrivedNotifiedAt = 1_000L),
            sampleOrder(id = "srv-3", status = ServiceStatus.QUOTED)
        )

        val firstEmission = tracker.onOrdersUpdate(
            role = UserRole.CLIENT,
            uid = "client-1",
            orders = initialOrders,
            settings = UserSettings()
        )
        assertTrue(firstEmission.isEmpty())

        // Una segunda emisión sin cambios tampoco debe disparar notificaciones.
        val unchangedEmission = tracker.onOrdersUpdate(
            role = UserRole.CLIENT,
            uid = "client-1",
            orders = initialOrders,
            settings = UserSettings()
        )
        assertTrue(unchangedEmission.isEmpty())
    }

    @Test
    fun `transition to IN_TRANSIT emits TECHNICIAN_ON_WAY once`() {
        val tracker = ClientServiceNotificationTracker()
        val accepted = sampleOrder(id = "srv-1", status = ServiceStatus.ACCEPTED)

        assertTrue(
            tracker.onOrdersUpdate(UserRole.CLIENT, "client-1", listOf(accepted), UserSettings()).isEmpty()
        )

        val inTransit = accepted.copy(status = ServiceStatus.IN_TRANSIT)
        val events = tracker.onOrdersUpdate(UserRole.CLIENT, "client-1", listOf(inTransit), UserSettings())
        assertEquals(1, events.size)
        assertEquals("srv-1", events.first().serviceId)
        assertEquals(VanVaultNotificationType.TECHNICIAN_ON_WAY, events.first().type)
        assertEquals("Carlos Ruiz", events.first().technicianName)
        assertEquals("Calle 10 #5-20 · Laureles", events.first().address)

        // Sin duplicados en emisiones posteriores con el mismo estado.
        assertTrue(
            tracker.onOrdersUpdate(UserRole.CLIENT, "client-1", listOf(inTransit), UserSettings()).isEmpty()
        )
    }

    @Test
    fun `transition to ARRIVED emits TECHNICIAN_ARRIVED and re-notifies when arrivedNotifiedAt increases`() {
        val tracker = ClientServiceNotificationTracker()
        val inTransit = sampleOrder(id = "srv-1", status = ServiceStatus.IN_TRANSIT, arrivedNotifiedAt = 0L)

        tracker.onOrdersUpdate(UserRole.CLIENT, "client-1", listOf(inTransit), UserSettings())

        // Transición inicial a ARRIVED
        val arrivedFirst = inTransit.copy(status = ServiceStatus.ARRIVED, arrivedNotifiedAt = 10_000L)
        val firstEvents = tracker.onOrdersUpdate(UserRole.CLIENT, "client-1", listOf(arrivedFirst), UserSettings())
        assertEquals(1, firstEvents.size)
        assertEquals(VanVaultNotificationType.TECHNICIAN_ARRIVED, firstEvents.first().type)

        // Mismo timestamp -> sin duplicado
        assertTrue(
            tracker.onOrdersUpdate(UserRole.CLIENT, "client-1", listOf(arrivedFirst), UserSettings()).isEmpty()
        )

        // Técnico presiona re-notificar llegada -> arrivedNotifiedAt aumenta
        val arrivedSecond = arrivedFirst.copy(arrivedNotifiedAt = 20_000L)
        val renotifyEvents = tracker.onOrdersUpdate(UserRole.CLIENT, "client-1", listOf(arrivedSecond), UserSettings())
        assertEquals(1, renotifyEvents.size)
        assertEquals(VanVaultNotificationType.TECHNICIAN_ARRIVED, renotifyEvents.first().type)
        assertEquals("srv-1", renotifyEvents.first().serviceId)

        // Timestamp menor o igual no vuelve a disparar
        assertTrue(
            tracker.onOrdersUpdate(UserRole.CLIENT, "client-1", listOf(arrivedSecond), UserSettings()).isEmpty()
        )
    }

    @Test
    fun `transition to QUOTED emits QUOTE_READY`() {
        val tracker = ClientServiceNotificationTracker()
        val pendingQuote = sampleOrder(id = "srv-q1", status = ServiceStatus.PENDING_QUOTE)

        tracker.onOrdersUpdate(UserRole.CLIENT, "client-1", listOf(pendingQuote), UserSettings())

        val quoted = pendingQuote.copy(status = ServiceStatus.QUOTED)
        val events = tracker.onOrdersUpdate(UserRole.CLIENT, "client-1", listOf(quoted), UserSettings())
        assertEquals(1, events.size)
        assertEquals("srv-q1", events.first().serviceId)
        assertEquals(VanVaultNotificationType.QUOTE_READY, events.first().type)
    }

    @Test
    fun `ignores other clients orders strictly`() {
        val tracker = ClientServiceNotificationTracker()
        val myOrder = sampleOrder(id = "srv-my", clientId = "client-1", status = ServiceStatus.ACCEPTED)
        val otherOrder = sampleOrder(id = "srv-other", clientId = "client-2", status = ServiceStatus.ACCEPTED)

        tracker.onOrdersUpdate(UserRole.CLIENT, "client-1", listOf(myOrder, otherOrder), UserSettings())

        val updatedOtherOrder = otherOrder.copy(
            status = ServiceStatus.ARRIVED,
            arrivedNotifiedAt = 50_000L
        )
        val events = tracker.onOrdersUpdate(
            UserRole.CLIENT,
            "client-1",
            listOf(myOrder, updatedOtherOrder),
            UserSettings()
        )
        assertTrue(events.isEmpty())
    }

    @Test
    fun `ignores technician and admin roles and resets state cleanly`() {
        val tracker = ClientServiceNotificationTracker()
        val pending = sampleOrder(id = "srv-1", clientId = "user-1", status = ServiceStatus.ACCEPTED)
        val arrived = pending.copy(status = ServiceStatus.ARRIVED, arrivedNotifiedAt = 15_000L)

        // Técnico no recibe notificaciones
        assertTrue(
            tracker.onOrdersUpdate(UserRole.TECHNICIAN, "user-1", listOf(pending), UserSettings()).isEmpty()
        )
        assertTrue(
            tracker.onOrdersUpdate(UserRole.TECHNICIAN, "user-1", listOf(arrived), UserSettings()).isEmpty()
        )

        // Admin no recibe notificaciones
        assertTrue(
            tracker.onOrdersUpdate(UserRole.ADMIN, "user-1", listOf(pending), UserSettings()).isEmpty()
        )
        assertTrue(
            tracker.onOrdersUpdate(UserRole.ADMIN, "user-1", listOf(arrived), UserSettings()).isEmpty()
        )

        // Si un cliente estaba sembrado y cambia a otro rol o uid vacío, se reinicia el estado
        tracker.onOrdersUpdate(UserRole.CLIENT, "client-1", listOf(pending.copy(clientId = "client-1")), UserSettings())
        assertTrue(
            tracker.onOrdersUpdate(UserRole.TECHNICIAN, "tech-1", listOf(arrived.copy(clientId = "client-1")), UserSettings()).isEmpty()
        )
        assertTrue(
            tracker.onOrdersUpdate(UserRole.CLIENT, "", listOf(arrived.copy(clientId = "client-1")), UserSettings()).isEmpty()
        )

        // Al volver como CLIENT, vuelve a sembrar sin spam para órdenes ya en ARRIVED
        assertTrue(
            tracker.onOrdersUpdate(
                UserRole.CLIENT,
                "client-1",
                listOf(arrived.copy(clientId = "client-1")),
                UserSettings()
            ).isEmpty()
        )
    }

    @Test
    fun `respects UserSettings master and granular notification toggles`() {
        val tracker = ClientServiceNotificationTracker()
        val o1 = sampleOrder(id = "srv-1", status = ServiceStatus.ACCEPTED)
        val o2 = sampleOrder(id = "srv-2", status = ServiceStatus.IN_TRANSIT)
        val o3 = sampleOrder(id = "srv-3", status = ServiceStatus.PENDING_QUOTE)

        tracker.onOrdersUpdate(UserRole.CLIENT, "client-1", listOf(o1, o2, o3), UserSettings())

        // 1. Switch maestro desactivado -> suprime todas
        val allDisabled = UserSettings(
            isNotificationsEnabled = false,
            notifyTechOnWay = true,
            notifyTechArrived = true
        )
        val suppressedMaster = tracker.onOrdersUpdate(
            UserRole.CLIENT,
            "client-1",
            listOf(
                o1.copy(status = ServiceStatus.IN_TRANSIT),
                o2.copy(status = ServiceStatus.ARRIVED, arrivedNotifiedAt = 5_000L),
                o3.copy(status = ServiceStatus.QUOTED)
            ),
            allDisabled
        )
        assertTrue(suppressedMaster.isEmpty())

        // 2. notifyTechOnWay desactivado suprime IN_TRANSIT pero permite ARRIVED y QUOTED
        val tracker2 = ClientServiceNotificationTracker()
        tracker2.onOrdersUpdate(UserRole.CLIENT, "client-1", listOf(o1, o2, o3), UserSettings())
        val noOnWaySettings = UserSettings(
            isNotificationsEnabled = true,
            notifyTechOnWay = false,
            notifyTechArrived = true
        )
        val eventsNoOnWay = tracker2.onOrdersUpdate(
            UserRole.CLIENT,
            "client-1",
            listOf(
                o1.copy(status = ServiceStatus.IN_TRANSIT),
                o2.copy(status = ServiceStatus.ARRIVED, arrivedNotifiedAt = 6_000L),
                o3.copy(status = ServiceStatus.QUOTED)
            ),
            noOnWaySettings
        )
        assertEquals(
            setOf(VanVaultNotificationType.TECHNICIAN_ARRIVED, VanVaultNotificationType.QUOTE_READY),
            eventsNoOnWay.map { it.type }.toSet()
        )

        // 3. notifyTechArrived desactivado suprime ARRIVED y re-notificación pero permite IN_TRANSIT y QUOTED
        val tracker3 = ClientServiceNotificationTracker()
        tracker3.onOrdersUpdate(UserRole.CLIENT, "client-1", listOf(o1, o2, o3), UserSettings())
        val noArrivedSettings = UserSettings(
            isNotificationsEnabled = true,
            notifyTechOnWay = true,
            notifyTechArrived = false
        )
        val eventsNoArrived = tracker3.onOrdersUpdate(
            UserRole.CLIENT,
            "client-1",
            listOf(
                o1.copy(status = ServiceStatus.IN_TRANSIT),
                o2.copy(status = ServiceStatus.ARRIVED, arrivedNotifiedAt = 7_000L),
                o3.copy(status = ServiceStatus.QUOTED)
            ),
            noArrivedSettings
        )
        assertEquals(
            setOf(VanVaultNotificationType.TECHNICIAN_ON_WAY, VanVaultNotificationType.QUOTE_READY),
            eventsNoArrived.map { it.type }.toSet()
        )
    }

    @Test
    fun `switching client UID resets tracker and re-seeds new client silently`() {
        val tracker = ClientServiceNotificationTracker()
        val clientAOrder = sampleOrder(id = "srv-a", clientId = "client-A", status = ServiceStatus.ACCEPTED)
        val clientBOrder = sampleOrder(id = "srv-b", clientId = "client-B", status = ServiceStatus.ARRIVED, arrivedNotifiedAt = 10_000L)

        // Sembrar cliente A
        assertTrue(
            tracker.onOrdersUpdate(UserRole.CLIENT, "client-A", listOf(clientAOrder, clientBOrder), UserSettings()).isEmpty()
        )

        // Cambiar a cliente B: su orden ya ARRIVED se siembra sin spam
        assertTrue(
            tracker.onOrdersUpdate(UserRole.CLIENT, "client-B", listOf(clientAOrder, clientBOrder), UserSettings()).isEmpty()
        )

        // Ahora un aumento de arrivedNotifiedAt en cliente B sí notifica
        val clientBUpdated = clientBOrder.copy(arrivedNotifiedAt = 25_000L)
        val eventsForB = tracker.onOrdersUpdate(UserRole.CLIENT, "client-B", listOf(clientAOrder, clientBUpdated), UserSettings())
        assertEquals(1, eventsForB.size)
        assertEquals("srv-b", eventsForB.first().serviceId)
        assertEquals(VanVaultNotificationType.TECHNICIAN_ARRIVED, eventsForB.first().type)

        // Volver a cliente A con su orden ya en IN_TRANSIT re-siembra sin spam
        val clientAInTransit = clientAOrder.copy(status = ServiceStatus.IN_TRANSIT)
        assertTrue(
            tracker.onOrdersUpdate(UserRole.CLIENT, "client-A", listOf(clientAInTransit, clientBUpdated), UserSettings()).isEmpty()
        )
    }

    @Test
    fun `prunes removed orders so stale IDs do not accumulate`() {
        val tracker = ClientServiceNotificationTracker()
        val order = sampleOrder(id = "srv-temp", status = ServiceStatus.ARRIVED, arrivedNotifiedAt = 10_000L)

        // Sembrar con la orden activa
        assertTrue(tracker.onOrdersUpdate(UserRole.CLIENT, "client-1", listOf(order), UserSettings()).isEmpty())
        // La orden desaparece del snapshot
        assertTrue(tracker.onOrdersUpdate(UserRole.CLIENT, "client-1", emptyList(), UserSettings()).isEmpty())
        // Si reaparece en IN_TRANSIT, se trata como nueva porque la entrada previa fue purgada
        val events = tracker.onOrdersUpdate(
            UserRole.CLIENT,
            "client-1",
            listOf(order.copy(status = ServiceStatus.IN_TRANSIT, arrivedNotifiedAt = 0L)),
            UserSettings()
        )
        assertEquals(1, events.size)
        assertEquals(VanVaultNotificationType.TECHNICIAN_ON_WAY, events.first().type)
    }

    @Test
    fun `localized notification content builds Spanish and English copy for QUOTE_READY`() {
        val event = ClientNotificationEvent(
            serviceId = "srv-9",
            type = VanVaultNotificationType.QUOTE_READY,
            technicianName = "Ana Torres",
            address = "Carrera 7 #45-10"
        )

        val (esTitle, esBody) = ClientServiceNotificationObserver.buildNotificationContent(
            event = event,
            language = Language.SPANISH_MX
        )
        assertEquals("Cotización lista", esTitle)
        assertTrue(esBody.contains("Tu técnico envió una cotización para tu servicio."))
        assertTrue(esBody.contains("Ana Torres"))
        assertTrue(esBody.contains("Carrera 7 #45-10"))

        val (enTitle, enBody) = ClientServiceNotificationObserver.buildNotificationContent(
            event = event,
            language = Language.ENGLISH_US
        )
        assertEquals("Quote ready", enTitle)
        assertTrue(enBody.contains("Your technician sent a quote for your service."))
        assertTrue(enBody.contains("Ana Torres"))
        assertTrue(enBody.contains("Carrera 7 #45-10"))
    }
}
