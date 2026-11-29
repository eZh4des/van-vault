package com.vanvault.android.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vanvault.android.data.migration.InventoryMigrationResult
import com.vanvault.android.data.migration.InventoryOneTimeNormalizer
import com.vanvault.android.domain.model.Product
import com.vanvault.android.domain.model.StockStatus
import com.vanvault.android.domain.model.UserRole
import com.vanvault.android.domain.repository.ProductSearchResult
import com.vanvault.android.domain.usecase.AddProductUseCase
import com.vanvault.android.domain.usecase.DeleteProductUseCase
import com.vanvault.android.domain.usecase.ObserveInventoryUseCase
import com.vanvault.android.domain.usecase.ObserveUserProfileUseCase
import com.vanvault.android.domain.usecase.SearchProductsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel para [com.vanvault.android.ui.screens.InventoryScreen].
 *
 * Google Architecture (UI layer):
 *  - Expone [InventoryUiState] como única fuente de verdad (UDF, SSOT).
 *  - Toda la lógica de negocio se delega a UseCases.
 *  - La UI NUNCA instancia el repositorio ni Firebase.
 *
 * Pragmatic tip: el ViewModel sobrevive a recomposiciones y configuration changes.
 *
 * DI: Hilt provee los UseCases automáticamente gracias a `@HiltViewModel` +
 * `@Inject`. No necesitamos `ViewModelProvider.Factory` manual.
 */
@HiltViewModel
class InventoryViewModel @Inject constructor(
    private val observeInventory: ObserveInventoryUseCase,
    private val searchProducts: SearchProductsUseCase,
    private val addProduct: AddProductUseCase,
    private val deleteProduct: DeleteProductUseCase,
    private val observeUserProfile: ObserveUserProfileUseCase,
    private val inventoryOneTimeNormalizer: InventoryOneTimeNormalizer
) : ViewModel() {

    private val _uiState = MutableStateFlow(InventoryUiState())
    val uiState: StateFlow<InventoryUiState> = _uiState.asStateFlow()

    /**
     * Eventos one-shot (Snackbar, navegación, dialogs). No persisten en rotación.
     * El UI los consume con `LaunchedEffect { effects.collect { ... } }`.
     */
    private val _effects = MutableSharedFlow<InventoryEffect>(extraBufferCapacity = 4)
    val effects: SharedFlow<InventoryEffect> = _effects.asSharedFlow()

    // Lista maestra observada desde el SSOT de uiState (mantiene compatibilidad con AvailableScreen).
    val inventory: StateFlow<List<Product>> = _uiState
        .map { it.allProducts }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var searchJob: Job? = null
    private var inventoryJob: Job? = null
    private var initialLoadTimeoutJob: Job? = null

    init {
        observeInventoryStream()

        observeUserProfile()
            .catch { /* Mantener rol por defecto (CLIENT) si falla el stream */ }
            .onEach { profile ->
                val resolvedRole = profile?.role ?: UserRole.CLIENT
                _uiState.update { state ->
                    state.copy(currentRole = resolvedRole)
                }
                if (resolvedRole.canManageInventory) {
                    runOneTimeInventoryNormalization()
                }
            }
            .launchIn(viewModelScope)
    }

    private fun runOneTimeInventoryNormalization() {
        viewModelScope.launch {
            inventoryOneTimeNormalizer.runIfNeeded()
                .onSuccess { result ->
                    if (result is InventoryMigrationResult.Executed) {
                        _effects.tryEmit(
                            InventoryEffect.MigrationCompleted(
                                totalProducts = result.totalProducts,
                                normalizedNamesCount = result.normalizedNamesCount
                            )
                        )
                    }
                }
        }
    }

    /**
     * Observa el inventario en tiempo real con un temporizador de 3s solo para la
     * primera emisión real de Firebase (evita el falso `loadTimedOut` en el frame 0).
     */
    private fun observeInventoryStream() {
        inventoryJob?.cancel()
        initialLoadTimeoutJob?.cancel()

        var hasReceivedFirstEmission = false
        initialLoadTimeoutJob = viewModelScope.launch {
            delay(INITIAL_LOAD_TIMEOUT_MS)
            if (!hasReceivedFirstEmission) {
                _uiState.update { state ->
                    if (state.isLoading) {
                        state.copy(isLoading = false, loadTimedOut = true)
                    } else {
                        state
                    }
                }
            }
        }

        inventoryJob = observeInventory()
            .catch {
                initialLoadTimeoutJob?.cancel()
                _uiState.update { s -> s.copy(isLoading = false, loadTimedOut = true) }
            }
            .onEach { products ->
                hasReceivedFirstEmission = true
                initialLoadTimeoutJob?.cancel()
                _uiState.update { state ->
                    state.copy(
                        allProducts = products,
                        isLoading = false,
                        loadTimedOut = false
                    )
                }
            }
            .launchIn(viewModelScope)
    }

    // ---------- Acciones UI ----------

    fun onSearchActiveChange(active: Boolean) {
        _uiState.update { it.copy(isSearchActive = active) }
        if (!active) onSearchQueryChange("")
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        if (query.isBlank()) {
            _uiState.update { it.copy(searchResults = emptyList(), isSearching = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(300)
            _uiState.update { it.copy(isSearching = true) }
            when (val res = searchProducts(query)) {
                is ProductSearchResult.Success ->
                    _uiState.update { it.copy(searchResults = res.products, isSearching = false) }
                ProductSearchResult.Empty ->
                    _uiState.update { it.copy(searchResults = emptyList(), isSearching = false) }
                is ProductSearchResult.Error ->
                    _uiState.update { it.copy(searchResults = emptyList(), isSearching = false) }
            }
        }
    }

    fun onRefresh() {
        val shouldRestartStream = _uiState.value.loadTimedOut || inventoryJob?.isActive != true
        if (shouldRestartStream) {
            _uiState.update { it.copy(isLoading = true, loadTimedOut = false) }
            observeInventoryStream()
            return
        }
        _uiState.update { it.copy(isRefreshing = true) }
        viewModelScope.launch {
            delay(500)
            _uiState.update { it.copy(isRefreshing = false) }
        }
    }

    /**
     * Elimina un producto con posibilidad de Undo vía Snackbar.
     *
     * - Emite `Deleted(product)` tras confirmar la eliminación para que la UI muestre un Snackbar.
     * - Si el usuario pulsa "Deshacer", restauramos vía [onRestoreProduct].
     */
    fun onDeleteWithUndo(product: Product) {
        viewModelScope.launch {
            when (val outcome = deleteProduct(product.id)) {
                is DeleteProductUseCase.DeleteOutcome.Deleted ->
                    _effects.tryEmit(InventoryEffect.Deleted(outcome.product))
                is DeleteProductUseCase.DeleteOutcome.NotFound,
                is DeleteProductUseCase.DeleteOutcome.Failure -> Unit
            }
        }
    }

    /** Restaura un producto eliminado (Undo del Snackbar). */
    fun onRestoreProduct(product: Product) {
        viewModelScope.launch { addProduct(product) }
    }

    /** Elimina sin posibilidad de undo (uso legacy). */
    @Deprecated("Use onDeleteWithUndo for Nielsen #5 compliance")
    fun onDeleteProduct(id: String) {
        viewModelScope.launch {
            deleteProduct(id)
        }
    }

    fun onFilterChange(filter: StockFilter) {
        _uiState.update { it.copy(filter = filter) }
    }

    /**
     * Busca productos para el selector de eliminacion (FAB "Eliminar producto").
     *
     * Usa el mismo [SearchProductsUseCase] que la busqueda principal, pero
     * con debounce propio para no interferir con el estado de la pantalla.
     */
    fun onSearchForDeletion(query: String) {
        _uiState.update { it.copy(deleteQuery = query, isSearchingDeletion = true) }
        viewModelScope.launch {
            delay(300)
            val result = searchProducts(query)
            _uiState.update { state ->
                state.copy(
                    isSearchingDeletion = false,
                    deleteCandidates = when (result) {
                        is ProductSearchResult.Success -> result.products
                        else -> emptyList()
                    }
                )
            }
        }
    }

    fun onClearDeletionCandidates() {
        _uiState.update { it.copy(deleteCandidates = emptyList(), deleteQuery = "") }
    }

    companion object {
        private const val INITIAL_LOAD_TIMEOUT_MS = 3_000L
    }
}

/**
 * Eventos one-shot del VM. El UI los consume sin persistencia.
 *
 * `Deleted(product)` incluye el producto eliminado para que el UI
 * pueda mostrar el Snackbar Undo y restaurar vía [onRestoreProduct].
 */
sealed interface InventoryEffect {
    data class Deleted(val product: Product) : InventoryEffect
    data class MigrationCompleted(
        val totalProducts: Int,
        val normalizedNamesCount: Int
    ) : InventoryEffect
}

/**
 * Estado inmutable de la pantalla (UDF).
 * La UI observa este StateFlow y se recompone cuando cambia.
 */
data class InventoryUiState(
    val allProducts: List<Product> = emptyList(),
    val searchResults: List<Product> = emptyList(),
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val isLoading: Boolean = true,
    val isSearching: Boolean = false,
    val isRefreshing: Boolean = false,
    val filter: StockFilter = StockFilter.ALL,
    /** Rol actual del usuario observado reactivamente (principio de mínimo privilegio). */
    val currentRole: UserRole = UserRole.CLIENT,
    /** True si el fetch inicial de inventario tardo mas de 3s o fallo. */
    val loadTimedOut: Boolean = false,
    // --- Selector de eliminacion (FAB "Eliminar producto") ---
    val deleteQuery: String = "",
    val deleteCandidates: List<Product> = emptyList(),
    val isSearchingDeletion: Boolean = false
) {
    /**
     * Productos visibles, respetando:
     *  1. Búsqueda (si hay query activa, usa searchResults)
     *  2. Filtro de stock (si no hay búsqueda, aplica el filtro seleccionado)
     *  3. Lista completa (si no hay búsqueda NI filtro)
     */
    val visibleProducts: List<Product>
        get() = when {
            isSearchActive && searchQuery.isNotBlank() -> searchResults
            filter == StockFilter.ALL -> allProducts
            else -> allProducts.filter { it.stockStatus == filter.toStockStatus() }
        }

    val hasProducts: Boolean
        get() = allProducts.isNotEmpty()

    /**
     * Pantalla "vacia" cuando:
     *  - Cargo el inventario (loadTimedOut = true), O
     *  - Cargo OK pero no hay productos con quantity >= 1
     */
    val isEmpty: Boolean
        get() = allProducts.none { it.quantity >= 1 }

    /** Cuenta de productos por estado (para badges en los chips). */
    fun countFor(s: StockStatus): Int = allProducts.count { it.stockStatus == s }

    fun stockOf(product: Product): StockStatus = product.stockStatus
}

/**
 * Filtros del InventoryScreen. Cada uno mapea a un [StockStatus] del dominio.
 *
 * `ALL` es neutro (no aplica filtro de stock).
 */
enum class StockFilter(val label: String) {
    AVAILABLE("Disponible"),
    LOW_STOCK("Insuficiente"),
    OUT_OF_STOCK("Agotado"),
    ALL("Todos");

    internal fun toStockStatus(): StockStatus = when (this) {
        AVAILABLE -> StockStatus.AVAILABLE
        LOW_STOCK -> StockStatus.LOW_STOCK
        OUT_OF_STOCK -> StockStatus.OUT_OF_STOCK
        ALL -> StockStatus.AVAILABLE  // no se usa cuando es ALL
    }
}