package com.vanvault.android.domain.model

import java.util.Locale
import kotlin.math.roundToLong

/**
 * Política de precios minoristas (COP) de la tienda VanVault por categoría y franja de costo base.
 *
 * Centraliza los márgenes de ganancia de inventario y los precios de venta de discos duros
 * Western Digital Purple referenciados en Mercado Libre Colombia.
 */
object StorePricingPolicy {

    const val DEFAULT_HARD_DRIVE_MARKUP_COP: Long = 200_000L

    // Referencia verificada Mercado Libre Colombia (COP) para Western Digital Purple 3.5" SATA 24/7
    val WD_PURPLE_MERCADOLIBRE_BASE_COP: Map<String, Long> = mapOf(
        "1TB" to 378_900L,    // +200.000 = 578.900 -> redondeado 579.000
        "2TB" to 481_590L,    // +300.000 = 781.590 -> redondeado 782.000
        "4TB" to 799_999L,    // +500.000 = 1.299.999 -> redondeado 1.300.000
        "6TB" to 1_289_999L,  // +600.000 = 1.889.999 -> redondeado 1.890.000
        "8TB" to 1_549_900L   // +1.000.000 = 2.549.900 -> redondeado 2.550.000
    )

    // Margen fijo por capacidad para discos duros (COP) sobre el precio base
    val HARD_DRIVE_MARKUP_BY_CAPACITY_COP: Map<String, Long> = mapOf(
        "1TB" to 200_000L,
        "2TB" to 300_000L,
        "4TB" to 500_000L,
        "6TB" to 600_000L,
        "8TB" to 1_000_000L
    )

    private val CAPACITY_TB_REGEX = Regex("(?<![0-9])(1|2|4|6|8)\\s*TB(?![A-Z0-9])")

    private const val CAMERA_TIER_THRESHOLD_COP: Long = 120_000L
    private const val DVR_TIER_THRESHOLD_COP: Long = 240_000L
    private const val OTHER_TIER_1_MAX_COP: Long = 10_000L
    private const val OTHER_TIER_2_MAX_COP: Long = 20_000L
    private const val OTHER_TIER_3_MAX_COP: Long = 40_000L

    /**
     * Redondea un monto en COP al millar más cercano (half-up). Devuelve 0 para montos `<= 0`.
     */
    fun roundToNearestThousandCop(amountCop: Long): Long {
        if (amountCop <= 0L) return 0L
        return ((amountCop + 500L) / 1_000L) * 1_000L
    }

    /**
     * Devuelve el incremento fijo en COP correspondiente a la [capacity] de disco duro (`1TB`..`8TB`).
     */
    fun hardDriveMarkupCop(capacity: String?): Long {
        val normalized = capacity?.trim()?.uppercase(Locale.ROOT)?.replace(" ", "").orEmpty()
        return HARD_DRIVE_MARKUP_BY_CAPACITY_COP[normalized] ?: DEFAULT_HARD_DRIVE_MARKUP_COP
    }

    /**
     * Extrae la capacidad (`1TB`, `2TB`, `4TB`, `6TB`, `8TB`) a partir del nombre/modelo de un disco.
     */
    fun extractHardDriveCapacity(text: String): String? {
        val match = CAPACITY_TB_REGEX.find(text.uppercase(Locale.ROOT)) ?: return null
        val tb = match.groupValues.getOrNull(1)?.takeIf { it.isNotBlank() } ?: return null
        return "${tb}TB"
    }

    /**
     * Calcula el precio de venta en COP de un disco duro Western Digital Purple para [capacity]
     * (precio base de Mercado Libre + margen de la capacidad, redondeado al millar más cercano).
     */
    fun wdPurpleSalePriceCop(capacity: String): Long {
        val normalized = capacity.trim().uppercase(Locale.ROOT).replace(" ", "")
        val base = WD_PURPLE_MERCADOLIBRE_BASE_COP[normalized] ?: return 0L
        return roundToNearestThousandCop(base + hardDriveMarkupCop(normalized))
    }

    /**
     * Versión [Money] de [wdPurpleSalePriceCop].
     */
    fun wdPurpleSalePriceMoney(capacity: String): Money =
        Money.ofCop(wdPurpleSalePriceCop(capacity))

    /**
     * Calcula el precio minorista de venta en COP a partir de [baseCostCop], la [category]
     * y opcionalmente la capacidad [hardDriveCapacity] si se trata de un disco duro.
     */
    fun calculateRetailPriceCop(
        baseCostCop: Long,
        category: StoreProductCategory,
        hardDriveCapacity: String? = null
    ): Long {
        if (baseCostCop <= 0L) return 0L
        return when (category) {
            StoreProductCategory.CAMERA -> {
                val multiplier = if (baseCostCop <= CAMERA_TIER_THRESHOLD_COP) 1.60 else 1.40
                (baseCostCop * multiplier).roundToLong()
            }

            StoreProductCategory.DVR -> {
                val multiplier = if (baseCostCop < DVR_TIER_THRESHOLD_COP) 1.35 else 1.25
                (baseCostCop * multiplier).roundToLong()
            }

            StoreProductCategory.HARD_DRIVE -> {
                roundToNearestThousandCop(baseCostCop + hardDriveMarkupCop(hardDriveCapacity))
            }

            StoreProductCategory.NETWORK_AND_OTHER -> {
                val multiplier = when {
                    baseCostCop <= OTHER_TIER_1_MAX_COP -> 2.00
                    baseCostCop <= OTHER_TIER_2_MAX_COP -> 1.75
                    baseCostCop <= OTHER_TIER_3_MAX_COP -> 1.50
                    else -> 1.40
                }
                (baseCostCop * multiplier).roundToLong()
            }
        }
    }

    /**
     * Calcula el precio minorista en COP para un [ParsedProductSpec] del inventario.
     */
    fun calculateRetailPriceCop(spec: ParsedProductSpec): Long {
        val baseCostCop = (spec.product.unitPrice.cents / 100L).coerceAtLeast(0L)
        val capacity = if (spec.category == StoreProductCategory.HARD_DRIVE) {
            extractHardDriveCapacity("${spec.product.name} ${spec.product.modelOrBarcode}")
        } else {
            null
        }
        return calculateRetailPriceCop(baseCostCop, spec.category, capacity)
    }

    /**
     * Clasifica [product] mediante [CatalogSpecParser.parseProductSpec] y calcula su precio minorista en COP.
     */
    fun calculateRetailPriceCop(product: Product): Long =
        calculateRetailPriceCop(CatalogSpecParser.parseProductSpec(product))

    /**
     * Versión [Money] de [calculateRetailPriceCop] para [ParsedProductSpec].
     */
    fun calculateRetailPriceMoney(spec: ParsedProductSpec): Money =
        Money.ofCop(calculateRetailPriceCop(spec))

    /**
     * Versión [Money] de [calculateRetailPriceCop] para [Product].
     */
    fun calculateRetailPriceMoney(product: Product): Money =
        Money.ofCop(calculateRetailPriceCop(product))
}
