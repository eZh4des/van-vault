package com.vanvault.android.domain.model

/**
 * Validador y normalizador canónico de números celulares de Colombia (+57).
 *
 * Validación oficial en 3 capas compartida por UI, casos de uso, repositorios,
 * sincronización offline y `database.rules.json`:
 *  1. **Formato nacional exacto**: 10 dígitos numéricos iniciando por `3` (`^3[0-9]{9}$`).
 *  2. **Prefijos móviles oficiales asignados por la CRC de Colombia**:
 *     `300–305`, `310–319`, `320–324`, `333`, `350–351`.
 *  3. **Filtro antifraude de números ficticios**: rechaza dígitos repetidos (`3333333333`,
 *     `3000000000`, `3100000001`), secuencias aritméticas (`3001234567`, `3123456789`,
 *     `3109876543`) y patrones periódicos artificiales (`3001212121`, `3103103103`),
 *     sin generar falsos rechazos sobre líneas reales activas en Colombia.
 */
object ColombianPhoneValidator {
    const val REQUIRED_DIGITS = 10
    const val COUNTRY_CALLING_CODE = "57"
    const val EXAMPLE_NUMBER = "3004582910"
    const val EXAMPLE_FORMATTED = "+57 300 458 2910"

    /** Formato base de celular colombiano (10 dígitos iniciando por 3). */
    val REGEX = Regex("^3[0-9]{9}$")

    /**
     * Prefijos móviles oficiales asignados por la CRC de Colombia:
     * 300–305, 310–319, 320–324, 333 y 350–351.
     */
    val CRC_MOBILE_REGEX = Regex("^3(0[0-5]|1[0-9]|2[0-4]|33|5[0-1])[0-9]{7}$")

    private val SIX_OR_MORE_SAME_CONSECUTIVE_REGEX = Regex("(\\d)\\1{5,}")
    private const val MAX_SEQUENTIAL_RUN_ALLOWED = 5

    /**
     * Limpia una entrada de texto (por ejemplo, en un campo editable) dejando solo
     * dígitos ASCII. Si el usuario pega un número colombiano completo con código de
     * país (`57` + 10 dígitos iniciando en `3`), elimina el prefijo `"57"` y limita
     * el resultado a [REQUIRED_DIGITS] dígitos.
     */
    fun sanitizeInput(raw: String): String {
        val digitsOnly = raw.filter { it in '0'..'9' }
        val withoutCountryCode = if (
            digitsOnly.length == 12 &&
            digitsOnly.startsWith("${COUNTRY_CALLING_CODE}3")
        ) {
            digitsOnly.removePrefix(COUNTRY_CALLING_CODE)
        } else {
            digitsOnly
        }
        return withoutCountryCode.take(REQUIRED_DIGITS)
    }

    /**
     * Normaliza un teléfono colombiano a 10 dígitos válidos según formato, prefijo oficial CRC
     * y filtro antifraude, o devuelve `null` si es inválido o ficticio.
     */
    fun normalizeOrNull(raw: String?): String? {
        val candidate = extractCandidateDigits(raw) ?: return null
        if (!CRC_MOBILE_REGEX.matches(candidate)) return null
        if (isObviouslyFakeNumber(candidate)) return null
        return candidate
    }

    /** Devuelve `true` únicamente si [raw] pasa formato, prefijo oficial CRC y filtro antifraude. */
    fun isValid(raw: String?): Boolean = normalizeOrNull(raw) != null

    /**
     * Indica si un número de 10 dígitos corresponde a un bloque móvil oficial asignado por la CRC.
     */
    fun hasValidCrcPrefix(tenDigits: String): Boolean =
        CRC_MOBILE_REGEX.matches(tenDigits)

    /**
     * Detecta patrones claramente ficticios o de prueba en un número de 10 dígitos:
     *  - Todos los 10 dígitos iguales (`3333333333`) o los 7 dígitos de abonado iguales (`3000000000`).
     *  - 6 o más dígitos idénticos consecutivos en cualquier posición (`3100000001`, `3205555559`).
     *  - Secuencias ascendentes o descendentes consecutivas de 6 o más dígitos (`3001234567`,
     *    `3123456789`, `3109876543`).
     *  - Patrones periódicos exactos de 2 o 3 cifras en el abonado o número completo
     *    (`3001212121`, `3103103103`, `3001231231`).
     */
    fun isObviouslyFakeNumber(tenDigits: String): Boolean {
        if (tenDigits.length != REQUIRED_DIGITS || !tenDigits.all { it in '0'..'9' }) return true

        val subscriber = tenDigits.substring(3)

        // 1. Todos los dígitos iguales o todo el abonado (7 dígitos) igual
        if (tenDigits.toSet().size == 1 || subscriber.toSet().size == 1) return true

        // 2. 6 o más dígitos iguales consecutivos (ej. 3100000001, 3205555551)
        if (SIX_OR_MORE_SAME_CONSECUTIVE_REGEX.containsMatchIn(tenDigits)) return true

        // 3. Secuencia aritmética ascendente o descendente de 6+ dígitos (ej. 3001234567, 3123456789, 3109876543)
        if (longestSequentialRun(tenDigits) > MAX_SEQUENTIAL_RUN_ALLOWED) return true

        // 4. Patrón periódico exacto en el abonado (ABABABA) o en todo el número (ABCABCABCA)
        if (isPeriodicPattern(subscriber, period = 2)) return true
        if (isPeriodicPattern(tenDigits, period = 3)) return true

        return false
    }

    /**
     * Devuelve un mensaje de error claro en español o inglés si el teléfono es inválido o ficticio,
     * o `null` cuando el número es válido y creíble.
     */
    fun validateErrorMessage(raw: String?, isEnglish: Boolean = false): String? {
        if (raw.isNullOrBlank()) {
            return if (isEnglish) {
                "Mobile phone number is required."
            } else {
                "El número de celular es obligatorio."
            }
        }
        if (normalizeOrNull(raw) != null) return null

        if (raw.any { it.isLetter() }) {
            return if (isEnglish) {
                "Enter digits only for the Colombian mobile number (e.g. 300 458 2910)."
            } else {
                "Ingresa solo números para el celular colombiano (ej. 300 458 2910)."
            }
        }

        val candidate = extractCandidateDigits(raw).orEmpty()

        return when {
            candidate.isEmpty() -> if (isEnglish) {
                "Mobile phone number is required."
            } else {
                "El número de celular es obligatorio."
            }

            !candidate.startsWith("3") -> if (isEnglish) {
                "Must be a Colombian mobile number starting with 3 (e.g. 300 458 2910)."
            } else {
                "Debe ser un celular colombiano que empiece por 3 (ej. 300 458 2910)."
            }

            candidate.length != REQUIRED_DIGITS -> if (isEnglish) {
                "Colombian mobile number must have exactly 10 digits (e.g. 300 458 2910)."
            } else {
                "El celular colombiano debe tener exactamente 10 dígitos (ej. 300 458 2910)."
            }

            !hasValidCrcPrefix(candidate) -> if (isEnglish) {
                "Invalid Colombian mobile operator prefix (${candidate.substring(0, 3)}). Enter a valid CRC number (300–305, 310–324, 333, 350–351)."
            } else {
                "El prefijo ${candidate.substring(0, 3)} no corresponde a un operador móvil válido en Colombia (CRC: 300–305, 310–324, 333, 350–351)."
            }

            isObviouslyFakeNumber(candidate) -> if (isEnglish) {
                "This number looks fictitious or repetitive. Enter a real Colombian WhatsApp mobile number."
            } else {
                "El número ingresado parece ficticio o repetitivo. Ingresa un número celular real de Colombia."
            }

            else -> if (isEnglish) {
                "Enter a valid 10-digit Colombian mobile number starting with 3."
            } else {
                "Ingresa un celular colombiano válido de 10 dígitos que empiece por 3."
            }
        }
    }

    /**
     * Formatea un celular colombiano válido como `"300 458 2910"`.
     * Si no es válido, devuelve el texto recortado (`raw?.trim().orEmpty()`).
     */
    fun formatForDisplay(raw: String?): String {
        val normalized = normalizeOrNull(raw) ?: return raw?.trim().orEmpty()
        return "${normalized.substring(0, 3)} ${normalized.substring(3, 6)} ${normalized.substring(6, 10)}"
    }

    /**
     * Devuelve el número en formato internacional sin `+` listo para WhatsApp
     * (ej. `"573004582910"`), o `null` si no es un celular colombiano válido.
     */
    fun toWhatsAppColombiaNumber(raw: String?): String? =
        normalizeOrNull(raw)?.let { "$COUNTRY_CALLING_CODE$it" }

    private fun extractCandidateDigits(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        if (raw.any { it.isLetter() }) return null
        val digitsOnly = raw.filter { it in '0'..'9' }
        return if (
            digitsOnly.length == 12 &&
            digitsOnly.startsWith("${COUNTRY_CALLING_CODE}3")
        ) {
            digitsOnly.removePrefix(COUNTRY_CALLING_CODE)
        } else {
            digitsOnly
        }
    }

    private fun longestSequentialRun(digits: String): Int {
        if (digits.isEmpty()) return 0
        var ascRun = 1
        var descRun = 1
        var maxRun = 1
        for (i in 1 until digits.length) {
            val diff = digits[i].digitToInt() - digits[i - 1].digitToInt()
            ascRun = if (diff == 1) ascRun + 1 else 1
            descRun = if (diff == -1) descRun + 1 else 1
            if (ascRun > maxRun) maxRun = ascRun
            if (descRun > maxRun) maxRun = descRun
        }
        return maxRun
    }

    private fun isPeriodicPattern(text: String, period: Int): Boolean {
        if (text.length <= period) return false
        for (i in period until text.length) {
            if (text[i] != text[i % period]) return false
        }
        return true
    }
}
