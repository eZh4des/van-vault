package com.vanvault.android.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests unitarios para [CatalogSpecParser] con productos reales del inventario de VanVault.
 */
class CatalogSpecParserTest {

    private fun product(name: String, model: String = "") = Product(
        id = name,
        name = name,
        modelOrBarcode = model,
        quantity = 5,
        unitPrice = Money.ofCop(100_000L)
    )

    @Test
    fun `allowedDvrChannels enforces minimum channel count for 3 to 16 cameras`() {
        for (camCount in 3..4) {
            assertEquals("cameraCount=$camCount", listOf(4, 8, 16), CatalogSpecParser.allowedDvrChannels(camCount))
        }
        for (camCount in 5..8) {
            assertEquals("cameraCount=$camCount", listOf(8, 16), CatalogSpecParser.allowedDvrChannels(camCount))
        }
        for (camCount in 9..16) {
            assertEquals("cameraCount=$camCount", listOf(16), CatalogSpecParser.allowedDvrChannels(camCount))
        }
        assertEquals(emptyList<Int>(), CatalogSpecParser.allowedDvrChannels(17))
    }

    @Test
    fun `isDvrChannelEnabled validates channel capacity against camera count`() {
        assertTrue(CatalogSpecParser.isDvrChannelEnabled(channels = 4, cameraCount = 4))
        assertFalse(CatalogSpecParser.isDvrChannelEnabled(channels = 4, cameraCount = 5))
        assertTrue(CatalogSpecParser.isDvrChannelEnabled(channels = 8, cameraCount = 5))
        assertTrue(CatalogSpecParser.isDvrChannelEnabled(channels = 8, cameraCount = 8))
        assertFalse(CatalogSpecParser.isDvrChannelEnabled(channels = 8, cameraCount = 9))
        assertTrue(CatalogSpecParser.isDvrChannelEnabled(channels = 16, cameraCount = 16))
        assertFalse(CatalogSpecParser.isDvrChannelEnabled(channels = 16, cameraCount = 17))
    }

    @Test
    fun `parseProductSpec detects real Hikvision and HiLook DVRs with channels and resolution`() {
        val hikDvr = CatalogSpecParser.parseProductSpec(
            product(
                name = "DVR 4CH TURBO 4MP lite 1BAHIA_10TB H_265+ ANALITICAS 30FPS HDMI_VGA PLASTICO Acúsense HIKVISION",
                model = "DS-7104HQHI-M1"
            )
        )
        assertEquals(StoreProductCategory.DVR, hikDvr.category)
        assertEquals("Hikvision", hikDvr.brand)
        assertEquals("4MP", hikDvr.resolution)
        assertEquals(4, hikDvr.dvrChannels)

        val hilookDvr = CatalogSpecParser.parseProductSpec(
            product(
                name = "MINI DVR 8CH TURBO HD 1080P LITE 4TB H265+ 10CH HDMI_VGA HILOOK Acúsense",
                model = "DVR-108G-M1/C"
            )
        )
        assertEquals(StoreProductCategory.DVR, hilookDvr.category)
        assertEquals("HiLook", hilookDvr.brand)
        assertEquals("1080P", hilookDvr.resolution)
        assertEquals(8, hilookDvr.dvrChannels)

        val hik16Dvr = CatalogSpecParser.parseProductSpec(
            product(
                name = "DVR 16CH TURBO 5MP_3K LITE ANALITICAS 30FPS HDMI_VGA PLASTICO",
                model = "IDS-7116HQHI-M1/"
            )
        )
        assertEquals(StoreProductCategory.DVR, hik16Dvr.category)
        assertEquals("Hikvision", hik16Dvr.brand)
        assertEquals("5MP", hik16Dvr.resolution)
        assertEquals(16, hik16Dvr.dvrChannels)
    }

    @Test
    fun `parseProductSpec detects Dahua XVR and EZVIZ, IMOU, HiLook cameras`() {
        val dahuaXvr = CatalogSpecParser.parseProductSpec(
            product(
                name = "XVR 16CH+2 CH IP AUDIO BIDIRECCIONAL 2MP",
                model = "DH-XVR1B16-I"
            )
        )
        assertEquals(StoreProductCategory.DVR, dahuaXvr.category)
        assertEquals("Dahua", dahuaXvr.brand)
        assertEquals("2MP", dahuaXvr.resolution)
        assertEquals(16, dahuaXvr.dvrChannels)

        val ezvizCam = CatalogSpecParser.parseProductSpec(
            product(
                name = "CAMARA WIFI DOBLE LENTE 5MP ROBOTICA GIRA 360° EZVIZ",
                model = "CS-H9C-R105"
            )
        )
        assertEquals(StoreProductCategory.CAMERA, ezvizCam.category)
        assertEquals("EZVIZ", ezvizCam.brand)
        assertEquals("5MP", ezvizCam.resolution)
        assertNull(ezvizCam.dvrChannels)

        val ezviz2k = CatalogSpecParser.parseProductSpec(
            product(
                name = "CAMARA WIFI DOMO H4 EZVIZ IINTERIOR 2K 30MTRS",
                model = "CS-H4-R201-1H3WK"
            )
        )
        assertEquals(StoreProductCategory.CAMERA, ezviz2k.category)
        assertEquals("EZVIZ", ezviz2k.brand)
        assertEquals("2K", ezviz2k.resolution)

        val imouCam = CatalogSpecParser.parseProductSpec(
            product(
                name = "CAMARA IMOU RANGER 3MP_2K 3_6MM SMART FULL COLOR",
                model = "IPC-S2EN-3R1S-IM"
            )
        )
        assertEquals(StoreProductCategory.CAMERA, imouCam.category)
        assertEquals("IMOU", imouCam.brand)
        assertEquals("3MP", imouCam.resolution)

        val accentedCamera = CatalogSpecParser.parseProductSpec(
            product(
                name = "Cámara Domo FullHD Hikvision",
                model = "DS-2CE56D0T"
            )
        )
        assertEquals(StoreProductCategory.CAMERA, accentedCamera.category)
        assertEquals("Hikvision", accentedCamera.brand)
        assertEquals("FullHD", accentedCamera.resolution)
    }

    @Test
    fun `parseProductSpec detects hard drives, TP-Link networking, and excludes camera protectors`() {
        val seagateHdd = CatalogSpecParser.parseProductSpec(
            product(
                name = "DISCO DURO DE 2 TB SEAGATE DE 3_5 DE TAMAÑO, DISEÑADO PARA VÍDEO VIGILANCIA, CON FUNCINAMIENTO 24_7 3 AÑOS GARANTIA",
                model = "2TB-SEAGATE"
            )
        )
        assertEquals(StoreProductCategory.HARD_DRIVE, seagateHdd.category)
        assertEquals("Seagate", seagateHdd.brand)
        assertNull(seagateHdd.resolution)
        assertNull(seagateHdd.dvrChannels)

        val wdPurple = CatalogSpecParser.parseProductSpec(
            product(
                name = "DISCO DURO 4TB WESTERN DIGITAL PURPLE",
                model = "WD40PURZ"
            )
        )
        assertEquals(StoreProductCategory.HARD_DRIVE, wdPurple.category)
        assertEquals("Western Digital", wdPurple.brand)

        val tpLinkSpace = CatalogSpecParser.parseProductSpec(
            product(
                name = "SWITCH POE 8 PUERTOS ESCRITORIO BASE 100 TP LINK",
                model = "TL-SF1008D"
            )
        )
        assertEquals(StoreProductCategory.NETWORK_AND_OTHER, tpLinkSpace.category)
        assertEquals("TP-Link", tpLinkSpace.brand)

        val tpLinkJoined = CatalogSpecParser.parseProductSpec(
            product(
                name = "SWITCH 5P TPLINK GIGABIT 10_100_1000",
                model = "LS1005G"
            )
        )
        assertEquals("TP-Link", tpLinkJoined.brand)

        val tpLinkHyphen = CatalogSpecParser.parseProductSpec(
            product(
                name = "ROUTER INALAMBRICO ALTA POTENCIA 300 MBPST TP-LINK",
                model = "TL-WR820N TP-LINK"
            )
        )
        assertEquals("TP-Link", tpLinkHyphen.brand)

        val protector = CatalogSpecParser.parseProductSpec(
            product(
                name = "PROTECTOR LAMINA PARA CÁMARA BALA PEQUEÑA",
                model = "PROTECTOR LAMINA"
            )
        )
        assertEquals(StoreProductCategory.NETWORK_AND_OTHER, protector.category)
        assertNull(protector.brand)
    }

    @Test
    fun `DVR warranty text includes title and all 3 required warranty conditions`() {
        assertEquals("Garantía de 1 año en equipos DVR", CatalogSpecParser.DVR_WARRANTY_TITLE)
        val text = CatalogSpecParser.DVR_WARRANTY_TEXT
        assertTrue(
            text.contains(
                "1. Funcionaba correctamente y después de X días o antes de cumplir el año, se apagó y las cámaras no se ven en el TV o monitor, ni tampoco en los teléfonos."
            )
        )
        assertTrue(
            text.contains(
                "2. Comenzó a oler a quemado y no ha habido apagones de luz ni bajones."
            )
        )
        assertTrue(
            text.contains(
                "3. No permite ver las cámaras en el teléfono, solo en el TV o monitor."
            )
        )
    }
}
