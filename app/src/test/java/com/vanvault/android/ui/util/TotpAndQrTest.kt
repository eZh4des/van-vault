package com.vanvault.android.ui.util

import java.nio.charset.StandardCharsets
import kotlin.math.abs
import kotlin.math.max
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TotpAndQrTest {

    companion object {
        // RFC 4226 / RFC 6238 shared secret: ASCII "12345678901234567890"
        private const val RFC_SECRET_ASCII = "12345678901234567890"
        private const val RFC_SECRET_BASE32 = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"
    }

    @Test
    fun base32RoundTripAndSecretGeneration() {
        val rfcBytes = RFC_SECRET_ASCII.toByteArray(StandardCharsets.US_ASCII)
        assertEquals(RFC_SECRET_BASE32, TotpHelper.encodeBase32(rfcBytes))
        assertArrayEquals(rfcBytes, TotpHelper.decodeBase32(RFC_SECRET_BASE32))

        // Tolerates lowercase, spaces, hyphens and '=' padding
        assertArrayEquals(
            rfcBytes,
            TotpHelper.decodeBase32("gezd-gnbv gy3t qojq gezd gnbv gy3t qojq====")
        )

        // Round-trip across all lengths 0..25 bytes
        for (len in 0..25) {
            val raw = ByteArray(len) { ((it * 37 + 13) and 0xFF).toByte() }
            val encoded = TotpHelper.encodeBase32(raw)
            assertTrue("Base32 must only contain A-Z2-7", encoded.all { it in 'A'..'Z' || it in '2'..'7' })
            assertArrayEquals("Round-trip failed for len=$len", raw, TotpHelper.decodeBase32(encoded))
        }

        // Generated 20-byte secret is 32 valid Base32 characters
        val generated = TotpHelper.generateSecret()
        assertEquals(32, generated.length)
        assertEquals(20, TotpHelper.decodeBase32(generated).size)
    }

    @Test
    fun totpMatchesRfc4226AndRfc6238TestVectors() {
        // RFC 4226 Table 1 (counter = floor(timeMillis / 30_000))
        assertEquals("755224", TotpHelper.generateCode(RFC_SECRET_BASE32, timeMillis = 0L))
        assertEquals("287082", TotpHelper.generateCode(RFC_SECRET_BASE32, timeMillis = 30_000L))
        assertEquals("359152", TotpHelper.generateCode(RFC_SECRET_BASE32, timeMillis = 60_000L))
        assertEquals("969429", TotpHelper.generateCode(RFC_SECRET_BASE32, timeMillis = 90_000L))

        // RFC 6238 Appendix B (SHA1, T0=0, X=30s)
        // T = 59s -> counter = 1 -> 8-digit 94287082, 6-digit 287082
        assertEquals("287082", TotpHelper.generateCode(RFC_SECRET_BASE32, timeMillis = 59_000L))
        assertEquals("94287082", TotpHelper.generateCode(RFC_SECRET_BASE32, timeMillis = 59_000L, digits = 8))
        // T = 1111111109s -> 8-digit 07081804, 6-digit 081804
        assertEquals("07081804", TotpHelper.generateCode(RFC_SECRET_BASE32, timeMillis = 1_111_111_109_000L, digits = 8))
        assertEquals("081804", TotpHelper.generateCode(RFC_SECRET_BASE32, timeMillis = 1_111_111_109_000L, digits = 6))
    }

    @Test
    fun verifyCodeAcceptsCurrentAndAdjacentStepsAndRejectsInvalid() {
        val nowMillis = 1_700_000_100_000L
        val prevCode = TotpHelper.generateCode(RFC_SECRET_BASE32, timeMillis = nowMillis - 30_000L)
        val currentCode = TotpHelper.generateCode(RFC_SECRET_BASE32, timeMillis = nowMillis)
        val nextCode = TotpHelper.generateCode(RFC_SECRET_BASE32, timeMillis = nowMillis + 30_000L)
        val farCode = TotpHelper.generateCode(RFC_SECRET_BASE32, timeMillis = nowMillis + 60_000L)

        assertTrue(TotpHelper.verifyCode(RFC_SECRET_BASE32, currentCode, timeMillis = nowMillis, window = 1))
        assertTrue(TotpHelper.verifyCode(RFC_SECRET_BASE32, prevCode, timeMillis = nowMillis, window = 1))
        assertTrue(TotpHelper.verifyCode(RFC_SECRET_BASE32, nextCode, timeMillis = nowMillis, window = 1))

        assertFalse(TotpHelper.verifyCode(RFC_SECRET_BASE32, farCode, timeMillis = nowMillis, window = 1))
        assertFalse(TotpHelper.verifyCode(RFC_SECRET_BASE32, "000000", timeMillis = nowMillis, window = 1))
        assertFalse(TotpHelper.verifyCode(RFC_SECRET_BASE32, "12345", timeMillis = nowMillis, window = 1))
        assertFalse(TotpHelper.verifyCode(RFC_SECRET_BASE32, "abcdef", timeMillis = nowMillis, window = 1))
        assertFalse(TotpHelper.verifyCode("INVALID!SECRET", currentCode, timeMillis = nowMillis, window = 1))
    }

    @Test
    fun buildOtpAuthUriProducesStandardGoogleAuthenticatorUri() {
        val uri = TotpHelper.buildOtpAuthUri(
            email = "test@vanvault.co",
            secret = "JBSWY3DPEHPK3PXP",
            issuer = "VanVault"
        )
        assertEquals(
            "otpauth://totp/VanVault:test@vanvault.co?secret=JBSWY3DPEHPK3PXP&issuer=VanVault&algorithm=SHA1&digits=6&period=30",
            uri
        )

        val encodedSpaces = TotpHelper.buildOtpAuthUri(
            email = "user+tag@vanvault.co",
            secret = "jbsw y3dp ehpk 3pxp====",
            issuer = "Van Vault"
        )
        assertEquals(
            "otpauth://totp/Van%20Vault:user%2Btag@vanvault.co?secret=JBSWY3DPEHPK3PXP&issuer=Van%20Vault&algorithm=SHA1&digits=6&period=30",
            encodedSpaces
        )
    }

    @Test
    fun qrCodeEncodeOtpAuthUriHasValidSquareMatrixAndThreeFinderPatterns() {
        val uri = "otpauth://totp/VanVault:test@vanvault.co?secret=JBSWY3DPEHPK3PXP&issuer=VanVault"
        val matrix = QrCodeGenerator.encode(uri)

        assertTrue("QR size must be >= 21", matrix.size >= 21)
        assertEquals("QR size must satisfy 17 + 4*version", 1, matrix.size % 4)
        assertEquals(matrix.size * matrix.size, matrix.modules.size)

        // Verify 7x7 finder patterns at all 3 corners: (0,0), (size-7, 0), (0, size-7)
        assertFinderPatternAt(matrix, originX = 0, originY = 0)
        assertFinderPatternAt(matrix, originX = matrix.size - 7, originY = 0)
        assertFinderPatternAt(matrix, originX = 0, originY = matrix.size - 7)

        // Verify white separators adjacent to the 3 finder patterns
        for (i in 0..7) {
            assertFalse("Top-left horizontal separator at ($i, 7)", matrix[i, 7])
            assertFalse("Top-left vertical separator at (7, $i)", matrix[7, i])
            assertFalse("Top-right horizontal separator", matrix[matrix.size - 8 + i, 7])
            assertFalse("Top-right vertical separator", matrix[matrix.size - 8, i])
            assertFalse("Bottom-left horizontal separator", matrix[i, matrix.size - 8])
            assertFalse("Bottom-left vertical separator", matrix[7, matrix.size - 8 + i])
        }

        // Verify timing patterns along row 6 and column 6
        for (i in 8 until matrix.size - 8) {
            assertEquals("Horizontal timing at ($i, 6)", i % 2 == 0, matrix[i, 6])
            assertEquals("Vertical timing at (6, $i)", i % 2 == 0, matrix[6, i])
        }

        // Verify always-dark module at (8, size - 8)
        assertTrue("Fixed dark module must be dark", matrix[8, matrix.size - 8])

        // Full ISO/IEC 18004 decode + Reed-Solomon syndrome verification
        assertEquals(uri, decodeAndVerifyQr(matrix))
    }

    @Test
    fun qrCodeDecodeAndReedSolomonZeroSyndromeAcrossVersions1Through10() {
        val fullTotpUri = TotpHelper.buildOtpAuthUri(
            email = "tecnico.principal@vanvault.com.mx",
            secret = RFC_SECRET_BASE32,
            issuer = "VanVault"
        )
        val cases = listOf(
            "Hi" to QrCodeGenerator.ErrorCorrectionLevel.M, // v1-M (1 block)
            "VanVault 2FA Setup!" to QrCodeGenerator.ErrorCorrectionLevel.M, // v2-M
            "otpauth://totp/VanVault:test@vanvault.co?secret=JBSWY3DPEHPK3PXP&issuer=VanVault" to QrCodeGenerator.ErrorCorrectionLevel.M, // v5-M (2 blocks)
            fullTotpUri to QrCodeGenerator.ErrorCorrectionLevel.M, // v8-M (4 blocks, version info >= 7, short + long blocks!)
            fullTotpUri to QrCodeGenerator.ErrorCorrectionLevel.L, // v7-L (2 blocks, version info >= 7)
            ("A".repeat(205)) to QrCodeGenerator.ErrorCorrectionLevel.M, // v10-M (16-bit char count + 5 blocks, short + long!)
            ("B".repeat(260)) to QrCodeGenerator.ErrorCorrectionLevel.L // v10-L (16-bit char count + 4 blocks, short + long!)
        )

        for ((text, ecLevel) in cases) {
            val matrix = QrCodeGenerator.encode(text, ecLevel)
            assertFinderPatternAt(matrix, 0, 0)
            assertFinderPatternAt(matrix, matrix.size - 7, 0)
            assertFinderPatternAt(matrix, 0, matrix.size - 7)
            assertEquals("Decode mismatch for len=${text.length}, ec=$ecLevel", text, decodeAndVerifyQr(matrix))
        }
    }

    private fun assertFinderPatternAt(matrix: QrMatrix, originX: Int, originY: Int) {
        for (dy in 0..6) {
            for (dx in 0..6) {
                val distFromCenter = max(abs(dx - 3), abs(dy - 3))
                val expectedDark = distFromCenter != 2
                assertEquals(
                    "Finder mismatch at (${originX + dx}, ${originY + dy})",
                    expectedDark,
                    matrix[originX + dx, originY + dy]
                )
            }
        }
    }

    /**
     * Independent ISO/IEC 18004 decoder used to mathematically prove that generated QR matrices
     * have valid BCH format info, valid Golay version info (v >= 7), zero Reed-Solomon error
     * syndromes on every block, and exact Byte-mode UTF-8 payload recovery.
     */
    private fun decodeAndVerifyQr(matrix: QrMatrix): String {
        val size = matrix.size
        val version = (size - 17) / 4
        assertTrue("Version $version out of 1..10", version in 1..10)

        // 1. Read and verify both copies of 15-bit format info
        var fmt1 = 0
        for (i in 0..5) if (matrix[8, i]) fmt1 = fmt1 or (1 shl i)
        if (matrix[8, 7]) fmt1 = fmt1 or (1 shl 6)
        if (matrix[8, 8]) fmt1 = fmt1 or (1 shl 7)
        if (matrix[7, 8]) fmt1 = fmt1 or (1 shl 8)
        for (i in 9..14) if (matrix[14 - i, 8]) fmt1 = fmt1 or (1 shl i)

        var fmt2 = 0
        for (i in 0..7) if (matrix[size - 1 - i, 8]) fmt2 = fmt2 or (1 shl i)
        for (i in 8..14) if (matrix[8, size - 15 + i]) fmt2 = fmt2 or (1 shl i)

        assertEquals("Format info copies must match", fmt1, fmt2)
        val unmaskedFmt = fmt1 xor 0x5412
        var fmtRem = unmaskedFmt
        for (i in 14 downTo 10) {
            if (((fmtRem ushr i) and 1) != 0) fmtRem = fmtRem xor (0x537 shl (i - 10))
        }
        assertEquals("Format BCH remainder must be 0", 0, fmtRem)

        val ecBits = (unmaskedFmt ushr 13) and 0x03
        val mask = (unmaskedFmt ushr 10) and 0x07
        val ecLevel = when (ecBits) {
            0b01 -> QrCodeGenerator.ErrorCorrectionLevel.L
            0b00 -> QrCodeGenerator.ErrorCorrectionLevel.M
            else -> throw AssertionError("Unexpected EC bits: $ecBits")
        }

        // 2. Verify both copies of 18-bit version info for version >= 7
        if (version >= 7) {
            var ver1 = 0
            var ver2 = 0
            for (i in 0 until 18) {
                val a = size - 11 + (i % 3)
                val b = i / 3
                if (matrix[a, b]) ver1 = ver1 or (1 shl i)
                if (matrix[b, a]) ver2 = ver2 or (1 shl i)
            }
            assertEquals("Version info copies must match", ver1, ver2)
            assertEquals("Decoded version mismatch", version, ver1 ushr 12)
            var verRem = ver1
            for (i in 17 downTo 12) {
                if (((verRem ushr i) and 1) != 0) verRem = verRem xor (0x1F25 shl (i - 12))
            }
            assertEquals("Version Golay BCH remainder must be 0", 0, verRem)
        }

        // 3. Reconstruct function-module mask and read unmasked zigzag bits
        val isFunc = buildFunctionMask(size, version)
        val totalCodewords = intArrayOf(26, 44, 70, 100, 134, 172, 196, 242, 292, 346)[version - 1]
        val rawCodewords = ByteArray(totalCodewords)
        var bitIdx = 0
        var right = size - 1
        var upward = true
        while (right >= 1) {
            if (right == 6) right -= 1
            for (vert in 0 until size) {
                val y = if (upward) size - 1 - vert else vert
                for (j in 0..1) {
                    val x = right - j
                    if (!isFunc[y * size + x]) {
                        val dark = matrix[x, y] xor QrCodeGenerator.shouldInvert(mask, x, y)
                        if (bitIdx < totalCodewords * 8 && dark) {
                            val bIdx = bitIdx ushr 3
                            rawCodewords[bIdx] = (rawCodewords[bIdx].toInt() or (1 shl (7 - (bitIdx and 7)))).toByte()
                        }
                        bitIdx++
                    }
                }
            }
            upward = !upward
            right -= 2
        }

        // 4. De-interleave blocks and verify Reed-Solomon syndromes == 0
        val ecPerBlock = if (ecLevel == QrCodeGenerator.ErrorCorrectionLevel.L) {
            intArrayOf(7, 10, 15, 20, 26, 18, 20, 24, 30, 18)[version - 1]
        } else {
            intArrayOf(10, 16, 26, 18, 24, 16, 18, 22, 22, 26)[version - 1]
        }
        val totalBlocks = if (ecLevel == QrCodeGenerator.ErrorCorrectionLevel.L) {
            intArrayOf(1, 1, 1, 1, 1, 2, 2, 2, 2, 4)[version - 1]
        } else {
            intArrayOf(1, 1, 1, 2, 2, 4, 4, 4, 5, 5)[version - 1]
        }
        val shortTotal = totalCodewords / totalBlocks
        val numLong = totalCodewords % totalBlocks
        val numShort = totalBlocks - numLong
        val shortData = shortTotal - ecPerBlock
        val maxData = if (numLong > 0) shortData + 1 else shortData

        val dataBlocks = Array(totalBlocks) { idx ->
            ByteArray(if (idx < numShort) shortData else shortData + 1)
        }
        val ecBlocks = Array(totalBlocks) { ByteArray(ecPerBlock) }

        var pos = 0
        for (i in 0 until maxData) {
            for (b in 0 until totalBlocks) {
                if (i < dataBlocks[b].size) {
                    dataBlocks[b][i] = rawCodewords[pos++]
                }
            }
        }
        for (i in 0 until ecPerBlock) {
            for (b in 0 until totalBlocks) {
                ecBlocks[b][i] = rawCodewords[pos++]
            }
        }

        // Check RS syndrome S_k = P(alpha^k) == 0 for k = 0 until ecPerBlock
        for (b in 0 until totalBlocks) {
            val codeword = dataBlocks[b] + ecBlocks[b]
            var alphaPow = 1
            for (k in 0 until ecPerBlock) {
                var eval = 0
                for (byte in codeword) {
                    eval = QrCodeGenerator.gfMultiply(eval, alphaPow) xor (byte.toInt() and 0xFF)
                }
                assertEquals("Non-zero RS syndrome in block $b root $k", 0, eval)
                alphaPow = QrCodeGenerator.gfMultiply(alphaPow, 2)
            }
        }

        // 5. Concatenate data blocks and decode Byte-mode stream
        val dataBytes = dataBlocks.fold(ByteArray(0)) { acc, blk -> acc + blk }
        var rBit = 0
        fun readBits(count: Int): Int {
            var v = 0
            repeat(count) {
                val bit = (dataBytes[rBit ushr 3].toInt() ushr (7 - (rBit and 7))) and 1
                v = (v shl 1) or bit
                rBit++
            }
            return v
        }

        assertEquals("Expected Byte mode (0100)", 0b0100, readBits(4))
        val byteLen = readBits(if (version <= 9) 8 else 16)
        val decoded = ByteArray(byteLen) { readBits(8).toByte() }
        return String(decoded, StandardCharsets.UTF_8)
    }

    private fun buildFunctionMask(size: Int, version: Int): BooleanArray {
        val isFunc = BooleanArray(size * size)
        fun mark(x: Int, y: Int) {
            if (x in 0 until size && y in 0 until size) isFunc[y * size + x] = true
        }
        for (i in 0 until size) {
            mark(i, 6)
            mark(6, i)
        }
        for ((cx, cy) in listOf(3 to 3, (size - 4) to 3, 3 to (size - 4))) {
            for (dy in -4..4) for (dx in -4..4) mark(cx + dx, cy + dy)
        }
        val alignTable = arrayOf(
            intArrayOf(), intArrayOf(6, 18), intArrayOf(6, 22), intArrayOf(6, 26),
            intArrayOf(6, 30), intArrayOf(6, 34), intArrayOf(6, 22, 38),
            intArrayOf(6, 24, 42), intArrayOf(6, 26, 46), intArrayOf(6, 28, 50)
        )[version - 1]
        for (i in alignTable.indices) {
            for (j in alignTable.indices) {
                val corner = (i == 0 && j == 0) ||
                    (i == 0 && j == alignTable.lastIndex) ||
                    (i == alignTable.lastIndex && j == 0)
                if (!corner) {
                    for (dy in -2..2) for (dx in -2..2) mark(alignTable[i] + dx, alignTable[j] + dy)
                }
            }
        }
        for (i in 0..8) {
            mark(8, i)
            mark(i, 8)
        }
        for (i in 0..7) {
            mark(size - 1 - i, 8)
            mark(8, size - 1 - i)
        }
        if (version >= 7) {
            for (i in 0 until 18) {
                val a = size - 11 + (i % 3)
                val b = i / 3
                mark(a, b)
                mark(b, a)
            }
        }
        return isFunc
    }
}
