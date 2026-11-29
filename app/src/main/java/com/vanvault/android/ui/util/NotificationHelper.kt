package com.vanvault.android.ui.util

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.vanvault.android.R

enum class VanVaultNotificationType {
    PROBLEM_REPORTED,
    TECHNICIAN_ON_WAY,
    TECHNICIAN_ARRIVED,
    QUOTE_READY
}

/**
 * Helper centralizado para notificaciones locales de eventos de servicio en VanVault.
 *
 * Crea el canal de notificaciones en API 26+, valida el permiso `POST_NOTIFICATIONS` en API 33+
 * y despacha notificaciones accesibles con [NotificationCompat.BigTextStyle].
 */
object NotificationHelper {

    const val CHANNEL_ID = "vanvault_service_updates"

    private const val CHANNEL_NAME = "VanVault Service Updates"
    private const val CHANNEL_DESCRIPTION = "Actualizaciones de servicios, reportes y llegada del técnico."
    private const val NOTIFICATION_ID_BASE = 2100

    /**
     * Garantiza que el canal de notificaciones exista en Android 8.0 (API 26) o superior.
     */
    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = CHANNEL_DESCRIPTION
                enableVibration(true)
            }
            manager.createNotificationChannel(channel)
        }
    }

    /**
     * Devuelve `true` si la app cuenta con permiso para mostrar notificaciones.
     * En API < 33 el permiso se concede al instalar; en API 33+ verifica `POST_NOTIFICATIONS`.
     */
    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return true
        }
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Muestra una notificación push local si el permiso fue concedido por el usuario.
     */
    @SuppressLint("MissingPermission")
    fun showNotification(
        context: Context,
        type: VanVaultNotificationType,
        title: String,
        body: String,
        serviceId: String? = null
    ) {
        if (!hasNotificationPermission(context)) return

        ensureChannel(context)

        val notificationId = computeNotificationId(type = type, serviceId = serviceId)
        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val pendingIntent = launchIntent?.let { intent ->
            PendingIntent.getActivity(
                context,
                notificationId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_cube)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .apply {
                if (pendingIntent != null) {
                    setContentIntent(pendingIntent)
                }
            }
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // El permiso fue revocado entre la verificación y el despacho.
        }
    }

    internal fun computeNotificationId(
        type: VanVaultNotificationType,
        serviceId: String? = null
    ): Int {
        val trimmedId = serviceId?.trim().orEmpty()
        return if (trimmedId.isNotEmpty()) {
            NOTIFICATION_ID_BASE + type.ordinal * 2048 + (trimmedId.hashCode() and 0x3FF) + 1
        } else {
            NOTIFICATION_ID_BASE + type.ordinal * 2048
        }
    }
}
