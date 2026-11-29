package com.vanvault.android.data.migration

import android.content.Context
import android.util.Log
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.FirebaseDatabase
import com.vanvault.android.data.repository.ProductRepositoryImpl
import com.vanvault.android.data.repository.normalizeProductKey
import com.vanvault.android.data.repository.tokenize
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Resultado de la ejecución única de normalización y carga inicial de inventario.
 */
sealed interface InventoryMigrationResult {
    /** La migración única ya fue ejecutada anteriormente (local o remotamente). */
    data object AlreadyExecuted : InventoryMigrationResult

    /** No había productos en `/inventory` para procesar todavía. */
    data object EmptyInventory : InventoryMigrationResult

    /** Migración ejecutada con éxito por única vez. */
    data class Executed(
        val totalProducts: Int,
        val normalizedNamesCount: Int,
        val renamedKeysCount: Int,
        val updatedQuantityCount: Int
    ) : InventoryMigrationResult
}

/**
 * Registro extraído de `/inventory/{productId}` antes de aplicar las transformaciones.
 */
data class RawInventoryEntry(
    val productId: String,
    val rawName: String,
    val rawModel: String,
    val currentQuantity: Int,
    val unitPrice: Double
)

/**
 * Registro normalizado listo para persistirse en Firebase RTDB.
 */
data class NormalizedInventoryEntry(
    val originalId: String,
    val targetKey: String,
    val cleanName: String,
    val cleanModel: String,
    val quantity: Int,
    val unitPrice: Double,
    val nameChanged: Boolean,
    val keyRenamed: Boolean
)

/**
 * Utilidad pura (sin dependencias de Android/Firebase) encargada de:
 *  1. Reparar caracteres corruptos (`\uFFFD`) provenientes de importaciones antiguas en ANSI/Latin-1.
 *  2. Recorrer carácter por carácter cada texto para identificar letras con tilde
 *     (respetando si está en MAYÚSCULA o minúscula) y reemplazarla por su letra base sin tilde.
 *  3. Reemplazar el carácter `_` por `.` en medidas decimales (metros, mm, cm, pulgadas, etc.),
 *     como `1_8 METROS` -> `1.8 METROS`, `1_8 MTS` -> `1.8 MTS`, `1_5 MTS` -> `1.5 MTS`, `5_0M` -> `5.0M`.
 */
object InventoryTextSanitizer {

    private const val REPLACEMENT_CHAR = '\uFFFD'

    /**
     * Tabla de recuperación de palabras afectadas por codificación ANSI/PowerShell en RTDB
     * (`\uFFFD`) antes de retirar tildes y conservar `Ñ`/`°` en UTF-8 limpio.
     */
    private val CORRUPTED_WORD_REPAIRS: List<Pair<String, String>> = listOf(
        "EXTENSI${REPLACEMENT_CHAR}N" to "EXTENSIÓN",
        "Extensi${REPLACEMENT_CHAR}n" to "Extensión",
        "extensi${REPLACEMENT_CHAR}n" to "extensión",
        "CATEGOR${REPLACEMENT_CHAR}A" to "CATEGORÍA",
        "Categor${REPLACEMENT_CHAR}a" to "Categoría",
        "categor${REPLACEMENT_CHAR}a" to "categoría",
        "RESOLUCI${REPLACEMENT_CHAR}N" to "RESOLUCIÓN",
        "Resoluci${REPLACEMENT_CHAR}n" to "Resolución",
        "resoluci${REPLACEMENT_CHAR}n" to "resolución",
        "PL${REPLACEMENT_CHAR}STICO" to "PLÁSTICO",
        "Pl${REPLACEMENT_CHAR}stico" to "Plástico",
        "pl${REPLACEMENT_CHAR}stico" to "plástico",
        "TAMA${REPLACEMENT_CHAR}O" to "TAMAÑO",
        "Tama${REPLACEMENT_CHAR}o" to "Tamaño",
        "tama${REPLACEMENT_CHAR}o" to "tamaño",
        "DISE${REPLACEMENT_CHAR}ADO" to "DISEÑADO",
        "Dise${REPLACEMENT_CHAR}ado" to "Diseñado",
        "dise${REPLACEMENT_CHAR}ado" to "diseñado",
        "V${REPLACEMENT_CHAR}DEO" to "VÍDEO",
        "V${REPLACEMENT_CHAR}deo" to "Vídeo",
        "v${REPLACEMENT_CHAR}deo" to "vídeo",
        "A${REPLACEMENT_CHAR}OS" to "AÑOS",
        "A${REPLACEMENT_CHAR}os" to "Años",
        "a${REPLACEMENT_CHAR}os" to "años",
        "A${REPLACEMENT_CHAR}O" to "AÑO",
        "A${REPLACEMENT_CHAR}o" to "Año",
        "a${REPLACEMENT_CHAR}o" to "año",
        "ENERG${REPLACEMENT_CHAR}A" to "ENERGÍA",
        "Energ${REPLACEMENT_CHAR}a" to "Energía",
        "energ${REPLACEMENT_CHAR}a" to "energía",
        "AC${REPLACEMENT_CHAR}SENSE" to "ACÚSENSE",
        "Ac${REPLACEMENT_CHAR}sense" to "Acúsense",
        "ac${REPLACEMENT_CHAR}sense" to "acúsense",
        "MICR${REPLACEMENT_CHAR}FONO" to "MICRÓFONO",
        "Micr${REPLACEMENT_CHAR}fono" to "Micrófono",
        "micr${REPLACEMENT_CHAR}fono" to "micrófono",
        "INSTALACI${REPLACEMENT_CHAR}N" to "INSTALACIÓN",
        "Instalaci${REPLACEMENT_CHAR}n" to "Instalación",
        "instalaci${REPLACEMENT_CHAR}n" to "instalación",
        "M${REPLACEMENT_CHAR}DULO" to "MÓDULO",
        "M${REPLACEMENT_CHAR}dulo" to "Módulo",
        "m${REPLACEMENT_CHAR}dulo" to "módulo",
        "PEQUE${REPLACEMENT_CHAR}A" to "PEQUEÑA",
        "Peque${REPLACEMENT_CHAR}a" to "Pequeña",
        "peque${REPLACEMENT_CHAR}a" to "pequeña",
        "PEQUE${REPLACEMENT_CHAR}O" to "PEQUEÑO",
        "Peque${REPLACEMENT_CHAR}o" to "Pequeño",
        "peque${REPLACEMENT_CHAR}o" to "pequeño",
        "C${REPLACEMENT_CHAR}NICA" to "CÓNICA",
        "C${REPLACEMENT_CHAR}nica" to "Cónica",
        "c${REPLACEMENT_CHAR}nica" to "cónica",
        "360${REPLACEMENT_CHAR}" to "360°",
        "85_9${REPLACEMENT_CHAR}" to "85_9°",
        "85.9${REPLACEMENT_CHAR}" to "85.9°"
    )

    private val GENERIC_CORRUPTED_CION_UPPER = Regex("CI${REPLACEMENT_CHAR}N")
    private val GENERIC_CORRUPTED_CION_LOWER = Regex("ci${REPLACEMENT_CHAR}n")
    private val GENERIC_CORRUPTED_SION_UPPER = Regex("SI${REPLACEMENT_CHAR}N")
    private val GENERIC_CORRUPTED_SION_LOWER = Regex("si${REPLACEMENT_CHAR}n")
    private val GENERIC_CORRUPTED_DEGREE = Regex("(\\d)${REPLACEMENT_CHAR}")

    // Medidas decimales explícitas: 1_8 METROS, 1_8 MTS, 1_5 MTS, 5_0M, 1_8M, 2_8MM, 3_5MM, 7_6 CM, 0_02LUX, 85_9°
    private val DECIMAL_MEASUREMENT_WITH_UNIT = Regex(
        pattern = """(\d+)_(\d+)(?=\s*(?:(?:METROS?|MTRS?|MTS?|MM|CM|M)\b|LUX|°))""",
        option = RegexOption.IGNORE_CASE
    )
    // Aperturas / lentes / codecs / versiones técnicas con decimal: F1_2, F1_0, F2_8, H_265, H_264, USB 3_0, EXIR 2_0, DE 3_5, 2_8 20M
    private val DECIMAL_APERTURE = Regex("""(F\d)_(\d)\b""", RegexOption.IGNORE_CASE)
    private val DECIMAL_CODEC = Regex("""(H)_(\d{3})""", RegexOption.IGNORE_CASE)
    private val DECIMAL_USB_VERSION = Regex("""\b(USB\s+\d)_(\d)\b""", RegexOption.IGNORE_CASE)
    private val DECIMAL_EXIR_VERSION = Regex("""\b(EXIR\s+\d)_(\d)\b""", RegexOption.IGNORE_CASE)
    private val DECIMAL_DISK_INCHES = Regex("""\b(DE\s+3)_5\b""", RegexOption.IGNORE_CASE)
    private val DECIMAL_LENS_BEFORE_RANGE = Regex("""\b(2)_8(?=\s+20M|\s+20MTRS)""", RegexOption.IGNORE_CASE)

    private val UUID_REGEX = Regex(
        pattern = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$"
    )
    private val FIREBASE_PUSH_ID_REGEX = Regex("^-[A-Za-z0-9_-]{15,}$")

    /**
     * Repara secuencias corruptas `\uFFFD` presentes en registros antiguos de Firebase RTDB.
     */
    fun repairCorruptedCharacters(input: String): String {
        if (REPLACEMENT_CHAR !in input) return input
        var repaired = input
        for ((corrupted, clean) in CORRUPTED_WORD_REPAIRS) {
            if (corrupted in repaired) {
                repaired = repaired.replace(corrupted, clean)
            }
        }
        if (REPLACEMENT_CHAR in repaired) {
            repaired = repaired
                .replace(GENERIC_CORRUPTED_CION_UPPER, "CION")
                .replace(GENERIC_CORRUPTED_CION_LOWER, "cion")
                .replace(GENERIC_CORRUPTED_SION_UPPER, "SION")
                .replace(GENERIC_CORRUPTED_SION_LOWER, "sion")
                .replace(GENERIC_CORRUPTED_DEGREE, "$1°")
        }
        return repaired
    }

    /**
     * Recorre carácter por carácter [input], verifica si cada carácter es una letra con tilde
     * (distinguiendo mayúscula vs. minúscula), determina a qué letra corresponde y la reemplaza
     * por la misma letra sin tilde conservando exactamente su capitalización.
     */
    fun removeAccentsCharByChar(input: String): String {
        val result = StringBuilder(input.length)
        for (ch in input) {
            val replacement = if (ch.isUpperCase()) {
                when (ch) {
                    'Á', 'À', 'Â', 'Ã', 'Ä' -> 'A'
                    'É', 'È', 'Ê', 'Ë' -> 'E'
                    'Í', 'Ì', 'Î', 'Ï' -> 'I'
                    'Ó', 'Ò', 'Ô', 'Õ', 'Ö' -> 'O'
                    'Ú', 'Ù', 'Û', 'Ü' -> 'U'
                    else -> ch
                }
            } else {
                when (ch) {
                    'á', 'à', 'â', 'ã', 'ä' -> 'a'
                    'é', 'è', 'ê', 'ë' -> 'e'
                    'í', 'ì', 'î', 'ï' -> 'i'
                    'ó', 'ò', 'ô', 'õ', 'ö' -> 'o'
                    'ú', 'ù', 'û', 'ü' -> 'u'
                    else -> ch
                }
            }
            result.append(replacement)
        }
        return result.toString()
    }

    /**
     * Sustituye `_` por `.` en medidas decimales (ej. `1_8 METROS` -> `1.8 METROS`,
     * `1_8 MTS` -> `1.8 MTS`, `1_5 MTS` -> `1.5 MTS`, `5_0M` -> `5.0M`, `2_8MM` -> `2.8MM`),
     * sin alterar separadores que no son decimales (`10_100`, `24_7`, `1_3 CMOS`, `12v_2 A`).
     */
    fun replaceMeasurementUnderscores(input: String): String {
        return input
            .replace(DECIMAL_MEASUREMENT_WITH_UNIT, "$1.$2")
            .replace(DECIMAL_APERTURE, "$1.$2")
            .replace(DECIMAL_CODEC, "$1.$2")
            .replace(DECIMAL_USB_VERSION, "$1.$2")
            .replace(DECIMAL_EXIR_VERSION, "$1.$2")
            .replace(DECIMAL_DISK_INCHES, "$1.5")
            .replace(DECIMAL_LENS_BEFORE_RANGE, "$1.8")
    }

    /**
     * Pipeline completo de normalización para el nombre visible de un producto.
     */
    fun sanitizeProductName(raw: String): String {
        val trimmed = raw.trim()
        val repaired = repairCorruptedCharacters(trimmed)
        val withoutAccents = removeAccentsCharByChar(repaired)
        return replaceMeasurementUnderscores(withoutAccents)
    }

    /**
     * Pipeline de normalización para el campo `model` de un producto.
     */
    fun sanitizeProductModel(raw: String): String {
        val trimmed = raw.trim()
        val repaired = repairCorruptedCharacters(trimmed)
        return removeAccentsCharByChar(repaired)
    }

    /**
     * Detecta si la clave de Firebase es un UUID o Push-ID opaco (para preservarla sin renombrar).
     */
    fun isOpaqueProductId(key: String): Boolean =
        UUID_REGEX.matches(key) || FIREBASE_PUSH_ID_REGEX.matches(key)

    /**
     * Transforma una lista de productos extraídos de la base de datos en dos fases ordenadas:
     *  - Fase 1: limpieza de tildes carácter por carácter + sustitución `_` -> `.` en medidas.
     *  - Fase 2: asignación de la cantidad objetivo ([targetQuantity]) para todos los productos.
     */
    fun transformEntries(
        entries: List<RawInventoryEntry>,
        targetQuantity: Int = InventoryOneTimeNormalizer.TARGET_STOCK_QUANTITY
    ): List<NormalizedInventoryEntry> {
        // Fase 1: recorrer cada producto por su identificador y normalizar texto (tildes + decimales)
        val textNormalized = entries.map { entry ->
            val cleanName = sanitizeProductName(entry.rawName)
            val cleanModel = sanitizeProductModel(entry.rawModel)
            val targetKey = if (isOpaqueProductId(entry.productId)) {
                entry.productId
            } else {
                normalizeProductKey(cleanName) ?: entry.productId
            }
            NormalizedInventoryEntry(
                originalId = entry.productId,
                targetKey = targetKey,
                cleanName = cleanName,
                cleanModel = cleanModel,
                quantity = entry.currentQuantity,
                unitPrice = entry.unitPrice,
                nameChanged = cleanName != entry.rawName || cleanModel != entry.rawModel,
                keyRenamed = targetKey != entry.productId
            )
        }

        // Fase 2: actualizar la cantidad de todos los productos del inventario a 10 unidades
        return textNormalized.map { normalized ->
            normalized.copy(quantity = targetQuantity)
        }
    }
}

/**
 * Migración de un solo uso sobre Firebase Realtime Database (`/inventory` + `/searchIndex`).
 *
 * Orden de ejecución:
 *  1. Extrae todos los identificadores (`uuid` o nombre-clave) y datos de `/inventory`.
 *  2. Normaliza cada producto: elimina tildes carácter por carácter conservando mayúsculas/minúsculas
 *     (reparando además posibles `\uFFFD`) y reemplaza `_` por `.` en medidas decimales
 *     (ej. `1_8 MTS` -> `1.8 MTS`). El nombre con `.` se persiste en el campo `name` (que la app
 *     muestra en UI) y la clave de RTDB se mantiene libre de caracteres prohibidos por Firebase.
 *  3. Actualiza la cantidad (`quantity`) de todos los productos del inventario a `10` unidades
 *     y reconstruye `/searchIndex` atómicamente.
 *
 * Garantía de un solo uso (local y global en plan Spark $0):
 *  - Protegido en memoria por [Mutex] para evitar ejecuciones concurrentes.
 *  - Verifica bandera persistida localmente en `SharedPreferences`.
 *  - Verifica en RTDB si ya existe la marca `normalizedV1 = true` en `/inventory`, evitando que
 *    otro dispositivo o una reinstalación vuelva a sobrescribir cantidades reales a futuro.
 */
@Singleton
class InventoryOneTimeNormalizer @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val database: FirebaseDatabase
) {
    private val mutex = Mutex()

    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    suspend fun runIfNeeded(): Result<InventoryMigrationResult> = mutex.withLock {
        if (prefs.getBoolean(KEY_MIGRATION_V1_DONE, false)) {
            return Result.success(InventoryMigrationResult.AlreadyExecuted)
        }

        return runCatching {
            val inventorySnap = database
                .getReference(ProductRepositoryImpl.INVENTORY_PATH)
                .get()
                .await()

            if (!inventorySnap.exists() || inventorySnap.childrenCount == 0L) {
                return@runCatching InventoryMigrationResult.EmptyInventory
            }

            // Si otro dispositivo ya ejecutó esta migración única en RTDB, marcar localmente y salir
            val alreadyNormalizedRemotely = inventorySnap.children.any { child ->
                (child.child(MARKER_FIELD).value as? Boolean) == true
            }
            if (alreadyNormalizedRemotely) {
                prefs.edit().putBoolean(KEY_MIGRATION_V1_DONE, true).apply()
                Log.i(TAG, "Migración única de inventario ya estaba aplicada en RTDB; omitida.")
                return@runCatching InventoryMigrationResult.AlreadyExecuted
            }

            // Fase 1: extraer identificadores (UUID o nombre-clave) y contenido de cada producto
            val rawEntries = inventorySnap.children.mapNotNull { it.toRawEntryOrNull() }
            if (rawEntries.isEmpty()) {
                return@runCatching InventoryMigrationResult.EmptyInventory
            }

            // Fase 1 (texto) + Fase 2 (cantidad = 10)
            val normalizedEntries = InventoryTextSanitizer.transformEntries(
                entries = rawEntries,
                targetQuantity = TARGET_STOCK_QUANTITY
            )

            // Consolidar por targetKey sin colisiones ni borrados accidentales
            val entriesByTargetKey = linkedMapOf<String, NormalizedInventoryEntry>()
            for (entry in normalizedEntries) {
                entriesByTargetKey[entry.targetKey] = entry
            }

            val updates = mutableMapOf<String, Any?>()

            // Eliminar claves antiguas que cambiaron (ej. claves con tildes o caracteres corruptos)
            for (entry in normalizedEntries) {
                if (entry.keyRenamed && entry.originalId !in entriesByTargetKey) {
                    updates["${ProductRepositoryImpl.INVENTORY_PATH}/${entry.originalId}"] = null
                }
            }

            // Escribir productos normalizados con quantity = 10 y reconstruir /searchIndex completo
            val rebuiltSearchIndex = mutableMapOf<String, MutableMap<String, Boolean>>()
            for ((targetKey, entry) in entriesByTargetKey) {
                updates["${ProductRepositoryImpl.INVENTORY_PATH}/$targetKey"] = mapOf(
                    "name" to entry.cleanName,
                    "model" to entry.cleanModel,
                    "quantity" to entry.quantity,
                    "unitPrice" to entry.unitPrice,
                    MARKER_FIELD to true
                )

                val tokens = tokenize(entry.cleanName) +
                    tokenize(targetKey) +
                    tokenize(entry.cleanModel)
                for (token in tokens) {
                    rebuiltSearchIndex.getOrPut(token) { linkedMapOf() }[targetKey] = true
                }
            }

            updates[ProductRepositoryImpl.INDEX_PATH] = rebuiltSearchIndex

            // Aplicación atómica en RTDB (inventory + searchIndex)
            database.getReference().updateChildren(updates).await()

            // Persistir bandera local solo tras confirmación exitosa de Firebase
            prefs.edit().putBoolean(KEY_MIGRATION_V1_DONE, true).apply()

            val summary = InventoryMigrationResult.Executed(
                totalProducts = entriesByTargetKey.size,
                normalizedNamesCount = normalizedEntries.count { it.nameChanged },
                renamedKeysCount = normalizedEntries.count { it.keyRenamed },
                updatedQuantityCount = entriesByTargetKey.size
            )
            Log.i(
                TAG,
                "Migración única completada: total=${summary.totalProducts}, " +
                    "textosNormalizados=${summary.normalizedNamesCount}, " +
                    "clavesRenombradas=${summary.renamedKeysCount}, " +
                    "stockEn10=${summary.updatedQuantityCount}"
            )
            summary
        }.onFailure { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "No se pudo ejecutar la migración única de inventario: ${error.message}")
        }
    }

    private fun DataSnapshot.toRawEntryOrNull(): RawInventoryEntry? {
        if (!exists()) return null
        val productId = key?.takeIf { it.isNotBlank() } ?: return null
        val name = child("name").value?.toString()
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: productId
        val model = child("model").value?.toString()
            ?.takeIf { it.isNotBlank() }
            ?: child("modelOrBarcode").value?.toString().orEmpty()
        val quantity = when (val raw = child("quantity").value) {
            is Number -> raw.toInt()
            is String -> raw.trim().toIntOrNull() ?: 0
            else -> 0
        }
        val unitPrice = when (val raw = child("unitPrice").value) {
            is Number -> raw.toDouble()
            is String -> raw.trim().toDoubleOrNull() ?: 0.0
            else -> 0.0
        }
        return RawInventoryEntry(
            productId = productId,
            rawName = name,
            rawModel = model,
            currentQuantity = quantity,
            unitPrice = unitPrice
        )
    }

    companion object {
        private const val TAG = "InventoryMigration"
        private const val PREFS_NAME = "vanvault_one_time_migrations"
        private const val KEY_MIGRATION_V1_DONE = "inventory_normalize_and_set_qty_10_v1_done"
        const val MARKER_FIELD = "normalizedV1"
        const val TARGET_STOCK_QUANTITY = 10
    }
}
