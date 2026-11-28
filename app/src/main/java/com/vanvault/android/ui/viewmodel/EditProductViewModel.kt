package com.vanvault.android.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vanvault.android.domain.model.Money
import com.vanvault.android.domain.model.Product
import com.vanvault.android.domain.repository.ProductRepository
import com.vanvault.android.domain.repository.ProductSearchResult
import com.vanvault.android.domain.usecase.AddProductUseCase
import com.vanvault.android.domain.usecase.DeleteProductUseCase
import com.vanvault.android.domain.usecase.SearchProductsUseCase
import com.vanvault.android.domain.usecase.UpdateProductUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel para la pantalla EditProduct.
 *
 * DI: Hilt provee [SearchProductsUseCase], [UpdateProductUseCase], [DeleteProductUseCase],
 * [ProductRepository] y [AddProductUseCase].
 */
@HiltViewModel
class EditProductViewModel @Inject constructor(
    private val searchProducts: SearchProductsUseCase,
    private val updateProduct: UpdateProductUseCase,
    private val deleteProduct: DeleteProductUseCase,
    private val productRepository: ProductRepository,
    private val addProductUseCase: AddProductUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditProductUiState())
    val uiState: StateFlow<EditProductUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<EditProductEffect>(extraBufferCapacity = 2)
    val effects: SharedFlow<EditProductEffect> = _effects.asSharedFlow()

    fun onQueryChange(q: String) = _uiState.update { it.copy(searchQuery = q) }

    fun onSearch() {
        val q = _uiState.value.searchQuery.trim()
        if (q.isBlank()) return
        _uiState.update { it.copy(isSearching = true) }
        viewModelScope.launch {
            when (val res = searchProducts(q)) {
                is ProductSearchResult.Success -> {
                    val products = res.products
                    _uiState.update {
                        it.copy(
                            isSearching = false,
                            searchResults = products
                        )
                    }
                    when {
                        products.isEmpty() -> _effects.tryEmit(EditProductEffect.NotFound)
                        products.size == 1 -> selectProduct(products.first())
                        else -> Unit
                    }
                }
                ProductSearchResult.Empty -> {
                    _uiState.update { it.copy(isSearching = false, searchResults = emptyList()) }
                    _effects.tryEmit(EditProductEffect.NotFound)
                }
                is ProductSearchResult.Error -> {
                    _uiState.update { it.copy(isSearching = false, searchResults = emptyList()) }
                    _effects.tryEmit(EditProductEffect.Error(res.message))
                }
            }
        }
    }

    fun onSelectFromList(product: Product) = selectProduct(product)

    /**
     * Carga un producto directamente por ID desde [ProductRepository.findById]
     * para evitar búsquedas redundantes al tocar una tarjeta del inventario (Ítem 09 — WCAG 3.3.7).
     */
    fun loadProductById(productId: String) {
        val trimmedId = productId.trim()
        if (trimmedId.isBlank()) return
        if (_uiState.value.currentProductId == trimmedId) return

        _uiState.update { it.copy(isSearching = true) }
        viewModelScope.launch {
            try {
                val product = productRepository.findById(trimmedId)
                _uiState.update { it.copy(isSearching = false) }
                if (product != null) {
                    selectProduct(product)
                } else {
                    _effects.tryEmit(EditProductEffect.NotFound)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isSearching = false) }
                _effects.tryEmit(
                    EditProductEffect.Error(e.message ?: "No se pudo cargar el producto")
                )
            }
        }
    }

    private fun selectProduct(product: Product) {
        val formattedPrice = if (product.unitPrice.cents % 100L == 0L) {
            (product.unitPrice.cents / 100L).toString()
        } else {
            (product.unitPrice.cents / 100.0).toString()
        }
        _uiState.update {
            it.copy(
                currentProductId = product.id,
                name = product.name,
                modelOrBarcode = product.modelOrBarcode,
                quantity = product.quantity.toString(),
                unitPrice = formattedPrice,
                nameError = null,
                quantityError = null,
                priceError = null,
                searchResults = emptyList()
            ).markOriginal()
        }
    }

    fun onNameChange(v: String) = _uiState.update { it.copy(name = v, nameError = null) }
    fun onModelChange(v: String) = _uiState.update { it.copy(modelOrBarcode = v) }
    fun onQuantityChange(v: String) = _uiState.update { it.copy(quantity = v, quantityError = null) }
    fun onPriceChange(v: String) = _uiState.update { it.copy(unitPrice = v, priceError = null) }

    fun onSave() {
        val s = _uiState.value
        val productId = s.currentProductId ?: return
        if (s.isSaving || s.isDeleting) return

        val trimmedName = s.name.trim()
        val nameError = when {
            trimmedName.isBlank() -> "El nombre es obligatorio"
            trimmedName.length < 3 -> "Mínimo 3 caracteres"
            trimmedName.length > 100 -> "Máximo 100 caracteres"
            else -> null
        }

        val parsedQty = s.quantity.trim().toIntOrNull()
        val quantityError = when {
            s.quantity.isBlank() -> "La cantidad es obligatoria"
            parsedQty == null -> "Ingresa un número entero válido"
            parsedQty < 0 -> "La cantidad no puede ser negativa"
            else -> null
        }

        val parsedPrice = s.unitPrice.trim().toDoubleOrNull()
        val priceError = when {
            s.unitPrice.isBlank() -> "El precio es obligatorio"
            parsedPrice == null -> "Ingresa un precio unitario válido"
            parsedPrice < 0.0 -> "El precio no puede ser negativo"
            else -> null
        }

        _uiState.update {
            it.copy(
                nameError = nameError,
                quantityError = quantityError,
                priceError = priceError
            )
        }

        if (nameError != null || quantityError != null || priceError != null) return

        if (s.modelOrBarcode.isBlank()) {
            _effects.tryEmit(EditProductEffect.Error("Por favor llena todos los campos"))
            return
        }

        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val product = Product(
                id = productId,
                name = trimmedName,
                modelOrBarcode = s.modelOrBarcode.trim(),
                quantity = parsedQty!!,
                unitPrice = Money.fromDouble(parsedPrice!!)
            )
            val result = updateProduct(product)
            _uiState.update { it.copy(isSaving = false) }
            result
                .onSuccess { _effects.tryEmit(EditProductEffect.Saved) }
                .onFailure { _effects.tryEmit(EditProductEffect.Error(it.message ?: "Error al actualizar")) }
        }
    }

    /**
     * Elimina el producto seleccionado actualmente mediante [DeleteProductUseCase].
     *
     * Debe invocarse tras confirmación del usuario (ConfirmActionDialog — Ítem 13).
     * Limpia la selección en [uiState] y emite [EditProductEffect.Deleted] con el producto eliminado
     * para ofrecer acción de deshacer en Snackbar.
     */
    fun onDelete() {
        val s = _uiState.value
        val productId = s.currentProductId ?: return
        if (s.isDeleting || s.isSaving) return

        val fallbackName = s.name.trim().ifEmpty { productId }
        _uiState.update { it.copy(isDeleting = true) }
        viewModelScope.launch {
            when (val outcome = deleteProduct(productId)) {
                is DeleteProductUseCase.DeleteOutcome.Deleted -> {
                    val deletedProduct = if (outcome.product.name.isBlank()) {
                        outcome.product.copy(name = fallbackName)
                    } else {
                        outcome.product
                    }
                    _uiState.update {
                        it.copy(
                            currentProductId = null,
                            name = "",
                            modelOrBarcode = "",
                            quantity = "",
                            unitPrice = "",
                            nameError = null,
                            quantityError = null,
                            priceError = null,
                            searchResults = emptyList(),
                            isDeleting = false,
                            originalSnapshot = null
                        )
                    }
                    _effects.tryEmit(EditProductEffect.Deleted(deletedProduct))
                }
                is DeleteProductUseCase.DeleteOutcome.NotFound -> {
                    _uiState.update { it.copy(isDeleting = false) }
                    _effects.tryEmit(EditProductEffect.Error(outcome.message))
                }
                is DeleteProductUseCase.DeleteOutcome.Failure -> {
                    _uiState.update { it.copy(isDeleting = false) }
                    _effects.tryEmit(EditProductEffect.Error(outcome.message))
                }
            }
        }
    }

    /**
     * Restaura un producto eliminado tras pulsar "Deshacer" en el Snackbar (Ítem 13).
     */
    fun onRestoreProduct(product: Product) {
        viewModelScope.launch {
            addProductUseCase(product)
                .onFailure {
                    _effects.tryEmit(
                        EditProductEffect.Error(it.message ?: "Error al restaurar el producto")
                    )
                }
        }
    }

    sealed interface EditProductEffect {
        data object Saved : EditProductEffect
        data class Deleted(val product: Product) : EditProductEffect {
            val productName: String get() = product.name
        }
        data object NotFound : EditProductEffect
        data class Error(val message: String) : EditProductEffect
    }
}

data class EditProductUiState(
    val searchQuery: String = "",
    val searchResults: List<Product> = emptyList(),
    val isSearching: Boolean = false,
    val currentProductId: String? = null,
    val name: String = "",
    val modelOrBarcode: String = "",
    val quantity: String = "",
    val unitPrice: String = "",
    val nameError: String? = null,
    val quantityError: String? = null,
    val priceError: String? = null,
    val isSaving: Boolean = false,
    val isDeleting: Boolean = false,
    val originalSnapshot: String? = null
) {
    val isEditing: Boolean get() = currentProductId != null
    val canSubmit: Boolean
        get() = isEditing &&
                name.isNotBlank() &&
                modelOrBarcode.isNotBlank() &&
                quantity.isNotBlank() &&
                unitPrice.isNotBlank() &&
                !isSaving &&
                !isDeleting

    /**
     * Guarda el snapshot original para detectar cambios sin guardar (T08 / Nielsen #5).
     */
    fun markOriginal(): EditProductUiState =
        copy(originalSnapshot = "$name|$modelOrBarcode|$quantity|$unitPrice")

    val hasUnsavedChanges: Boolean
        get() = isEditing && originalSnapshot != "$name|$modelOrBarcode|$quantity|$unitPrice"
}
