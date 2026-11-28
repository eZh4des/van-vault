package com.vanvault.android.ui.util

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Utilidad pura Kotlin de TOTP (RFC 6238) / HOTP (RFC 4226) compatible con Google Authenticator.
 *
 * Usa HMAC-SHA1, pasos de 30 segundos, códigos de 6 dígitos y secretos codificados en Base32
 * (RFC 4648 sin padding).
 */
object TotpHelper {

    private const val BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
    private const val HMAC_SHA1_ALGORITHM = "HmacSHA1"
    private val secureRandom = SecureRandom()

    /**
     * Genera un secreto criptográficamente seguro codificado en Base32 sin padding.
     *
     * @param numBytes Cantidad de bytes aleatorios (por defecto 20 bytes = 160 bits = 32 chars Base32).
     */
    fun generateSecret(numBytes: Int = 20): String {
        require(numBytes > 0) { "numBytes must be positive" }
        val bytes = ByteArray(numBytes)
        secureRandom.nextBytes(bytes)
        return encodeBase32(bytes)
    }

    /**
     * Codifica un arreglo de bytes a Base32 (RFC 4648, alfabeto A-Z2-7, sin padding '=').
     */
    fun encodeBase32(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val output = StringBuilder((bytes.size * 8 + 4) / 5)
        var buffer = 0
        var bitsLeft = 0
        for (byte in bytes) {
            buffer = (buffer shl 8) or (byte.toInt() and 0xFF)
            bitsLeft += 8
            while (bitsLeft >= 5) {
                bitsLeft -= 5
                output.append(BASE32_ALPHABET[(buffer ushr bitsLeft) and 0x1F])
            }
        }
        if (bitsLeft > 0) {
            output.append(BASE32_ALPHABET[(buffer shl (5 - bitsLeft)) and 0x1F])
        }
        return output.toString()
    }

    /**
     * Decodifica una cadena Base32 (RFC 4648) a bytes.
     * Tolera minúsculas, espacios, guiones y relleno '=' opcional.
     */
    fun decodeBase32(base32: String): ByteArray {
        val normalized = normalizeBase32(base32)
        if (normalized.isEmpty()) return ByteArray(0)

        val output = ByteArray((normalized.length * 5) / 8)
        var buffer = 0
        var bitsLeft = 0
        var outIndex = 0
        for (ch in normalized) {
            val value = when (ch) {
                in 'A'..'Z' -> ch - 'A'
                in '2'..'7' -> ch - '2' + 26
                else -> throw IllegalArgumentException("Invalid Base32 character: '$ch'")
            }
            buffer = (buffer shl 5) or value
            bitsLeft += 5
            if (bitsLeft >= 8) {
                bitsLeft -= 8
                output[outIndex++] = ((buffer ushr bitsLeft) and 0xFF).toByte()
            }
        }
        return if (outIndex == output.size) output else output.copyOf(outIndex)
    }

    /**
     * Construye el URI estándar `otpauth://totp/...` reconocido por Google Authenticator.
     */
    fun buildOtpAuthUri(
        email: String,
        secret: String,
        issuer: String = "VanVault"
    ): String {
        val cleanSecret = normalizeBase32(secret)
        val encodedIssuerLabel = percentEncode(issuer.trim(), allowAt = false)
        val encodedEmailLabel = percentEncode(email.trim(), allowAt = true)
        val encodedIssuerParam = percentEncode(issuer.trim(), allowAt = false)
        val encodedSecretParam = percentEncode(cleanSecret, allowAt = false)

        return "otpauth://totp/$encodedIssuerLabel:$encodedEmailLabel" +
            "?secret=$encodedSecretParam" +
            "&issuer=$encodedIssuerParam" +
            "&algorithm=SHA1" +
            "&digits=6" +
            "&period=30"
    }

    /**
     * Genera el código TOTP de [digits] dígitos para el instante [timeMillis].
     */
    fun generateCode(
        secret: String,
        timeMillis: Long = System.currentTimeMillis(),
        periodSeconds: Long = 30L,
        digits: Int = 6
    ): String {
        require(periodSeconds > 0L) { "periodSeconds must be positive" }
        require(digits in 1..9) { "digits must be between 1 and 9" }
        val key = decodeBase32(secret)
        require(key.isNotEmpty()) { "Secret must not be empty" }
        val counter = Math.floorDiv(timeMillis, periodSeconds * 1000L)
        return generateHotp(key = key, counter = counter, digits = digits)
    }

    /**
     * Verifica un código TOTP permitiendo un margen de ±[window] pasos de 30 segundos
     * para absorber pequeñas desviaciones de reloj entre el dispositivo y Google Authenticator.
     */
    fun verifyCode(
        secret: String,
        code: String,
        timeMillis: Long = System.currentTimeMillis(),
        window: Int = 1
    ): Boolean {
        val normalizedCode = code.trim()
        if (normalizedCode.length != 6 || !normalizedCode.all { it.isDigit() }) {
            return false
        }
        if (window < 0) return false

        val key = try {
            decodeBase32(secret)
        } catch (_: IllegalArgumentException) {
            return false
        }
        if (key.isEmpty()) return false

        val currentStep = Math.floorDiv(timeMillis, 30_000L)
        val providedBytes = normalizedCode.toByteArray(StandardCharsets.US_ASCII)

        for (offset in -window..window) {
            val candidateCounter = currentStep + offset
            if (candidateCounter < 0L) continue
            val expected = generateHotp(key = key, counter = candidateCounter, digits = 6)
            if (MessageDigest.isEqual(expected.toByteArray(StandardCharsets.US_ASCII), providedBytes)) {
                return true
            }
        }
        return false
    }

    private fun generateHotp(key: ByteArray, counter: Long, digits: Int): String {
        val counterBytes = ByteArray(8)
        var value = counter
        for (i in 7 downTo 0) {
            counterBytes[i] = (value and 0xFFL).toByte()
            value = value ushr 8
        }

        val mac = Mac.getInstance(HMAC_SHA1_ALGORITHM)
        mac.init(SecretKeySpec(key, HMAC_SHA1_ALGORITHM))
        val hash = mac.doFinal(counterBytes)

        val offset = hash[hash.size - 1].toInt() and 0x0F
        val binaryCode = ((hash[offset].toInt() and 0x7F) shl 24) or
            ((hash[offset + 1].toInt() and 0xFF) shl 16) or
            ((hash[offset + 2].toInt() and 0xFF) shl 8) or
            (hash[offset + 3].toInt() and 0xFF)

        var modulo = 1
        repeat(digits) { modulo *= 10 }
        val otp = binaryCode % modulo
        return otp.toString().padStart(digits, '0')
    }

    private fun normalizeBase32(base32: String): String =
        base32
            .uppercase(Locale.US)
            .filterNot { it == ' ' || it == '-' || it == '\t' || it == '\n' || it == '\r' }
            .trimEnd('=')

    private fun percentEncode(input: String, allowAt: Boolean): String {
        val bytes = input.toByteArray(StandardCharsets.UTF_8)
        val sb = StringBuilder(bytes.size)
        for (b in bytes) {
            val c = b.toInt() and 0xFF
            val isUnreserved = (c in 'A'.code..'Z'.code) ||
                (c in 'a'.code..'z'.code) ||
                (c in '0'.code..'9'.code) ||
                c == '-'.code || c == '_'.code || c == '.'.code || c == '~'.code ||
                (allowAt && c == '@'.code)
            if (isUnreserved) {
                sb.append(c.toChar())
            } else {
                sb.append('%')
                sb.append(HEX_CHARS[c ushr 4])
                sb.append(HEX_CHARS[c and 0x0F])
            }
        }
        return sb.toString()
    }

    private const val HEX_CHARS = "0123456789ABCDEF"
}
