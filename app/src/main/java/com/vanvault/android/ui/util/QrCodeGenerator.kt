package com.vanvault.android.ui.util

import java.nio.charset.StandardCharsets
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Matriz cuadrada de módulos QR.
 *
 * @property size Dimensión del lado en módulos (21 para versión 1 hasta 57 para versión 10).
 * @property modules Arreglo lineal en orden fila-mayor (`y * size + x`), `true` = módulo oscuro.
 */
data class QrMatrix(
    val size: Int,
    val modules: BooleanArray
) {
    init {
        require(size > 0 && modules.size == size * size) {
            "QrMatrix requires size > 0 and modules.size == size * size"
        }
    }

    /**
     * Devuelve `true` si el módulo en la columna [x] y fila [y] es oscuro.
     */
    operator fun get(x: Int, y: Int): Boolean {
        require(x in 0 until size && y in 0 until size) {
            "Coordinates ($x, $y) out of bounds for QR size $size"
        }
        return modules[y * size + x]
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is QrMatrix) return false
        return size == other.size && modules.contentEquals(other.modules)
    }

    override fun hashCode(): Int {
        var result = size
        result = 31 * result + modules.contentHashCode()
        return result
    }
}

/**
 * Codificador ISO/IEC 18004 de códigos QR puro en Kotlin sin dependencias externas.
 *
 * Soporta modo Byte (UTF-8), niveles de corrección de errores L y M, versiones 1 a 10
 * (hasta 213 bytes en nivel M y 271 bytes en nivel L), selección automática de la versión
 * mínima y elección óptima de máscara (0..7) mediante las 4 reglas de penalización del estándar.
 */
object QrCodeGenerator {

    enum class ErrorCorrectionLevel(internal val formatBits: Int) {
        /** ~7 % de recuperación de errores (hasta 271 bytes en v10). */
        L(0b01),

        /** ~15 % de recuperación de errores (hasta 213 bytes en v10; recomendado para 2FA). */
        M(0b00)
    }

    private data class VersionSpec(
        val version: Int,
        val totalCodewords: Int,
        val ecCodewordsL: Int,
        val blocksL: Int,
        val ecCodewordsM: Int,
        val blocksM: Int,
        val alignmentCenters: IntArray
    ) {
        fun ecCodewordsPerBlock(ecLevel: ErrorCorrectionLevel): Int = when (ecLevel) {
            ErrorCorrectionLevel.L -> ecCodewordsL
            ErrorCorrectionLevel.M -> ecCodewordsM
        }

        fun totalBlocks(ecLevel: ErrorCorrectionLevel): Int = when (ecLevel) {
            ErrorCorrectionLevel.L -> blocksL
            ErrorCorrectionLevel.M -> blocksM
        }

        fun dataCodewords(ecLevel: ErrorCorrectionLevel): Int =
            totalCodewords - ecCodewordsPerBlock(ecLevel) * totalBlocks(ecLevel)
    }

    // ISO/IEC 18004 Tabla 9 y Anexo E Tabla E.1 (Versiones 1..10)
    private val VERSION_SPECS = arrayOf(
        VersionSpec(1, 26, 7, 1, 10, 1, intArrayOf()),
        VersionSpec(2, 44, 10, 1, 16, 1, intArrayOf(6, 18)),
        VersionSpec(3, 70, 15, 1, 26, 1, intArrayOf(6, 22)),
        VersionSpec(4, 100, 20, 1, 18, 2, intArrayOf(6, 26)),
        VersionSpec(5, 134, 26, 1, 24, 2, intArrayOf(6, 30)),
        VersionSpec(6, 172, 18, 2, 16, 4, intArrayOf(6, 34)),
        VersionSpec(7, 196, 20, 2, 18, 4, intArrayOf(6, 22, 38)),
        VersionSpec(8, 242, 24, 2, 22, 4, intArrayOf(6, 24, 42)),
        VersionSpec(9, 292, 30, 2, 22, 5, intArrayOf(6, 26, 46)),
        VersionSpec(10, 346, 18, 4, 26, 5, intArrayOf(6, 28, 50))
    )

    private const val MODE_BYTE = 0b0100
    private const val PAD_CODEWORD_1 = 0xEC
    private const val PAD_CODEWORD_2 = 0x11
    private const val FORMAT_BCH_POLY = 0x537
    private const val FORMAT_MASK = 0x5412
    private const val VERSION_BCH_POLY = 0x1F25

    /**
     * Codifica [content] (UTF-8 en modo Byte) en una [QrMatrix] válida conforme a ISO/IEC 18004.
     *
     * @param content Texto o URI a codificar (por ejemplo `otpauth://totp/...`).
     * @param ecLevel Nivel de corrección de errores (`M` por defecto).
     * @throws IllegalArgumentException si el contenido excede la capacidad de la versión 10.
     */
    fun encode(
        content: String,
        ecLevel: ErrorCorrectionLevel = ErrorCorrectionLevel.M
    ): QrMatrix {
        val payload = content.toByteArray(StandardCharsets.UTF_8)
        val spec = selectVersion(payload.size, ecLevel)
        val dataCodewords = buildDataCodewords(payload, spec, ecLevel)
        val finalCodewords = addErrorCorrectionAndInterleave(dataCodewords, spec, ecLevel)

        val size = 17 + 4 * spec.version
        val baseModules = BooleanArray(size * size)
        val isFunction = BooleanArray(size * size)

        drawFunctionPatterns(baseModules, isFunction, size, spec, ecLevel)
        drawCodewords(baseModules, isFunction, size, finalCodewords)

        var bestMask = 0
        var bestPenalty = Int.MAX_VALUE
        var bestModules = baseModules

        for (mask in 0..7) {
            val candidate = baseModules.copyOf()
            applyMask(candidate, isFunction, size, mask)
            drawFormatBits(candidate, isFunction, size, ecLevel, mask)
            val penalty = computePenaltyScore(candidate, size)
            if (penalty < bestPenalty) {
                bestPenalty = penalty
                bestMask = mask
                bestModules = candidate
            }
        }

        // Asegura que los bits de formato coincidan exactamente con la máscara elegida
        drawFormatBits(bestModules, isFunction, size, ecLevel, bestMask)
        return QrMatrix(size = size, modules = bestModules)
    }

    private fun selectVersion(byteLength: Int, ecLevel: ErrorCorrectionLevel): VersionSpec {
        for (spec in VERSION_SPECS) {
            val countBits = if (spec.version <= 9) 8 else 16
            val requiredBits = 4 + countBits + byteLength * 8
            val availableBits = spec.dataCodewords(ecLevel) * 8
            if (requiredBits <= availableBits) {
                return spec
            }
        }
        val maxBytes = (VERSION_SPECS.last().dataCodewords(ecLevel) * 8 - 20) / 8
        throw IllegalArgumentException(
            "Content length ($byteLength bytes) exceeds QR v10 capacity ($maxBytes bytes) for EC level $ecLevel"
        )
    }

    private fun buildDataCodewords(
        payload: ByteArray,
        spec: VersionSpec,
        ecLevel: ErrorCorrectionLevel
    ): ByteArray {
        val totalDataCodewords = spec.dataCodewords(ecLevel)
        val totalDataBits = totalDataCodewords * 8
        val bits = BitBuffer(totalDataBits)

        // Modo Byte (0100) + indicador de longitud (8 bits v1..9, 16 bits v10)
        bits.appendBits(MODE_BYTE, 4)
        val countBits = if (spec.version <= 9) 8 else 16
        bits.appendBits(payload.size, countBits)

        for (b in payload) {
            bits.appendBits(b.toInt() and 0xFF, 8)
        }

        // Terminador de hasta 4 ceros
        val terminatorBits = min(4, totalDataBits - bits.length)
        bits.appendBits(0, terminatorBits)

        // Alineamiento a frontera de byte
        val padToByte = (8 - (bits.length % 8)) % 8
        bits.appendBits(0, padToByte)

        // Bytes de relleno alternados 0xEC y 0x11
        var toggle = true
        while (bits.length < totalDataBits) {
            bits.appendBits(if (toggle) PAD_CODEWORD_1 else PAD_CODEWORD_2, 8)
            toggle = !toggle
        }

        return bits.toByteArray()
    }

    private fun addErrorCorrectionAndInterleave(
        dataCodewords: ByteArray,
        spec: VersionSpec,
        ecLevel: ErrorCorrectionLevel
    ): ByteArray {
        val ecPerBlock = spec.ecCodewordsPerBlock(ecLevel)
        val totalBlocks = spec.totalBlocks(ecLevel)
        val shortBlockTotal = spec.totalCodewords / totalBlocks
        val numLongBlocks = spec.totalCodewords % totalBlocks
        val numShortBlocks = totalBlocks - numLongBlocks
        val shortBlockDataLen = shortBlockTotal - ecPerBlock

        val dataBlocks = ArrayList<ByteArray>(totalBlocks)
        val ecBlocks = ArrayList<ByteArray>(totalBlocks)
        val rsGenerator = buildReedSolomonGenerator(ecPerBlock)

        var offset = 0
        for (blockIdx in 0 until totalBlocks) {
            val blockLen = if (blockIdx < numShortBlocks) shortBlockDataLen else shortBlockDataLen + 1
            val block = dataCodewords.copyOfRange(offset, offset + blockLen)
            offset += blockLen
            dataBlocks.add(block)
            ecBlocks.add(computeReedSolomon(block, rsGenerator))
        }

        val result = ByteArray(spec.totalCodewords)
        var outIndex = 0
        val maxDataLen = if (numLongBlocks > 0) shortBlockDataLen + 1 else shortBlockDataLen

        for (i in 0 until maxDataLen) {
            for (block in dataBlocks) {
                if (i < block.size) {
                    result[outIndex++] = block[i]
                }
            }
        }
        for (i in 0 until ecPerBlock) {
            for (ec in ecBlocks) {
                result[outIndex++] = ec[i]
            }
        }

        return result
    }

    /**
     * Multiplicación en GF(256) con polinomio primitivo 0x11D (x^8 + x^4 + x^3 + x^2 + 1).
     */
    internal fun gfMultiply(x: Int, y: Int): Int {
        var a = x and 0xFF
        var b = y and 0xFF
        var result = 0
        repeat(8) {
            if ((b and 1) != 0) result = result xor a
            val hiBit = a and 0x80
            a = (a shl 1) and 0xFF
            if (hiBit != 0) a = a xor 0x1D
            b = b ushr 1
        }
        return result
    }

    /**
     * Construye el polinomio generador Reed-Solomon de grado [degree] (excluyendo el 1 líder).
     */
    private fun buildReedSolomonGenerator(degree: Int): IntArray {
        var poly = IntArray(1) { 1 }
        var root = 1
        repeat(degree) {
            val next = IntArray(poly.size + 1)
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMultiply(poly[j], root)
            }
            poly = next
            root = gfMultiply(root, 2)
        }
        return poly.copyOfRange(1, poly.size)
    }

    private fun computeReedSolomon(data: ByteArray, generatorNoLead: IntArray): ByteArray {
        val ecCount = generatorNoLead.size
        val remainder = IntArray(ecCount)
        for (byte in data) {
            val factor = (byte.toInt() and 0xFF) xor remainder[0]
            System.arraycopy(remainder, 1, remainder, 0, ecCount - 1)
            remainder[ecCount - 1] = 0
            for (i in 0 until ecCount) {
                remainder[i] = remainder[i] xor gfMultiply(generatorNoLead[i], factor)
            }
        }
        return ByteArray(ecCount) { remainder[it].toByte() }
    }

    private fun drawFunctionPatterns(
        modules: BooleanArray,
        isFunction: BooleanArray,
        size: Int,
        spec: VersionSpec,
        ecLevel: ErrorCorrectionLevel
    ) {
        // 1. Patrones de sincronización (Timing patterns)
        for (i in 0 until size) {
            val dark = (i % 2) == 0
            setFunction(modules, isFunction, size, i, 6, dark)
            setFunction(modules, isFunction, size, 6, i, dark)
        }

        // 2. Patrones buscadores (Finder patterns 7x7 + separador blanco)
        drawFinderPattern(modules, isFunction, size, 3, 3)
        drawFinderPattern(modules, isFunction, size, size - 4, 3)
        drawFinderPattern(modules, isFunction, size, 3, size - 4)

        // 3. Patrones de alineamiento (Alignment patterns 5x5)
        val coords = spec.alignmentCenters
        for (i in coords.indices) {
            for (j in coords.indices) {
                val overlapsTopLeft = i == 0 && j == 0
                val overlapsBottomLeft = i == 0 && j == coords.lastIndex
                val overlapsTopRight = i == coords.lastIndex && j == 0
                if (!overlapsTopLeft && !overlapsBottomLeft && !overlapsTopRight) {
                    drawAlignmentPattern(modules, isFunction, size, coords[i], coords[j])
                }
            }
        }

        // 4. Reserva de información de formato y módulo oscuro fijo
        drawFormatBits(modules, isFunction, size, ecLevel, mask = 0)

        // 5. Información de versión (para versión >= 7)
        if (spec.version >= 7) {
            drawVersionBits(modules, isFunction, size, spec.version)
        }
    }

    private fun drawFinderPattern(
        modules: BooleanArray,
        isFunction: BooleanArray,
        size: Int,
        centerX: Int,
        centerY: Int
    ) {
        for (dy in -4..4) {
            for (dx in -4..4) {
                val x = centerX + dx
                val y = centerY + dy
                if (x in 0 until size && y in 0 until size) {
                    val dist = max(abs(dx), abs(dy))
                    val dark = dist != 2 && dist != 4
                    setFunction(modules, isFunction, size, x, y, dark)
                }
            }
        }
    }

    private fun drawAlignmentPattern(
        modules: BooleanArray,
        isFunction: BooleanArray,
        size: Int,
        centerX: Int,
        centerY: Int
    ) {
        for (dy in -2..2) {
            for (dx in -2..2) {
                val dist = max(abs(dx), abs(dy))
                setFunction(modules, isFunction, size, centerX + dx, centerY + dy, dist != 1)
            }
        }
    }

    private fun drawFormatBits(
        modules: BooleanArray,
        isFunction: BooleanArray,
        size: Int,
        ecLevel: ErrorCorrectionLevel,
        mask: Int
    ) {
        val data = (ecLevel.formatBits shl 3) or (mask and 0x07)
        var rem = data shl 10
        for (i in 14 downTo 10) {
            if (((rem ushr i) and 1) != 0) {
                rem = rem xor (FORMAT_BCH_POLY shl (i - 10))
            }
        }
        val bits = ((data shl 10) or rem) xor FORMAT_MASK

        // Primera copia (alrededor del finder superior izquierdo)
        for (i in 0..5) {
            setFunction(modules, isFunction, size, 8, i, ((bits ushr i) and 1) != 0)
        }
        setFunction(modules, isFunction, size, 8, 7, ((bits ushr 6) and 1) != 0)
        setFunction(modules, isFunction, size, 8, 8, ((bits ushr 7) and 1) != 0)
        setFunction(modules, isFunction, size, 7, 8, ((bits ushr 8) and 1) != 0)
        for (i in 9..14) {
            setFunction(modules, isFunction, size, 14 - i, 8, ((bits ushr i) and 1) != 0)
        }

        // Segunda copia (superior derecha + inferior izquierda) + módulo oscuro fijo
        for (i in 0..7) {
            setFunction(modules, isFunction, size, size - 1 - i, 8, ((bits ushr i) and 1) != 0)
        }
        for (i in 8..14) {
            setFunction(modules, isFunction, size, 8, size - 15 + i, ((bits ushr i) and 1) != 0)
        }
        setFunction(modules, isFunction, size, 8, size - 8, true)
    }

    private fun drawVersionBits(
        modules: BooleanArray,
        isFunction: BooleanArray,
        size: Int,
        version: Int
    ) {
        var rem = version shl 12
        for (i in 17 downTo 12) {
            if (((rem ushr i) and 1) != 0) {
                rem = rem xor (VERSION_BCH_POLY shl (i - 12))
            }
        }
        val bits = (version shl 12) or rem

        for (i in 0 until 18) {
            val dark = ((bits ushr i) and 1) != 0
            val a = size - 11 + (i % 3)
            val b = i / 3
            setFunction(modules, isFunction, size, a, b, dark)
            setFunction(modules, isFunction, size, b, a, dark)
        }
    }

    private fun drawCodewords(
        modules: BooleanArray,
        isFunction: BooleanArray,
        size: Int,
        codewords: ByteArray
    ) {
        var bitIndex = 0
        val totalBits = codewords.size * 8
        var right = size - 1
        var upward = true

        while (right >= 1) {
            if (right == 6) {
                right -= 1
            }
            for (vert in 0 until size) {
                val y = if (upward) size - 1 - vert else vert
                for (j in 0..1) {
                    val x = right - j
                    val idx = y * size + x
                    if (!isFunction[idx]) {
                        val dark = if (bitIndex < totalBits) {
                            ((codewords[bitIndex ushr 3].toInt() ushr (7 - (bitIndex and 7))) and 1) != 0
                        } else {
                            false
                        }
                        modules[idx] = dark
                        bitIndex++
                    }
                }
            }
            upward = !upward
            right -= 2
        }
    }

    private fun applyMask(
        modules: BooleanArray,
        isFunction: BooleanArray,
        size: Int,
        mask: Int
    ) {
        for (y in 0 until size) {
            for (x in 0 until size) {
                val idx = y * size + x
                if (!isFunction[idx] && shouldInvert(mask, x, y)) {
                    modules[idx] = !modules[idx]
                }
            }
        }
    }

    internal fun shouldInvert(mask: Int, x: Int, y: Int): Boolean = when (mask) {
        0 -> (y + x) % 2 == 0
        1 -> y % 2 == 0
        2 -> x % 3 == 0
        3 -> (y + x) % 3 == 0
        4 -> ((y / 2) + (x / 3)) % 2 == 0
        5 -> ((y * x) % 2) + ((y * x) % 3) == 0
        6 -> (((y * x) % 2) + ((y * x) % 3)) % 2 == 0
        7 -> (((y + x) % 2) + ((y * x) % 3)) % 2 == 0
        else -> throw IllegalArgumentException("Invalid QR mask pattern: $mask")
    }

    private fun computePenaltyScore(modules: BooleanArray, size: Int): Int {
        var penalty = 0

        // Regla 1: Rachas consecutivas >= 5 en filas y columnas
        for (y in 0 until size) {
            var runColor = modules[y * size]
            var runLen = 1
            for (x in 1 until size) {
                val color = modules[y * size + x]
                if (color == runColor) {
                    runLen++
                } else {
                    if (runLen >= 5) penalty += 3 + (runLen - 5)
                    runColor = color
                    runLen = 1
                }
            }
            if (runLen >= 5) penalty += 3 + (runLen - 5)
        }

        for (x in 0 until size) {
            var runColor = modules[x]
            var runLen = 1
            for (y in 1 until size) {
                val color = modules[y * size + x]
                if (color == runColor) {
                    runLen++
                } else {
                    if (runLen >= 5) penalty += 3 + (runLen - 5)
                    runColor = color
                    runLen = 1
                }
            }
            if (runLen >= 5) penalty += 3 + (runLen - 5)
        }

        // Regla 2: Bloques 2x2 del mismo color
        for (y in 0 until size - 1) {
            val rowOffset = y * size
            val nextRowOffset = (y + 1) * size
            for (x in 0 until size - 1) {
                val c = modules[rowOffset + x]
                if (c == modules[rowOffset + x + 1] &&
                    c == modules[nextRowOffset + x] &&
                    c == modules[nextRowOffset + x + 1]
                ) {
                    penalty += 3
                }
            }
        }

        // Regla 3: Patrón similar al finder (10111010000 o 00001011101) en filas y columnas
        for (y in 0 until size) {
            val rowOffset = y * size
            for (x in 0..size - 11) {
                if (matchesFinderLikeHorizontal(modules, rowOffset + x)) {
                    penalty += 40
                }
            }
        }
        for (x in 0 until size) {
            for (y in 0..size - 11) {
                if (matchesFinderLikeVertical(modules, size, x, y)) {
                    penalty += 40
                }
            }
        }

        // Regla 4: Proporción de módulos oscuros respecto al 50%
        var darkCount = 0
        for (m in modules) {
            if (m) darkCount++
        }
        val total = modules.size
        val deviationPercent = abs((darkCount * 100.0 / total) - 50.0)
        penalty += (deviationPercent / 5.0).toInt() * 10

        return penalty
    }

    private fun matchesFinderLikeHorizontal(modules: BooleanArray, start: Int): Boolean {
        val patternA = modules[start] && !modules[start + 1] && modules[start + 2] &&
            modules[start + 3] && modules[start + 4] && !modules[start + 5] &&
            modules[start + 6] && !modules[start + 7] && !modules[start + 8] &&
            !modules[start + 9] && !modules[start + 10]
        if (patternA) return true

        return !modules[start] && !modules[start + 1] && !modules[start + 2] &&
            !modules[start + 3] && modules[start + 4] && !modules[start + 5] &&
            modules[start + 6] && modules[start + 7] && modules[start + 8] &&
            !modules[start + 9] && modules[start + 10]
    }

    private fun matchesFinderLikeVertical(
        modules: BooleanArray,
        size: Int,
        x: Int,
        startY: Int
    ): Boolean {
        fun at(offset: Int): Boolean = modules[(startY + offset) * size + x]

        val patternA = at(0) && !at(1) && at(2) && at(3) && at(4) && !at(5) &&
            at(6) && !at(7) && !at(8) && !at(9) && !at(10)
        if (patternA) return true

        return !at(0) && !at(1) && !at(2) && !at(3) && at(4) && !at(5) &&
            at(6) && at(7) && at(8) && !at(9) && at(10)
    }

    private fun setFunction(
        modules: BooleanArray,
        isFunction: BooleanArray,
        size: Int,
        x: Int,
        y: Int,
        dark: Boolean
    ) {
        val idx = y * size + x
        modules[idx] = dark
        isFunction[idx] = true
    }

    private class BitBuffer(capacityBits: Int) {
        private val bytes = ByteArray((capacityBits + 7) / 8)
        var length: Int = 0
            private set

        fun appendBits(value: Int, bitCount: Int) {
            for (i in bitCount - 1 downTo 0) {
                val bit = (value ushr i) and 1
                if (bit == 1) {
                    val byteIdx = length ushr 3
                    val bitOffset = 7 - (length and 7)
                    bytes[byteIdx] = (bytes[byteIdx].toInt() or (1 shl bitOffset)).toByte()
                }
                length++
            }
        }

        fun toByteArray(): ByteArray = bytes.copyOf((length + 7) / 8)
    }
}
