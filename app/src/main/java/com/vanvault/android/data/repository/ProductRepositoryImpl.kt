package com.vanvault.android.data.repository

import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.vanvault.android.domain.model.Money
import com.vanvault.android.domain.model.Product
import com.vanvault.android.domain.repository.ProductLookupResult
import com.vanvault.android.domain.repository.ProductRepository
import com.vanvault.android.domain.repository.ProductSearchResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Implementación Firebase de [ProductRepository].
 *
 * Arquitectura (Google):
 *  - Capa data (esta clase) encapsula Firebase.
 *  - Expone el modelo de dominio ([Product] con [Money]).
 *  - La UI solo conoce la interfaz del dominio (orthogonality / The Pragmatic Programmer).
 *
 * Esquema Firebase (compatibilidad dual — Decisión A3):
 *   inventory/{name}            -> { model, quantity, unitPrice }        (formato stock.json)
 *   inventory/{pushId}          -> { name, modelOrBarcode, quantity, unitPrice } (legacy)
 *   searchIndex/{token}/{key}   -> true
 *
 * Todas las mutaciones ([save], [update], [delete]) actualizan `inventory` y `searchIndex`
 * atómicamente mediante un único `database.getReference().updateChildren(updates)`.
 *
 * DI: Hilt inyecta [FirebaseDatabase] desde [com.vanvault.android.di.FirebaseModule].
 */
@Singleton
class ProductRepositoryImpl @Inject constructor(
    private val database: FirebaseDatabase
) : ProductRepository {

    override fun observeInventory(): Flow<List<Product>> = callbackFlow {
        val ref = database.getReference(INVENTORY_PATH)
        val listener = ref.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val products = snapshot.children.mapNotNull { it.toDomainOrNull() }
                trySend(products)
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        })
        awaitClose { ref.removeEventListener(listener) }
    }

    override suspend fun search(query: String, limit: Int): ProductSearchResult {
        val words = tokenize(query)
        if (words.isEmpty()) return ProductSearchResult.Empty
        return try {
            // 1) Intentar con el searchIndex (O(log n) gracias a orderByKey)
            val keySets = coroutineScope {
                words.map { w -> async { keysForWordPrefix(w) } }.awaitAll()
            }
            val keys = organizeCandidates(intersectAll(keySets))

            // 2) Si el index esta vacio o no devuelve productos vigentes, fallback a
            //    busqueda lineal en /inventory (soporta datos legacy sin searchIndex).
            val indexedProducts = if (keys.isNotEmpty()) {
                val page = keys.take(limit)
                coroutineScope {
                    page.map { key -> async { readProduct(key) } }.awaitAll().filterNotNull()
                }
            } else {
                emptyList()
            }

            val products = if (indexedProducts.isNotEmpty()) {
                indexedProducts
            } else {
                linearSearch(words, limit)
            }

            if (products.isEmpty()) ProductSearchResult.Empty
            else ProductSearchResult.Success(products, hasMore = products.size >= limit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ProductSearchResult.Error(e.message ?: "No se pudo consultar el inventario")
        }
    }

    /**
     * Busqueda lineal (fallback) en /inventory cuando el searchIndex no
     * devuelve resultados. Es O(n) pero solo se activa como red de seguridad.
     *
     * Filtra productos cuyos tokens (de nombre + modelo) contienen TODAS
     * las palabras de la query (interseccion).
     */
    private suspend fun linearSearch(words: Set<String>, limit: Int): List<Product> {
        val all = readAllInventory()
        return all.filter { product ->
            val productTokens = tokenize(product.name) + tokenize(product.modelOrBarcode)
            words.all { w -> productTokens.any { it.contains(w) } }
        }.take(limit)
    }

    /**
     * Lee TODOS los productos de /inventory. Usado solo por linearSearch
     * (fallback). Para datasets grandes (>10k) seria preferible paginar.
     */
    private suspend fun readAllInventory(): List<Product> {
        val snap = database.getReference(INVENTORY_PATH).get().await()
        return snap.children.mapNotNull { it.toDomainOrNull() }
    }

    override suspend fun findByName(name: String): ProductLookupResult {
        val key = normalizeProductKey(name) ?: return ProductLookupResult.Error("Ingresa un nombre")
        return try {
            val product = readProduct(key)
            if (product == null) ProductLookupResult.NotFound else ProductLookupResult.Found(product)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ProductLookupResult.Error(e.message ?: "No se pudo consultar el inventario")
        }
    }

    override suspend fun findById(id: String): Product? = readProduct(id)

    override suspend fun save(product: Product): Result<Unit> = runCatching {
        val key = normalizeProductKey(product.name)
            ?: throw IllegalArgumentException("Nombre inválido para guardar")
        val updates = mutableMapOf<String, Any?>()
        // Limpiar posibles tokens obsoletos si existía un producto previo con la misma key
        collectIndexRemovals(productKeys = setOf(key), into = updates)
        updates["$INVENTORY_PATH/$key"] = product.toFirebaseDto()
        for (path in searchIndexPaths(key, product.modelOrBarcode, INDEX_PATH)) {
            updates[path] = true
        }
        database.getReference().updateChildren(updates).await()
        Unit
    }.onFailure { if (it is CancellationException) throw it }

    override suspend fun update(product: Product): Result<Unit> = runCatching {
        val newKey = normalizeProductKey(product.name)
            ?: throw IllegalArgumentException("Nombre inválido para actualizar")

        // Preservar la key exacta existente en RTDB (soporta keys normalizadas y Push-IDs legacy).
        val oldKey = product.id.takeIf { it.isNotBlank() }
        val isRename = oldKey != null && oldKey != newKey

        val updates = mutableMapOf<String, Any?>()

        // 1) Limpiar entradas anteriores del searchIndex para oldKey y tokens obsoletos de newKey.
        val keysToClean = buildSet {
            if (oldKey != null) add(oldKey)
            add(newKey)
        }
        collectIndexRemovals(productKeys = keysToClean, into = updates)

        // 2) Eliminar nodo anterior en /inventory si se renombró (o migró desde Push-ID).
        if (isRename) {
            updates["$INVENTORY_PATH/$oldKey"] = null
        }

        // 3) Escribir el producto actualizado en /inventory/{newKey}.
        updates["$INVENTORY_PATH/$newKey"] = product.toFirebaseDto()

        // 4) Escribir entradas vigentes del searchIndex (sobrescribe cualquier null de tokens que siguen activos).
        for (path in searchIndexPaths(newKey, product.modelOrBarcode, INDEX_PATH)) {
            updates[path] = true
        }

        // 5) Aplicar todos los cambios atómicamente en un único updateChildren.
        database.getReference().updateChildren(updates).await()
        Unit
    }.onFailure { if (it is CancellationException) throw it }

    override suspend fun delete(id: String): Result<Unit> = runCatching {
        require(id.isNotBlank()) { "ID de producto inválido para eliminar" }
        val updates = mutableMapOf<String, Any?>(
            "$INVENTORY_PATH/$id" to null
        )
        collectIndexRemovals(productKeys = setOf(id), into = updates)
        database.getReference().updateChildren(updates).await()
        Unit
    }.onFailure { if (it is CancellationException) throw it }

    override suspend fun decrementInventoryQuantities(
        productQuantities: Map<String, Int>
    ): Result<Unit> = runCatching {
        val validEntries = productQuantities.entries
            .filter { (productId, qty) -> productId.isNotBlank() && qty > 0 }
        if (validEntries.isEmpty()) return@runCatching

        val inventoryRef = database.getReference(INVENTORY_PATH)
        val snapshots = coroutineScope {
            validEntries.map { (productId, qtyToDeduct) ->
                async {
                    val snapshot = inventoryRef.child(productId).get().await()
                    Triple(productId, qtyToDeduct, snapshot)
                }
            }.awaitAll()
        }

        val updates = mutableMapOf<String, Any?>()
        for ((productId, qtyToDeduct, snapshot) in snapshots) {
            if (snapshot.exists()) {
                val currentQty = parseInt(snapshot.child("quantity").value)
                val newQty = (currentQty - qtyToDeduct).coerceAtLeast(0)
                updates["$INVENTORY_PATH/$productId/quantity"] = newQty
            }
        }

        if (updates.isNotEmpty()) {
            database.getReference().updateChildren(updates).await()
        }
        Unit
    }.onFailure { if (it is CancellationException) throw it }

    // ---------- Internals ----------

    /**
     * Recolecta en [into] las rutas `"$INDEX_PATH/{token}/{productKey}" = null`
     * para todas las entradas del `searchIndex` que apunten a cualquiera de [productKeys].
     *
     * Permite combinar la limpieza del índice con cambios en `/inventory`
     * dentro de un único `updateChildren` atómico.
     */
    private suspend fun collectIndexRemovals(
        productKeys: Set<String>,
        into: MutableMap<String, Any?>
    ) {
        if (productKeys.isEmpty()) return
        val snapshot = database.getReference(INDEX_PATH).get().await()
        for (tokenSnap in snapshot.children) {
            val token = tokenSnap.key ?: continue
            for (productKey in productKeys) {
                if (tokenSnap.hasChild(productKey)) {
                    into["$INDEX_PATH/$token/$productKey"] = null
                }
            }
        }
    }

    private suspend fun keysForWordPrefix(prefix: String): Set<String> {
        val snapshot = database.getReference(INDEX_PATH)
            .orderByKey()
            .startAt(prefix)
            .endAt(prefix + "\uf8ff")
            .get()
            .await()
        val keys = linkedSetOf<String>()
        for (word in snapshot.children) {
            for (productKey in word.children) productKey.key?.let(keys::add)
        }
        return keys
    }

    private suspend fun readProduct(key: String): Product? {
        val snap = database.getReference(INVENTORY_PATH).child(key).get().await()
        return snap.toDomainOrNull()
    }

    private fun Product.toFirebaseDto(): Map<String, Any> = mapOf(
        "name" to name.trim(),
        "model" to modelOrBarcode,
        "quantity" to quantity,
        "unitPrice" to (unitPrice.cents / 100.0)
    )

    /**
     * Mapea un nodo de `/inventory/{key}` a [Product] con compatibilidad dual (Decisión A3):
     *  - Formato `stock.json`: key = nombre normalizado, hijos `model`, `quantity`, `unitPrice`.
     *  - Formato legacy Push-ID: hijo `name` (fallback a `key`), hijo `modelOrBarcode`
     *    (fallback cuando `model` es null/blank), `quantity`, `unitPrice`.
     *
     * Siempre preserva `id = key` para que [update] y [delete] operen correctamente sobre
     * registros Push-ID existentes y registros con key normalizada.
     */
    private fun DataSnapshot.toDomainOrNull(): Product? {
        if (!exists()) return null
        val snapshotKey = key ?: return null
        val name = child("name").value?.toString()
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: snapshotKey
        val model = child("model").value?.toString()
            ?.takeIf { it.isNotBlank() }
            ?: child("modelOrBarcode").value?.toString().orEmpty()
        val quantity = parseInt(child("quantity").value)
        val unitPrice = parseDouble(child("unitPrice").value)
        return Product(
            id = snapshotKey,
            name = name,
            modelOrBarcode = model,
            quantity = quantity,
            unitPrice = Money.fromDouble(unitPrice)
        )
    }

    private fun parseInt(raw: Any?): Int = when (raw) {
        is Number -> raw.toInt()
        is String -> raw.trim().toIntOrNull() ?: 0
        else -> 0
    }

    private fun parseDouble(raw: Any?): Double = when (raw) {
        is Number -> raw.toDouble()
        is String -> raw.trim().toDoubleOrNull() ?: 0.0
        else -> 0.0
    }

    companion object {
        // "Put Abstractions in Code, Details in Metadata" (Pragmatic Programmer Tip 38)
        // Las rutas son detalles de Firebase; viven aquí como metadata, no como dependencias.
        const val INVENTORY_PATH = "inventory"
        const val INDEX_PATH = "searchIndex"
    }
}
