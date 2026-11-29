package com.vanvault.android.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vanvault.android.domain.model.Money
import com.vanvault.android.domain.model.MonthlyRoiPoint
import com.vanvault.android.domain.model.SaleRecord
import com.vanvault.android.domain.model.SoldItem
import com.vanvault.android.domain.model.TechnicianSalesSummary
import com.vanvault.android.domain.model.UserProfile
import com.vanvault.android.domain.model.UserRole
import com.vanvault.android.domain.repository.ProductRepository
import com.vanvault.android.domain.repository.SalesRepository
import com.vanvault.android.domain.repository.UserRepository
import com.vanvault.android.domain.usecase.ObserveUserProfileUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

/**
 * ViewModel unificado para la pestaña Ventas y Analítica ([com.vanvault.android.ui.screens.SalesScreen]).
 *
 * Consume exclusivamente ventas reales persistidas en Firebase RTDB (`/sales`).
 * Si aún no existen ventas registradas desde la app, expone `hasSales = false`
 * para mostrar un Empty State claro (sin datos ficticios ni ventas de ejemplo).
 */
@HiltViewModel
class SalesViewModel @Inject constructor(
    private val observeUserProfile: ObserveUserProfileUseCase,
    private val salesRepository: SalesRepository,
    private val productRepository: ProductRepository,
    private val userRepository: UserRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SalesUiState())
    val uiState: StateFlow<SalesUiState> = _uiState.asStateFlow()

    init {
        observeRealSalesAnalytics()
        ensureOfflineFallback()
    }

    private fun ensureOfflineFallback() {
        viewModelScope.launch {
            delay(OFFLINE_FALLBACK_TIMEOUT_MS)
            _uiState.update { state ->
                if (state.isLoading) state.copy(isLoading = false, hasSales = false) else state
            }
        }
    }

    private fun observeRealSalesAnalytics() {
        viewModelScope.launch {
            combine(
                observeUserProfile().catch { emit(null) },
                salesRepository.observeSales().catch { emit(emptyList()) },
                productRepository.observeInventory().catch { emit(emptyList()) }.onStart { emit(emptyList()) },
                userRepository.observeAllUsers().catch { emit(emptyList()) }.onStart { emit(emptyList()) }
            ) { profile, allSales, inventoryProducts, allUsers ->
                val resolvedRole = profile?.role ?: UserRole.TECHNICIAN
                val currentUid = profile?.uid.orEmpty()

                val scopedSales = if (resolvedRole == UserRole.ADMIN) {
                    allSales
                } else {
                    allSales.filter { sale ->
                        currentUid.isNotBlank() && sale.technicianId == currentUid
                    }
                }

                if (scopedSales.isEmpty()) {
                    return@combine SalesUiState(
                        isLoading = false,
                        currentRole = resolvedRole,
                        hasSales = false
                    )
                }

                val monthlyData = buildMonthlyPoints(scopedSales)
                val activeMonths = monthlyData.count {
                    it.revenue.cents > 0L || it.cost.cents > 0L
                }.coerceAtLeast(1)

                val totalRevenueCop = scopedSales.sumOf { it.effectiveRevenueCop }.toDouble()
                val totalCostCop = scopedSales.sumOf { it.effectiveCostCop }.toDouble()
                val totalProfitCop = totalRevenueCop - totalCostCop

                val soldUnits = scopedSales.sumOf { it.totalUnitsSold }
                val inventoryUnits = inventoryProducts.sumOf { it.quantity.coerceAtLeast(0) }
                val acquiredUnits = (inventoryUnits + soldUnits).coerceAtLeast(soldUnits)

                val techniciansById = allUsers
                    .filter { it.role == UserRole.TECHNICIAN }
                    .associateBy { it.uid }

                val techSummaries = buildRealTechnicianSummaries(
                    sales = allSales,
                    techniciansById = techniciansById
                )

                SalesUiState(
                    isLoading = false,
                    currentRole = resolvedRole,
                    hasSales = true,
                    soldEquipmentCount = soldUnits,
                    monthlyAverageSales = Money.fromDouble(totalRevenueCop / activeMonths),
                    monthlyAverageInvestment = Money.fromDouble(totalCostCop / activeMonths),
                    monthlyAverageReturn = Money.fromDouble(totalProfitCop / activeMonths),
                    annualMonthlyData = monthlyData,
                    acquiredProductsCount = acquiredUnits,
                    soldProductsCount = soldUnits,
                    technicianSummaries = techSummaries,
                    recentSoldItems = scopedSales.flatMap { it.toSoldItems() },
                    errorMessage = null
                )
            }.collect { nextState ->
                _uiState.value = nextState
            }
        }
    }

    fun refresh() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun buildMonthlyPoints(sales: List<SaleRecord>): List<MonthlyRoiPoint> {
        val revenueByMonth = DoubleArray(12)
        val costByMonth = DoubleArray(12)
        val calendar = Calendar.getInstance()

        for (sale in sales) {
            calendar.timeInMillis = if (sale.createdAt > 0L) sale.createdAt else System.currentTimeMillis()
            val monthIndex = calendar.get(Calendar.MONTH).coerceIn(0, 11)
            revenueByMonth[monthIndex] += sale.effectiveRevenueCop.toDouble()
            costByMonth[monthIndex] += sale.effectiveCostCop.toDouble()
        }

        return SPANISH_MONTHS.mapIndexed { idx, label ->
            val rev = revenueByMonth[idx]
            val cost = costByMonth[idx]
            MonthlyRoiPoint(
                monthLabel = label,
                revenue = Money.fromDouble(rev),
                cost = Money.fromDouble(cost),
                profit = Money.fromDouble(rev - cost)
            )
        }
    }

    private fun buildRealTechnicianSummaries(
        sales: List<SaleRecord>,
        techniciansById: Map<String, UserProfile>
    ): List<TechnicianSalesSummary> {
        if (sales.isEmpty()) return emptyList()
        val calendar = Calendar.getInstance()
        val grouped = sales.groupBy { it.technicianId.ifBlank { "sin_asignar" } }

        return grouped.map { (techId, techSales) ->
            val monthlyInv = DoubleArray(12)
            val monthlyRet = DoubleArray(12)
            for (sale in techSales) {
                calendar.timeInMillis = if (sale.createdAt > 0L) sale.createdAt else System.currentTimeMillis()
                val monthIdx = calendar.get(Calendar.MONTH).coerceIn(0, 11)
                monthlyInv[monthIdx] += sale.effectiveCostCop.toDouble()
                monthlyRet[monthIdx] += sale.effectiveRevenueCop.toDouble()
            }
            val soldUnits = techSales.sumOf { it.totalUnitsSold }
            val resolvedName = techniciansById[techId]?.displayName?.takeIf { it.isNotBlank() }
                ?: techSales.firstNotNullOfOrNull { it.technicianName.takeIf(String::isNotBlank) }
                ?: "Técnico"

            TechnicianSalesSummary(
                technicianId = techId,
                technicianName = resolvedName,
                monthlyInvestmentCop = monthlyInv.toList(),
                monthlyReturnCop = monthlyRet.toList(),
                totalInvestmentCop = monthlyInv.sum(),
                totalReturnCop = monthlyRet.sum(),
                unitsAcquired = soldUnits,
                unitsSold = soldUnits
            )
        }.sortedByDescending { it.totalReturnCop }
    }

    companion object {
        private const val OFFLINE_FALLBACK_TIMEOUT_MS = 2_500L
        private val SPANISH_MONTHS = listOf(
            "Ene", "Feb", "Mar", "Abr", "May", "Jun",
            "Jul", "Ago", "Sep", "Oct", "Nov", "Dic"
        )
    }
}

data class SalesUiState(
    val isLoading: Boolean = true,
    val currentRole: UserRole = UserRole.TECHNICIAN,
    val hasSales: Boolean = false,
    val soldEquipmentCount: Int = 0,
    val monthlyAverageSales: Money = Money.ZERO,
    val monthlyAverageInvestment: Money = Money.ZERO,
    val monthlyAverageReturn: Money = Money.ZERO,
    val annualMonthlyData: List<MonthlyRoiPoint> = emptyList(),
    val acquiredProductsCount: Int = 0,
    val soldProductsCount: Int = 0,
    val technicianSummaries: List<TechnicianSalesSummary> = emptyList(),
    val recentSoldItems: List<SoldItem> = emptyList(),
    val errorMessage: String? = null
)
