package com.vanvault.android.domain.model

import com.vanvault.android.ui.util.PosInvoicePdfGenerator
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Tests unitarios para [StorePricingPolicy] y el cálculo de espaciado de negritas
 * (0.2 mm) de [PosInvoicePdfGenerator].
 */
class StorePricingPolicyTest {

    private fun product(
        name: String,
        priceCop: Long,
        model: String = ""
    ) = Product(
        id = name,
        name = name,
        modelOrBarcode = model,
        quantity = 5,
        unitPrice = Money.ofCop(priceCop)
    )

    @Test
    fun `roundToNearestThousandCop rounds half-up and guards non-positive values`() {
        assertEquals(579_000L, StorePricingPolicy.roundToNearestThousandCop(578_900L))
        assertEquals(782_000L, StorePricingPolicy.roundToNearestThousandCop(781_590L))
        assertEquals(1_300_000L, StorePricingPolicy.roundToNearestThousandCop(1_299_999L))
        assertEquals(1_890_000L, StorePricingPolicy.roundToNearestThousandCop(1_889_999L))
        assertEquals(2_550_000L, StorePricingPolicy.roundToNearestThousandCop(2_549_900L))
        assertEquals(1_000L, StorePricingPolicy.roundToNearestThousandCop(500L))
        assertEquals(0L, StorePricingPolicy.roundToNearestThousandCop(499L))
        assertEquals(0L, StorePricingPolicy.roundToNearestThousandCop(0L))
        assertEquals(0L, StorePricingPolicy.roundToNearestThousandCop(-10_000L))
    }

    @Test
    fun `wdPurpleSalePriceCop calculates all 5 Mercado Libre capacities with tiered markups`() {
        assertEquals(579_000L, StorePricingPolicy.wdPurpleSalePriceCop("1TB"))
        assertEquals(782_000L, StorePricingPolicy.wdPurpleSalePriceCop("2TB"))
        assertEquals(1_300_000L, StorePricingPolicy.wdPurpleSalePriceCop("4TB"))
        assertEquals(1_890_000L, StorePricingPolicy.wdPurpleSalePriceCop("6TB"))
        assertEquals(2_550_000L, StorePricingPolicy.wdPurpleSalePriceCop("8TB"))

        // Case-insensitivity and whitespace normalization
        assertEquals(579_000L, StorePricingPolicy.wdPurpleSalePriceCop("1 tb"))
        assertEquals(782_000L, StorePricingPolicy.wdPurpleSalePriceCop("  2 Tb "))
        assertEquals(1_300_000L, StorePricingPolicy.wdPurpleSalePriceCop("4tb"))
        assertEquals(2_550_000L, StorePricingPolicy.wdPurpleSalePriceCop(" 8 TB "))

        // Money wrapper & unknown capacity fallback
        assertEquals(Money.ofCop(579_000L), StorePricingPolicy.wdPurpleSalePriceMoney("1TB"))
        assertEquals(Money.ofCop(1_300_000L), StorePricingPolicy.wdPurpleSalePriceMoney("4 tb"))
        assertEquals(0L, StorePricingPolicy.wdPurpleSalePriceCop("10TB"))
        assertEquals(Money.ZERO, StorePricingPolicy.wdPurpleSalePriceMoney(""))
    }

    @Test
    fun `calculateRetailPriceCop applies camera markup tiers accurately`() {
        // <= 120.000 COP -> +60%
        assertEquals(75_200L, StorePricingPolicy.calculateRetailPriceCop(47_000L, StoreProductCategory.CAMERA))
        assertEquals(120_000L, StorePricingPolicy.calculateRetailPriceCop(75_000L, StoreProductCategory.CAMERA))
        assertEquals(192_000L, StorePricingPolicy.calculateRetailPriceCop(120_000L, StoreProductCategory.CAMERA))

        // > 120.000 COP -> +40%
        assertEquals(168_001L, StorePricingPolicy.calculateRetailPriceCop(120_001L, StoreProductCategory.CAMERA))
        assertEquals(198_800L, StorePricingPolicy.calculateRetailPriceCop(142_000L, StoreProductCategory.CAMERA))
        assertEquals(270_200L, StorePricingPolicy.calculateRetailPriceCop(193_000L, StoreProductCategory.CAMERA))

        val cameraProduct = product(
            name = "CAMARA WIFI DOBLE LENTE 5MP ROBOTICA GIRA 360° EZVIZ",
            priceCop = 142_000L,
            model = "CS-H9C-R105"
        )
        assertEquals(198_800L, StorePricingPolicy.calculateRetailPriceCop(cameraProduct))
        assertEquals(Money.ofCop(198_800L), StorePricingPolicy.calculateRetailPriceMoney(cameraProduct))
    }

    @Test
    fun `calculateRetailPriceCop applies DVR markup tiers accurately`() {
        // < 240.000 COP -> +35%
        assertEquals(199_800L, StorePricingPolicy.calculateRetailPriceCop(148_000L, StoreProductCategory.DVR))
        assertEquals(310_500L, StorePricingPolicy.calculateRetailPriceCop(230_000L, StoreProductCategory.DVR))
        assertEquals(323_999L, StorePricingPolicy.calculateRetailPriceCop(239_999L, StoreProductCategory.DVR))

        // >= 240.000 COP -> +25%
        assertEquals(300_000L, StorePricingPolicy.calculateRetailPriceCop(240_000L, StoreProductCategory.DVR))
        assertEquals(387_500L, StorePricingPolicy.calculateRetailPriceCop(310_000L, StoreProductCategory.DVR))
        assertEquals(710_000L, StorePricingPolicy.calculateRetailPriceCop(568_000L, StoreProductCategory.DVR))

        val dvrProduct = product(
            name = "DVR 8CH TURBO HD 1080P HILOOK",
            priceCop = 230_000L,
            model = "DVR-108G-M1/C"
        )
        val parsed = CatalogSpecParser.parseProductSpec(dvrProduct)
        assertEquals(310_500L, StorePricingPolicy.calculateRetailPriceCop(parsed))
        assertEquals(Money.ofCop(310_500L), StorePricingPolicy.calculateRetailPriceMoney(parsed))
    }

    @Test
    fun `calculateRetailPriceCop applies network and other tiered markups accurately`() {
        // <= 10.000 COP -> +100%
        assertEquals(10_000L, StorePricingPolicy.calculateRetailPriceCop(5_000L, StoreProductCategory.NETWORK_AND_OTHER))
        assertEquals(20_000L, StorePricingPolicy.calculateRetailPriceCop(10_000L, StoreProductCategory.NETWORK_AND_OTHER))

        // 10.001..20.000 COP -> +75%
        assertEquals(17_502L, StorePricingPolicy.calculateRetailPriceCop(10_001L, StoreProductCategory.NETWORK_AND_OTHER))
        assertEquals(26_250L, StorePricingPolicy.calculateRetailPriceCop(15_000L, StoreProductCategory.NETWORK_AND_OTHER))
        assertEquals(35_000L, StorePricingPolicy.calculateRetailPriceCop(20_000L, StoreProductCategory.NETWORK_AND_OTHER))

        // 20.001..40.000 COP -> +50%
        assertEquals(30_002L, StorePricingPolicy.calculateRetailPriceCop(20_001L, StoreProductCategory.NETWORK_AND_OTHER))
        assertEquals(37_500L, StorePricingPolicy.calculateRetailPriceCop(25_000L, StoreProductCategory.NETWORK_AND_OTHER))
        assertEquals(60_000L, StorePricingPolicy.calculateRetailPriceCop(40_000L, StoreProductCategory.NETWORK_AND_OTHER))

        // > 40.000 COP -> +40%
        assertEquals(56_001L, StorePricingPolicy.calculateRetailPriceCop(40_001L, StoreProductCategory.NETWORK_AND_OTHER))
        assertEquals(63_000L, StorePricingPolicy.calculateRetailPriceCop(45_000L, StoreProductCategory.NETWORK_AND_OTHER))
        assertEquals(91_000L, StorePricingPolicy.calculateRetailPriceCop(65_000L, StoreProductCategory.NETWORK_AND_OTHER))
    }

    @Test
    fun `calculateRetailPriceCop applies capacity-based markup for inventory hard drives`() {
        val seagate2Tb = product(
            name = "DISCO DURO DE 2 TB SEAGATE DE 3_5 PARA VIDEO VIGILANCIA 24_7",
            priceCop = 530_000L,
            model = "2TB-SEAGATE"
        )
        assertEquals(830_000L, StorePricingPolicy.calculateRetailPriceCop(seagate2Tb))
        assertEquals(Money.ofCop(830_000L), StorePricingPolicy.calculateRetailPriceMoney(seagate2Tb))
        assertEquals(782_000L, StorePricingPolicy.calculateRetailPriceCop(481_590L, StoreProductCategory.HARD_DRIVE, "2TB"))
        assertEquals(579_000L, StorePricingPolicy.calculateRetailPriceCop(378_900L, StoreProductCategory.HARD_DRIVE, "1TB"))
    }

    @Test
    fun `calculateRetailPriceCop returns zero for zero or negative base costs`() {
        for (category in StoreProductCategory.entries) {
            assertEquals("zero for $category", 0L, StorePricingPolicy.calculateRetailPriceCop(0L, category))
            assertEquals("negative for $category", 0L, StorePricingPolicy.calculateRetailPriceCop(-25_000L, category))
        }

        val zeroProduct = product(name = "CAMARA DOMO 2MP", priceCop = 0L)
        assertEquals(0L, StorePricingPolicy.calculateRetailPriceCop(zeroProduct))
        assertEquals(Money.ZERO, StorePricingPolicy.calculateRetailPriceMoney(zeroProduct))
    }

    @Test
    fun `PosInvoicePdfGenerator uses optimal print tracking range for bold and body text`() {
        // Rango tipográfico ideal para negrita pequeña en PDF impreso/digital: +0.02em a +0.05em
        org.junit.Assert.assertTrue(PosInvoicePdfGenerator.BOLD_SMALL_TRACKING_EM in 0.02f..0.05f)
        org.junit.Assert.assertTrue(PosInvoicePdfGenerator.BOLD_HEADER_TRACKING_EM in 0.02f..0.05f)
        org.junit.Assert.assertTrue(PosInvoicePdfGenerator.BODY_TRACKING_EM in 0.01f..0.03f)
        org.junit.Assert.assertTrue(
            PosInvoicePdfGenerator.BOLD_SMALL_TRACKING_EM >= PosInvoicePdfGenerator.BOLD_HEADER_TRACKING_EM
        )
    }
}
