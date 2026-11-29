package com.vanvault.android.domain.model

import java.text.Normalizer
import java.util.Locale

/**
 * Clasificación comercial de productos del inventario para la tienda y cotizaciones.
 */
enum class StoreProductCategory {
    HARD_DRIVE,
    CAMERA,
    DVR,
    NETWORK_AND_OTHER
}

/**
 * Especificaciones estructuradas extraídas del nombre y modelo de un [Product] del inventario.
 */
data class ParsedProductSpec(
    val product: Product,
    val category: StoreProductCategory,
    val brand: String?,
    val resolution: String?,
    val dvrChannels: Int?
)

/**
 * Utilidad pura en Kotlin para extraer especificaciones técnicas de productos del inventario
 * y proveer reglas/constantes de negocio para Venta de productos y Cotizaciones.
 */
object CatalogSpecParser {

    const val WD_PURPLE_BRAND = "Western Digital Purple"
    val WD_PURPLE_CAPACITIES = listOf("1TB", "2TB", "4TB", "6TB", "8TB")
    val CAMERA_RESOLUTIONS = listOf("2MP", "4MP", "5MP", "6MP")
    val DVR_CHANNEL_OPTIONS = listOf(4, 8, 16)
    val DVR_RESOLUTIONS = listOf("FullHD", "3K")
    val LED_SHAPES = listOf("Redonda", "Cuadrada")
    val LED_SIZES = listOf("Pequeña (6W)", "Mediana (12W)", "Grande (18W)")

    const val DVR_WARRANTY_TITLE = "Garantía de 1 año en equipos DVR"
    const val DVR_WARRANTY_TEXT =
        "La garantía del equipo es de 1 año, está sujeta a las siguientes condiciones para revisión, mantenimiento gratis o cambio del equipo:\n" +
            "1. Funcionaba correctamente y después de X días o antes de cumplir el año, se apagó y las cámaras no se ven en el TV o monitor, ni tampoco en los teléfonos.\n" +
            "2. Comenzó a oler a quemado y no ha habido apagones de luz ni bajones.\n" +
            "3. No permite ver las cámaras en el teléfono, solo en el TV o monitor."

    private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")

    private val BRAND_PATTERNS: List<Pair<Regex, String>> = listOf(
        Regex("(?<![A-Z0-9])HIKVISION(?![A-Z0-9])") to "Hikvision",
        Regex("(?<![A-Z0-9])HILOOK(?![A-Z0-9])") to "HiLook",
        Regex("(?<![A-Z0-9])EZVIZ(?![A-Z0-9])") to "EZVIZ",
        Regex("(?<![A-Z0-9])DAHUA(?![A-Z0-9])") to "Dahua",
        Regex("(?<![A-Z0-9])IMOU(?![A-Z0-9])") to "IMOU",
        Regex("(?<![A-Z0-9])TP[\\s-]?LINK(?![A-Z0-9])") to "TP-Link",
        Regex("(?<![A-Z0-9])SEAGATE(?![A-Z0-9])") to "Seagate",
        Regex("(?<![A-Z0-9])(?:WESTERN\\s+DIGITAL|WD[\\s-]?PURPLE)(?![A-Z0-9])") to "Western Digital",
        Regex("(?<![A-Z0-9])PARADOX(?![A-Z0-9])") to "Paradox",
        Regex("(?<![A-Z0-9])DSC(?![A-Z0-9])") to "DSC",
        Regex("(?<![A-Z0-9])TENDA(?![A-Z0-9])") to "Tenda",
        Regex("(?<![A-Z0-9])MERCUSYS(?![A-Z0-9])") to "Mercusys",
        Regex("(?<![A-Z0-9])FORZA(?![A-Z0-9])") to "Forza"
    )

    private val RESOLUTION_PATTERNS: List<Pair<Regex, String>> = listOf(
        Regex("(?<![0-9])6\\s*MPX?(?![A-Z0-9])") to "6MP",
        Regex("(?<![0-9])5\\s*MPX?(?![A-Z0-9])") to "5MP",
        Regex("(?<![0-9])4\\s*MPX?(?![A-Z0-9])") to "4MP",
        Regex("(?<![0-9])3\\s*MPX?(?![A-Z0-9])") to "3MP",
        Regex("(?<![0-9])2\\s*MPX?(?![A-Z0-9])") to "2MP",
        Regex("(?<![A-Z0-9])3K(?![A-Z0-9])") to "3K",
        Regex("(?<![A-Z0-9])2K(?![A-Z0-9])") to "2K",
        Regex("(?<![0-9])1080P(?![A-Z0-9])") to "1080P",
        Regex("(?<![A-Z0-9])(?:FULL\\s*HD|FHD)(?![A-Z0-9])") to "FullHD",
        Regex("(?<![0-9])720P(?![A-Z0-9])") to "720P"
    )

    private val DVR_CHANNEL_REGEX = Regex("(?<![0-9])(16|8|4)\\s*CH(?![A-Z0-9])")

    /**
     * Devuelve las capacidades de canales DVR compatibles con [cameraCount] cámaras.
     */
    fun allowedDvrChannels(cameraCount: Int): List<Int> =
        DVR_CHANNEL_OPTIONS.filter { it >= cameraCount }

    /**
     * Indica si un DVR de [channels] canales soporta [cameraCount] cámaras.
     */
    fun isDvrChannelEnabled(channels: Int, cameraCount: Int): Boolean =
        channels >= cameraCount

    /**
     * Clasifica y extrae marca, resolución y canales DVR desde [product].
     */
    fun parseProductSpec(product: Product): ParsedProductSpec {
        val normalizedName = normalize(product.name)
        val normalizedModel = normalize(product.modelOrBarcode)
        val category = detectCategory(normalizedName)
        val brand = extractBrand(normalizedName, normalizedModel)
        val resolution = extractResolution(normalizedName)
        val dvrChannels = extractDvrChannels(normalizedName)

        return ParsedProductSpec(
            product = product,
            category = category,
            brand = brand,
            resolution = resolution,
            dvrChannels = dvrChannels
        )
    }

    private fun detectCategory(normalizedName: String): StoreProductCategory = when {
        normalizedName.contains("DISCO DURO") -> StoreProductCategory.HARD_DRIVE
        normalizedName.contains("DVR") || normalizedName.contains("XVR") -> StoreProductCategory.DVR
        normalizedName.contains("CAMARA") && !normalizedName.contains("PROTECTOR") -> StoreProductCategory.CAMERA
        else -> StoreProductCategory.NETWORK_AND_OTHER
    }

    private fun extractBrand(normalizedName: String, normalizedModel: String): String? {
        val combined = "$normalizedName $normalizedModel"
        for ((regex, formatted) in BRAND_PATTERNS) {
            if (regex.containsMatchIn(combined)) {
                return formatted
            }
        }
        return inferBrandFromModelPrefix(normalizedModel)
    }

    private fun inferBrandFromModelPrefix(normalizedModel: String): String? {
        val model = normalizedModel.trim()
        if (model.isEmpty()) return null
        return when {
            model.startsWith("DS-") || model.startsWith("IDS-") -> "Hikvision"
            model.startsWith("DH-") || model.startsWith("HAC-") || model.startsWith("HDW") -> "Dahua"
            model.startsWith("THC-") ||
                model.startsWith("DVR-104G") ||
                model.startsWith("DVR-108G") ||
                model.startsWith("DVR-116G") -> "HiLook"
            model.startsWith("CS-") -> "EZVIZ"
            model.startsWith("TL-") -> "TP-Link"
            else -> null
        }
    }

    private fun extractResolution(normalizedName: String): String? {
        for ((regex, label) in RESOLUTION_PATTERNS) {
            if (regex.containsMatchIn(normalizedName)) {
                return label
            }
        }
        return null
    }

    private fun extractDvrChannels(normalizedName: String): Int? =
        DVR_CHANNEL_REGEX.find(normalizedName)?.groupValues?.getOrNull(1)?.toIntOrNull()

    private fun normalize(input: String): String {
        val decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
        return DIACRITICS_REGEX.replace(decomposed, "").uppercase(Locale.ROOT)
    }
}
