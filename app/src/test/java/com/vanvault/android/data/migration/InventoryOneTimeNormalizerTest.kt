package com.vanvault.android.data.migration

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InventoryOneTimeNormalizerTest {

    @Test
    fun `removeAccentsCharByChar replaces uppercase and lowercase accented vowels preserving case`() {
        assertEquals(
            "AEIOU aeiou U u",
            InventoryTextSanitizer.removeAccentsCharByChar("ÁÉÍÓÚ áéíóú Ü ü")
        )
        assertEquals(
            "CAMARA DOMO PLASTICO Resolucion Acusense",
            InventoryTextSanitizer.removeAccentsCharByChar("CÁMARA DOMO PLÁSTICO Resolución Acúsense")
        )
        assertEquals(
            "MICRO SD 64GB 1 AÑO DE GARANTIA",
            InventoryTextSanitizer.removeAccentsCharByChar("MICRO SD 64GB 1 AÑO DE GARANTÍA")
        )
    }

    @Test
    fun `repairCorruptedCharacters fixes all mojibake U+FFFD cases from RTDB`() {
        val cases = mapOf(
            "CABLE EXTENSI\uFFFDN USB 1_5 MTS, MACHO _HEMBRA CON FILTRO" to
                "CABLE EXTENSION USB 1.5 MTS, MACHO _HEMBRA CON FILTRO",
            "CABLE UTP CATEGOR\uFFFDA 5 ALEACION EXTERIOR 100M" to
                "CABLE UTP CATEGORIA 5 ALEACION EXTERIOR 100M",
            "CAMARA DOMO PLASTICA Resoluci\uFFFDn 1080P 2_8MM" to
                "CAMARA DOMO PLASTICA Resolucion 1080P 2.8MM",
            "CAMARA DOMO TURBO HD 2MP PL\uFFFDSTICO LENTE E 2_8 MM IP66" to
                "CAMARA DOMO TURBO HD 2MP PLASTICO LENTE E 2.8 MM IP66",
            "DISTRIBUIDOR DE ENERG\uFFFDA 6 SALIDAS" to
                "DISTRIBUIDOR DE ENERGIA 6 SALIDAS",
            "DVR 4CH TURBO 4MP lite 1BAHIA_10TB H_265+ Ac\uFFFDsense HIKVISION" to
                "DVR 4CH TURBO 4MP lite 1BAHIA_10TB H.265+ Acusense HIKVISION",
            "PARADOX K32 + M\uFFFDDULO DE TECLADO LED" to
                "PARADOX K32 + MODULO DE TECLADO LED",
            "SIRENA C\uFFFDNICA 20W PARA ALARMA" to
                "SIRENA CONICA 20W PARA ALARMA",
            "MICROFONO TIPO PINHOLE PARA INSTALACI\uFFFDN OCULTA" to
                "MICROFONO TIPO PINHOLE PARA INSTALACION OCULTA",
            "DISCO DURO DE 2 TB SEAGATE DE 3_5 DE TAMA\uFFFDO, DISE\uFFFDADO PARA V\uFFFDDEO VIGILANCIA, CON FUNCINAMIENTO 24_7 3 A\uFFFDOS GARANTIA" to
                "DISCO DURO DE 2 TB SEAGATE DE 3.5 DE TAMAÑO, DISEÑADO PARA VIDEO VIGILANCIA, CON FUNCINAMIENTO 24_7 3 AÑOS GARANTIA",
            "PROTECTOR LAMINA CAM BALA PEQUE\uFFFDA" to
                "PROTECTOR LAMINA CAM BALA PEQUEÑA",
            "PROTECTOR VARILLA DOMO PEQUE\uFFFDO BLANCO_NEGRO" to
                "PROTECTOR VARILLA DOMO PEQUEÑO BLANCO_NEGRO",
            "CAMARA WIFI DOBLE LENTE 5MP ROBOTICA GIRA 360\uFFFD EZVIZ" to
                "CAMARA WIFI DOBLE LENTE 5MP ROBOTICA GIRA 360° EZVIZ",
            "SENSOR DE ALARMA PIR ANGULO 85_9\uFFFD COBERTURA" to
                "SENSOR DE ALARMA PIR ANGULO 85.9° COBERTURA"
        )

        for ((raw, expected) in cases) {
            val actual = InventoryTextSanitizer.sanitizeProductName(raw)
            assertEquals("Failed for: $raw", expected, actual)
            assertFalse("Still contains U+FFFD: $actual", '\uFFFD' in actual)
        }
    }

    @Test
    fun `sanitizeProductModel removes accents and repairs corrupted model names`() {
        assertEquals("MICROFONO", InventoryTextSanitizer.sanitizeProductModel("MICR\uFFFDFONO"))
        assertEquals("MICROFONO", InventoryTextSanitizer.sanitizeProductModel("MICRÓFONO"))
    }

    @Test
    fun `replaceMeasurementUnderscores converts meter and metric decimals while keeping ratios intact`() {
        assertEquals("CABLE HDMI 1.8 METROS", InventoryTextSanitizer.replaceMeasurementUnderscores("CABLE HDMI 1_8 METROS"))
        assertEquals("1.8 MTS CON DOBLE FILTRO PARA MONITOR", InventoryTextSanitizer.replaceMeasurementUnderscores("1_8 MTS CON DOBLE FILTRO PARA MONITOR"))
        assertEquals("CABLE HDMI A MICRO HDMI 1.8M", InventoryTextSanitizer.replaceMeasurementUnderscores("CABLE HDMI A MICRO HDMI 1_8M"))
        assertEquals("EXTENSION USB DE 5.0M DESOXIGENADO", InventoryTextSanitizer.replaceMeasurementUnderscores("EXTENSION USB DE 5_0M DESOXIGENADO"))
        assertEquals("CAJA METALICA PARA ALARMA 28X28X7.6 CM", InventoryTextSanitizer.replaceMeasurementUnderscores("CAJA METALICA PARA ALARMA 28X28X7_6 CM"))
        assertEquals("CAMARA DOMO 1080P INT TURRET 0.02LUXF2.8 EXIR", InventoryTextSanitizer.replaceMeasurementUnderscores("CAMARA DOMO 1080P INT TURRET 0_02LUXF2_8 EXIR"))
        assertEquals("DVR 16CH 1BAHIA_10TBH.265+ HDMI_VGA", InventoryTextSanitizer.replaceMeasurementUnderscores("DVR 16CH 1BAHIA_10TBH_265+ HDMI_VGA"))
        assertEquals("HUB SWITCH USB 3.0 DE 7 PUERTOS", InventoryTextSanitizer.replaceMeasurementUnderscores("HUB SWITCH USB 3_0 DE 7 PUERTOS"))

        // Non-decimal underscores must NOT become decimal dots
        assertEquals("CAMARA 2MP IP66 1_3 CMOS LENTE 2.8MM", InventoryTextSanitizer.replaceMeasurementUnderscores("CAMARA 2MP IP66 1_3 CMOS LENTE 2_8MM"))
        assertEquals("SWITCH 5P TPLINK GIGABIT 10_100_1000", InventoryTextSanitizer.replaceMeasurementUnderscores("SWITCH 5P TPLINK GIGABIT 10_100_1000"))
        assertEquals("CARGADOR 12v_2 A", InventoryTextSanitizer.replaceMeasurementUnderscores("CARGADOR 12v_2 A"))
    }

    @Test
    fun `transformEntries normalizes text first then sets quantity to 10 and keeps Firebase-safe keys`() {
        val rawEntries = listOf(
            RawInventoryEntry(
                productId = "CABLE HDMI 1_8 MTS",
                rawName = "CABLE HDMI 1_8 MTS",
                rawModel = "HDMI1.8",
                currentQuantity = 0,
                unitPrice = 8000.0
            ),
            RawInventoryEntry(
                productId = "CABLE EXTENSI\uFFFDN USB 1_5 MTS",
                rawName = "CABLE EXTENSI\uFFFDN USB 1_5 MTS",
                rawModel = "CABLEUSB1.5M",
                currentQuantity = 0,
                unitPrice = 7000.0
            ),
            RawInventoryEntry(
                productId = "550e8400-e29b-41d4-a716-446655440000",
                rawName = "CÁMARA 2_8MM RESOLUCIÓN 1_8 METROS",
                rawModel = "MICRÓFONO",
                currentQuantity = 3,
                unitPrice = 90000.0
            )
        )

        val result = InventoryTextSanitizer.transformEntries(rawEntries, targetQuantity = 10)

        assertEquals(3, result.size)

        // Entry 1: key stays Firebase-safe (underscore), display name has dot, qty = 10
        assertEquals("CABLE HDMI 1_8 MTS", result[0].targetKey)
        assertEquals("CABLE HDMI 1.8 MTS", result[0].cleanName)
        assertEquals(10, result[0].quantity)
        assertFalse(result[0].keyRenamed)

        // Entry 2: corrupted key is renamed cleanly without accents or dot, display name has dot, qty = 10
        assertEquals("CABLE EXTENSION USB 1_5 MTS", result[1].targetKey)
        assertEquals("CABLE EXTENSION USB 1.5 MTS", result[1].cleanName)
        assertEquals(10, result[1].quantity)
        assertTrue(result[1].keyRenamed)

        // Entry 3: UUID key preserved, display name & model sanitized, qty = 10
        assertEquals("550e8400-e29b-41d4-a716-446655440000", result[2].targetKey)
        assertEquals("CAMARA 2.8MM RESOLUCION 1.8 METROS", result[2].cleanName)
        assertEquals("MICROFONO", result[2].cleanModel)
        assertEquals(10, result[2].quantity)
        assertFalse(result[2].keyRenamed)

        // Verify Firebase RTDB forbidden key characters never appear in any targetKey
        val forbidden = setOf('.', '$', '#', '[', ']', '/')
        for (entry in result) {
            assertTrue(
                "Target key contains forbidden RTDB char: ${entry.targetKey}",
                entry.targetKey.none { it in forbidden }
            )
        }
    }
}
