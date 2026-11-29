package com.vanvault.android.ui.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/**
 * Tests unitarios para [WhatsAppContactHelper].
 */
class WhatsAppContactHelperTest {

    @Test
    fun `valid 10-digit Colombian mobile builds wa_me URL with percent-20 encoded Spanish message`() {
        val url = WhatsAppContactHelper.buildWhatsAppUrl(
            rawPhone = "3004582910",
            clientName = "Laura Gómez",
            technicianName = "Carlos Ruiz",
            address = "Calle 10 #5-20",
            isEnglish = false
        )

        assertNotNull(url)
        val nonNullUrl = url!!
        assertTrue(
            "Expected wa.me/573004582910 prefix, got: $nonNullUrl",
            nonNullUrl.startsWith("https://wa.me/573004582910?text=")
        )
        val queryText = nonNullUrl.substringAfter("?text=")
        assertFalse("Query must use %20 instead of + for spaces: $queryText", queryText.contains("+"))
        assertTrue("Query must encode spaces as %20: $queryText", queryText.contains("%20"))

        val decoded = URLDecoder.decode(queryText, StandardCharsets.UTF_8.name())
        assertTrue(decoded.contains("Hola Laura Gómez"))
        assertTrue(decoded.contains("Carlos Ruiz"))
        assertTrue(decoded.contains("Calle 10 #5-20"))
    }

    @Test
    fun `valid +57 formatted Colombian mobile builds wa_me URL with percent-20 encoded English message`() {
        val url = WhatsAppContactHelper.buildWhatsAppUrl(
            rawPhone = "+57 315 829 4013",
            clientName = "Laura Gomez",
            technicianName = "Carlos Ruiz",
            address = "10th Street #5-20",
            isEnglish = true
        )

        assertNotNull(url)
        val nonNullUrl = url!!
        assertTrue(
            "Expected wa.me/573158294013 prefix, got: $nonNullUrl",
            nonNullUrl.startsWith("https://wa.me/573158294013?text=")
        )
        val queryText = nonNullUrl.substringAfter("?text=")
        assertFalse("Query must use %20 instead of + for spaces: $queryText", queryText.contains("+"))
        assertTrue("Query must encode spaces as %20: $queryText", queryText.contains("%20"))

        val decoded = URLDecoder.decode(queryText, StandardCharsets.UTF_8.name())
        assertTrue(decoded.contains("Hello Laura Gomez"))
        assertTrue(decoded.contains("Carlos Ruiz"))
        assertTrue(decoded.contains("10th Street #5-20"))
    }

    @Test
    fun `valid 12-digit 57-prefixed phone with default optional fields builds clean URL`() {
        val urlEs = WhatsAppContactHelper.buildWhatsAppUrl(rawPhone = "573107428391", isEnglish = false)
        assertNotNull(urlEs)
        assertTrue(urlEs!!.startsWith("https://wa.me/573107428391?text="))
        assertFalse(urlEs.substringAfter("?text=").contains("+"))

        val urlEn = WhatsAppContactHelper.buildWhatsAppUrl(rawPhone = "573107428391", isEnglish = true)
        assertNotNull(urlEn)
        assertTrue(urlEn!!.startsWith("https://wa.me/573107428391?text="))
        assertFalse(urlEn.substringAfter("?text=").contains("+"))
    }

    @Test
    fun `rejects null, blank, invalid, non-CRC, non-Colombian and fake phones`() {
        val invalidPhones = listOf(
            null,
            "",
            "   ",
            "3333333333",
            "3000000000",
            "3001234567",
            "3109876543",
            "3994582910",
            "6014582910",
            "300458291",
            "30045829101",
            "+1 555 123 4567",
            "abc3004582910"
        )

        for (phone in invalidPhones) {
            assertNull(
                "Expected null URL for invalid phone: $phone",
                WhatsAppContactHelper.buildWhatsAppUrl(rawPhone = phone)
            )
        }
    }
}
