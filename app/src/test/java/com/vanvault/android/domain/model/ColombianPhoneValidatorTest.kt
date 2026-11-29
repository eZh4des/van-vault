package com.vanvault.android.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests unitarios para [ColombianPhoneValidator]:
 * formato nacional + prefijos móviles oficiales CRC Colombia + filtro antifraude.
 */
class ColombianPhoneValidatorTest {

    @Test
    fun `constants expose realistic canonical Colombian phone metadata`() {
        assertEquals(10, ColombianPhoneValidator.REQUIRED_DIGITS)
        assertEquals("57", ColombianPhoneValidator.COUNTRY_CALLING_CODE)
        assertEquals("3004582910", ColombianPhoneValidator.EXAMPLE_NUMBER)
        assertEquals("+57 300 458 2910", ColombianPhoneValidator.EXAMPLE_FORMATTED)
        assertTrue(ColombianPhoneValidator.isValid(ColombianPhoneValidator.EXAMPLE_NUMBER))
    }

    @Test
    fun `valid Colombian mobile numbers across all official CRC blocks are accepted`() {
        val validNumbers = listOf(
            "3004582910", // 300–305
            "3059182746",
            "3107428391", // 310–319
            "3158294013",
            "3196047285",
            "3204918275", // 320–324
            "3246109824",
            "3332904817", // 333 (nuevos bloques OMV CRC)
            "3508194726", // 350–351 (WOM / Avantel)
            "3517402938",
            "3105505505"  // Línea comercial vanity legítima (no periódica exacta)
        )
        for (number in validNumbers) {
            assertTrue("Expected valid CRC number: $number", ColombianPhoneValidator.isValid(number))
            assertEquals(number, ColombianPhoneValidator.normalizeOrNull(number))
            assertNull(ColombianPhoneValidator.validateErrorMessage(number, isEnglish = false))
            assertNull(ColombianPhoneValidator.validateErrorMessage(number, isEnglish = true))
        }
    }

    @Test
    fun `formatted and +57 pasted numbers normalize to canonical 10 digits`() {
        assertEquals("3004582910", ColombianPhoneValidator.normalizeOrNull("+57 300 458 2910"))
        assertEquals("3004582910", ColombianPhoneValidator.normalizeOrNull("573004582910"))
        assertEquals("3004582910", ColombianPhoneValidator.normalizeOrNull("(+57) 300-458-2910"))
        assertEquals("3004582910", ColombianPhoneValidator.normalizeOrNull("300-458-2910"))
        assertEquals("3158294013", ColombianPhoneValidator.normalizeOrNull("  315 829 4013  "))
        assertTrue(ColombianPhoneValidator.isValid("+57 300 458 2910"))
    }

    @Test
    fun `unassigned non-CRC prefixes starting with 3 are rejected`() {
        val invalidPrefixes = listOf(
            "3064582910",
            "3094582910",
            "3254582910",
            "3304582910",
            "3344582910",
            "3404582910",
            "3524582910",
            "3604582910",
            "3804582910",
            "3994582910"
        )
        for (number in invalidPrefixes) {
            assertFalse("Expected CRC prefix rejection for $number", ColombianPhoneValidator.hasValidCrcPrefix(number))
            assertFalse("Expected invalid: $number", ColombianPhoneValidator.isValid(number))
            assertNull(ColombianPhoneValidator.normalizeOrNull(number))
            val esError = ColombianPhoneValidator.validateErrorMessage(number, isEnglish = false)
            val enError = ColombianPhoneValidator.validateErrorMessage(number, isEnglish = true)
            assertNotNull(esError)
            assertTrue(esError!!.contains("CRC"))
            assertNotNull(enError)
            assertTrue(enError!!.contains("CRC"))
        }
    }

    @Test
    fun `obviously fake, repeated, sequential and periodic numbers are rejected`() {
        val fakeNumbers = listOf(
            "3333333333", // 10 dígitos iguales
            "3000000000", // 7 dígitos de abonado iguales
            "3101111111",
            "3159999999",
            "3100000001", // 6 ceros consecutivos
            "3205555551", // 6 cincos consecutivos
            "3001234567", // Secuencia ascendente 1234567
            "3123456789", // Secuencia ascendente 123456789
            "3109876543", // Secuencia descendente 9876543
            "3207654321", // Secuencia descendente 7654321
            "3000123456", // Secuencia ascendente 0123456
            "3001212121", // Patrón periódico ABABABA en abonado
            "3102525252", // Patrón periódico ABABABA en abonado
            "3103103103", // Patrón periódico ABCABCABCA completo
            "3003003003"  // Patrón periódico ABCABCABCA completo
        )
        for (number in fakeNumbers) {
            assertTrue("Expected fake detection for $number", ColombianPhoneValidator.isObviouslyFakeNumber(number))
            assertFalse("Expected invalid fake number: $number", ColombianPhoneValidator.isValid(number))
            assertNull(ColombianPhoneValidator.normalizeOrNull(number))
            val esError = ColombianPhoneValidator.validateErrorMessage(number, isEnglish = false)
            val enError = ColombianPhoneValidator.validateErrorMessage(number, isEnglish = true)
            assertNotNull(esError)
            assertTrue("Expected anti-fake ES message for $number, got: $esError", esError!!.contains("ficticio"))
            assertNotNull(enError)
            assertTrue("Expected anti-fake EN message for $number, got: $enError", enError!!.contains("fictitious"))
        }
    }

    @Test
    fun `null, blank, wrong prefix, wrong length, letters and non-CO numbers are rejected`() {
        val invalidInputs = listOf(
            null,
            "",
            "   ",
            "6014582910",
            "5512345678",
            "2004582910",
            "1004582910",
            "0004582910",
            "300458291",    // 9 dígitos
            "30045829101",  // 11 dígitos
            "300458291a",   // letras
            "+52 55 1234 5678",
            "+1 555 123 4567"
        )
        for (input in invalidInputs) {
            assertFalse("Expected invalid: $input", ColombianPhoneValidator.isValid(input))
            assertNull(ColombianPhoneValidator.normalizeOrNull(input))
            assertNotNull(ColombianPhoneValidator.validateErrorMessage(input, isEnglish = false))
            assertNotNull(ColombianPhoneValidator.validateErrorMessage(input, isEnglish = true))
        }
    }

    @Test
    fun `sanitizeInput strips non-digits, removes +57 prefix on 12-digit paste, and caps at 10`() {
        assertEquals("3004582910", ColombianPhoneValidator.sanitizeInput("+57 300 458 2910"))
        assertEquals("3004582910", ColombianPhoneValidator.sanitizeInput("573004582910"))
        assertEquals("3004582910", ColombianPhoneValidator.sanitizeInput("300-458-2910"))
        assertEquals("3004582910", ColombianPhoneValidator.sanitizeInput("30045829109999"))
        assertEquals("315829", ColombianPhoneValidator.sanitizeInput("abc315-829xyz"))
    }

    @Test
    fun `formatForDisplay and toWhatsAppColombiaNumber work for valid numbers`() {
        assertEquals("300 458 2910", ColombianPhoneValidator.formatForDisplay("3004582910"))
        assertEquals("300 458 2910", ColombianPhoneValidator.formatForDisplay("+57 300 458 2910"))
        assertEquals("573004582910", ColombianPhoneValidator.toWhatsAppColombiaNumber("3004582910"))
        assertEquals("573004582910", ColombianPhoneValidator.toWhatsAppColombiaNumber("+57 300 458 2910"))
        assertNull(ColombianPhoneValidator.toWhatsAppColombiaNumber("3333333333"))
        assertNull(ColombianPhoneValidator.toWhatsAppColombiaNumber("3994582910"))
    }
}
