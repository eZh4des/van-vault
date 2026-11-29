package com.vanvault.android.ui.util

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.vanvault.android.domain.model.ColombianPhoneValidator
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

enum class WhatsAppLaunchResult {
    OPENED,
    INVALID_PHONE,
    NO_APP_AVAILABLE
}

/**
 * Helper centralizado para contactar al cliente mediante WhatsApp (`https://wa.me/57...`)
 * usando números celulares colombianos validados por [ColombianPhoneValidator].
 */
object WhatsAppContactHelper {

    fun buildWhatsAppUrl(
        rawPhone: String?,
        clientName: String = "",
        technicianName: String = "",
        address: String = "",
        isEnglish: Boolean = false
    ): String? {
        val e164NoPlus = ColombianPhoneValidator.toWhatsAppColombiaNumber(rawPhone) ?: return null
        val message = buildContextualMessage(
            clientName = clientName,
            technicianName = technicianName,
            address = address,
            isEnglish = isEnglish
        )
        val encoded = URLEncoder.encode(message, StandardCharsets.UTF_8.name())
            .replace("+", "%20")
        return "https://wa.me/$e164NoPlus?text=$encoded"
    }

    fun openWhatsAppChat(
        context: Context,
        rawPhone: String?,
        clientName: String = "",
        technicianName: String = "",
        address: String = "",
        isEnglish: Boolean = false
    ): WhatsAppLaunchResult {
        val url = buildWhatsAppUrl(
            rawPhone = rawPhone,
            clientName = clientName,
            technicianName = technicianName,
            address = address,
            isEnglish = isEnglish
        ) ?: return WhatsAppLaunchResult.INVALID_PHONE

        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }

        return try {
            context.startActivity(intent)
            WhatsAppLaunchResult.OPENED
        } catch (_: ActivityNotFoundException) {
            WhatsAppLaunchResult.NO_APP_AVAILABLE
        } catch (_: SecurityException) {
            WhatsAppLaunchResult.NO_APP_AVAILABLE
        }
    }

    private fun buildContextualMessage(
        clientName: String,
        technicianName: String,
        address: String,
        isEnglish: Boolean
    ): String {
        val cleanClient = clientName.trim()
        val cleanTech = technicianName.trim()
        val cleanAddress = address.trim()

        return if (isEnglish) {
            val greeting = if (cleanClient.isNotBlank()) "Hello $cleanClient," else "Hello,"
            val identity = if (cleanTech.isNotBlank()) {
                "I'm $cleanTech, your VanVault technician."
            } else {
                "I'm your VanVault technician."
            }
            val contextClause = if (cleanAddress.isNotBlank()) {
                "I'm contacting you regarding your scheduled service at $cleanAddress."
            } else {
                "I'm contacting you regarding your scheduled service."
            }
            "$greeting $identity $contextClause"
        } else {
            val greeting = if (cleanClient.isNotBlank()) "Hola $cleanClient," else "Hola,"
            val identity = if (cleanTech.isNotBlank()) {
                "soy $cleanTech, tu técnico de VanVault."
            } else {
                "soy tu técnico de VanVault."
            }
            val contextClause = if (cleanAddress.isNotBlank()) {
                "Me comunico por tu servicio programado en $cleanAddress."
            } else {
                "Me comunico por tu servicio programado."
            }
            "$greeting $identity $contextClause"
        }
    }
}
