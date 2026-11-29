package com.vanvault.android.data.sync

import android.content.Context
import com.vanvault.android.domain.model.Language
import com.vanvault.android.domain.model.ServiceOrder
import com.vanvault.android.domain.model.ServiceStatus
import com.vanvault.android.domain.model.UserRole
import com.vanvault.android.domain.model.UserSettings
import com.vanvault.android.domain.repository.ServiceRepository
import com.vanvault.android.domain.repository.SettingsRepository
import com.vanvault.android.domain.repository.UserRepository
import com.vanvault.android.ui.i18n.stringsFor
import com.vanvault.android.ui.util.NotificationHelper
import com.vanvault.android.ui.util.VanVaultNotificationType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

data class ClientNotificationEvent(
    val serviceId: String,
    val type: VanVaultNotificationType,
    val technicianName: String,
    val address: String
)

private data class OrderNotificationSnapshot(
    val status: ServiceStatus,
    val arrivedNotifiedAt: Long
)

/**
 * Rastreador puro (sin dependencias de Android) de transiciones de órdenes de servicio
 * para clientes autenticados.
 *
 * - Si el rol no es [UserRole.CLIENT] o el `uid` está vacío, reinicia el estado y no emite nada.
 * - Filtra estrictamente a órdenes con `order.clientId == uid`.
 * - En el primer snapshot de un cliente (cold-start o cambio de sesión), siembra el estado
 *   en silencio sin disparar notificaciones repetidas.
 * - Detecta transiciones a [ServiceStatus.ARRIVED] (o incrementos de `arrivedNotifiedAt`),
 *   [ServiceStatus.IN_TRANSIT] y [ServiceStatus.QUOTED], respetando [UserSettings].
 */
class ClientServiceNotificationTracker {

    private var seededUid: String? = null
    private val lastSeen = mutableMapOf<String, OrderNotificationSnapshot>()

    @Synchronized
    fun reset() {
        seededUid = null
        lastSeen.clear()
    }

    @Synchronized
    fun onOrdersUpdate(
        role: UserRole?,
        uid: String?,
        orders: List<ServiceOrder>,
        settings: UserSettings = UserSettings()
    ): List<ClientNotificationEvent> {
        if (role != UserRole.CLIENT || uid.isNullOrBlank()) {
            reset()
            return emptyList()
        }

        val clientOrders = orders.filter { it.clientId == uid }

        if (uid != seededUid) {
            lastSeen.clear()
            seededUid = uid
            for (order in clientOrders) {
                lastSeen[order.id] = OrderNotificationSnapshot(
                    status = order.status,
                    arrivedNotifiedAt = order.arrivedNotifiedAt
                )
            }
            return emptyList()
        }

        val events = mutableListOf<ClientNotificationEvent>()
        val activeIds = HashSet<String>(clientOrders.size)

        for (order in clientOrders) {
            activeIds.add(order.id)
            val prev = lastSeen[order.id]
            val currentSnapshot = OrderNotificationSnapshot(
                status = order.status,
                arrivedNotifiedAt = order.arrivedNotifiedAt
            )

            val arrivedTriggered =
                (order.status == ServiceStatus.ARRIVED && prev?.status != ServiceStatus.ARRIVED) ||
                    (order.arrivedNotifiedAt > 0L && order.arrivedNotifiedAt > (prev?.arrivedNotifiedAt ?: 0L))

            val eventType: VanVaultNotificationType? = when {
                arrivedTriggered -> {
                    if (settings.isNotificationsEnabled && settings.notifyTechArrived) {
                        VanVaultNotificationType.TECHNICIAN_ARRIVED
                    } else {
                        null
                    }
                }
                order.status == ServiceStatus.IN_TRANSIT && prev?.status != ServiceStatus.IN_TRANSIT -> {
                    if (settings.isNotificationsEnabled && settings.notifyTechOnWay) {
                        VanVaultNotificationType.TECHNICIAN_ON_WAY
                    } else {
                        null
                    }
                }
                order.status == ServiceStatus.QUOTED && prev?.status != ServiceStatus.QUOTED -> {
                    if (settings.isNotificationsEnabled) {
                        VanVaultNotificationType.QUOTE_READY
                    } else {
                        null
                    }
                }
                else -> null
            }

            if (eventType != null) {
                events.add(
                    ClientNotificationEvent(
                        serviceId = order.id,
                        type = eventType,
                        technicianName = order.technicianName.trim(),
                        address = order.fullAddress.ifBlank { order.address.trim() }
                    )
                )
            }

            lastSeen[order.id] = currentSnapshot
        }

        val iterator = lastSeen.keys.iterator()
        while (iterator.hasNext()) {
            if (iterator.next() !in activeIds) {
                iterator.remove()
            }
        }

        return events
    }
}

/**
 * Observador global en segundo plano que entrega notificaciones locales al cliente
 * cuando su servicio recibe cotización, el técnico inicia el recorrido o llega al sitio.
 */
@Singleton
class ClientServiceNotificationObserver @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val userRepository: UserRepository,
    private val serviceRepository: ServiceRepository,
    private val settingsRepository: SettingsRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val started = AtomicBoolean(false)
    private val tracker = ClientServiceNotificationTracker()

    @OptIn(ExperimentalCoroutinesApi::class)
    fun start() {
        if (!started.compareAndSet(false, true)) return

        scope.launch {
            userRepository.observeCurrentProfile()
                .distinctUntilChanged { old, new ->
                    old?.uid == new?.uid && old?.role == new?.role
                }
                .catch {
                    tracker.reset()
                }
                .flatMapLatest { profile ->
                    if (profile == null || profile.role != UserRole.CLIENT || profile.uid.isBlank()) {
                        tracker.reset()
                        emptyFlow()
                    } else {
                        serviceRepository.observeServices()
                            .catch {
                                // Ignorar fallos transitorios de RTDB sin interrumpir el proceso.
                            }
                            .map { orders -> profile to orders }
                    }
                }
                .collect { (profile, orders) ->
                    val settings = try {
                        settingsRepository.settings.firstOrNull() ?: UserSettings()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Throwable) {
                        UserSettings()
                    }

                    val events = tracker.onOrdersUpdate(
                        role = profile.role,
                        uid = profile.uid,
                        orders = orders,
                        settings = settings
                    )

                    for (event in events) {
                        val (title, body) = buildNotificationContent(
                            event = event,
                            language = settings.language
                        )
                        NotificationHelper.showNotification(
                            context = context,
                            type = event.type,
                            title = title,
                            body = body,
                            serviceId = event.serviceId
                        )
                    }
                }
        }
    }

    internal companion object {
        fun buildNotificationContent(
            event: ClientNotificationEvent,
            language: Language
        ): Pair<String, String> {
            val strings = stringsFor(language)
            val isEnglish = language == Language.ENGLISH_US
            val detailSuffix = buildDetailSuffix(
                technicianName = event.technicianName,
                address = event.address,
                isEnglish = isEnglish
            )

            return when (event.type) {
                VanVaultNotificationType.TECHNICIAN_ARRIVED -> {
                    strings.notifTechArrivedTitle to appendDetail(
                        strings.notifTechArrivedDesc,
                        detailSuffix
                    )
                }
                VanVaultNotificationType.TECHNICIAN_ON_WAY -> {
                    strings.notifTechOnWayTitle to appendDetail(
                        strings.notifTechOnWayDesc,
                        detailSuffix
                    )
                }
                VanVaultNotificationType.QUOTE_READY -> {
                    val title = if (isEnglish) "Quote ready" else "Cotización lista"
                    val baseBody = if (isEnglish) {
                        "Your technician sent a quote for your service."
                    } else {
                        "Tu técnico envió una cotización para tu servicio."
                    }
                    title to appendDetail(baseBody, detailSuffix)
                }
                VanVaultNotificationType.PROBLEM_REPORTED -> {
                    strings.notifProblemReportedTitle to appendDetail(
                        strings.notifProblemReportedDesc,
                        detailSuffix
                    )
                }
            }
        }

        private fun buildDetailSuffix(
            technicianName: String,
            address: String,
            isEnglish: Boolean
        ): String {
            val parts = mutableListOf<String>()
            val cleanTech = technicianName.trim()
            val cleanAddress = address.trim()
            if (cleanTech.isNotBlank()) {
                val label = if (isEnglish) "Technician" else "Técnico"
                parts.add("$label: $cleanTech")
            }
            if (cleanAddress.isNotBlank()) {
                parts.add(cleanAddress)
            }
            return parts.joinToString(" · ")
        }

        private fun appendDetail(baseBody: String, detailSuffix: String): String =
            if (detailSuffix.isBlank()) baseBody else "$baseBody $detailSuffix"
    }
}
