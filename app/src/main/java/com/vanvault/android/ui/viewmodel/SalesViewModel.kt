package com.vanvault.android.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vanvault.android.domain.model.Money
import com.vanvault.android.domain.model.MonthlyRoiPoint
import com.vanvault.android.domain.model.SoldItem
import com.vanvault.android.domain.model.TechnicianSalesSummary
import com.vanvault.android.domain.model.UserProfile
import com.vanvault.android.domain.model.UserRole
import com.vanvault.android.domain.repository.UserRepository
import com.vanvault.android.domain.usecase.GetRoiMetricsUseCase
import com.vanvault.android.domain.usecase.GetSoldItemsUseCase
import com.vanvault.android.domain.usecase.ObserveUserProfileUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import kotlin.math.round

/**
 * ViewModel unificado para la pestaña Ventas y Analítica ([com.vanvault.android.ui.screens.SalesScreen]).
 *
 * Adapta los indicadores según el rol del usuario autenticado:
 *  - [UserRole.TECHNICIAN]: 4 KPIs en retícula 2×2, gráfica anual de inversión vs retorno
 *    y comparativa de productos adquiridos vs vendidos.
 *  - [UserRole.ADMIN]: resumen global y una tarjeta con gráfica dedicada de inversión vs retorno
 *    por cada técnico contratado de la empresa (leídos en tiempo real desde Firebase RTDB con
 *    respaldo demo solo si no existen técnicos registrados).
 */
@HiltViewModel
class SalesViewModel @Inject constructor(
    private val observeUserProfile: ObserveUserProfileUseCase,
    private val getRoiMetrics: GetRoiMetricsUseCase,
    private val getSoldItems: GetSoldItemsUseCase,
    private val userRepository: UserRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SalesUiState())
    val uiState: StateFlow<SalesUiState> = _uiState.asStateFlow()

    @Volatile
    private var latestRealTechnicians: List<UserProfile> = emptyList()

    init {
        observeRole()
        observeTechnicians()
        refresh()
    }

    private fun observeRole() {
        viewModelScope.launch {
            observeUserProfile()
                .catch { /* Mantiene el rol actual si no hay perfil remoto disponible */ }
                .collect { profile ->
                    val resolvedRole = profile?.role ?: UserRole.TECHNICIAN
                    _uiState.update { state ->
                        if (state.currentRole == resolvedRole) state
                        else state.copy(currentRole = resolvedRole)
                    }
                }
        }
    }

    private fun observeTechnicians() {
        viewModelScope.launch {
            userRepository.observeAllUsers()
                .catch { emit(emptyList()) }
                .collect { users ->
                    val technicians = users
                        .filter { it.role == UserRole.TECHNICIAN }
                        .sortedWith(compareBy<UserProfile> { it.displayName.lowercase() }.thenBy { it.uid })
                    latestRealTechnicians = technicians
                    val summaries = buildTechnicianSummaries(technicians)
                    _uiState.update { state ->
                        state.copy(technicianSummaries = summaries)
                    }
                }
        }
    }

    fun refresh() {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                val roiMetrics = getRoiMetrics()
                val soldItems = getSoldItems()
                    .catch { emit(emptyList()) }
                    .first()
                val monthsCount = roiMetrics.monthlyData.size.coerceAtLeast(1)

                val avgSalesCop = (roiMetrics.totalRevenue.cents / 100.0) / monthsCount
                val avgInvestmentCop = (roiMetrics.totalCost.cents / 100.0) / monthsCount
                val avgReturnCop = (roiMetrics.netProfit.cents / 100.0) / monthsCount

                val recentSoldUnits = soldItems.sumOf { it.quantitySold }
                val annualSoldUnits = (recentSoldUnits * 12).coerceAtLeast(recentSoldUnits)
                val annualAcquiredUnits = (annualSoldUnits * 1.28).toInt().coerceAtLeast(annualSoldUnits)

                val realTechnicians = latestRealTechnicians.ifEmpty {
                    withTimeoutOrNull(TECHNICIANS_LOAD_TIMEOUT_MS) {
                        userRepository.observeAllUsers()
                            .catch { emit(emptyList()) }
                            .firstOrNull()
                    }.orEmpty()
                        .filter { it.role == UserRole.TECHNICIAN }
                        .sortedWith(compareBy<UserProfile> { it.displayName.lowercase() }.thenBy { it.uid })
                }
                if (realTechnicians.isNotEmpty()) {
                    latestRealTechnicians = realTechnicians
                }

                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        soldEquipmentCount = annualSoldUnits,
                        monthlyAverageSales = Money.fromDouble(avgSalesCop),
                        monthlyAverageInvestment = Money.fromDouble(avgInvestmentCop),
                        monthlyAverageReturn = Money.fromDouble(avgReturnCop),
                        annualMonthlyData = roiMetrics.monthlyData,
                        acquiredProductsCount = annualAcquiredUnits,
                        soldProductsCount = annualSoldUnits,
                        technicianSummaries = buildTechnicianSummaries(realTechnicians),
                        recentSoldItems = soldItems,
                        errorMessage = null
                    )
                }
            } catch (e: Exception) {
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        errorMessage = e.localizedMessage ?: "Error"
                    )
                }
            }
        }
    }

    /**
     * Construye resúmenes de inversión vs retorno usando los técnicos reales registrados
     * en Firebase RTDB (con series analíticas deterministas por técnico hasta disponer
     * del nodo `sales/`), recurriendo a los 4 técnicos demo solo si RTDB no tiene técnicos.
     */
    private fun buildTechnicianSummaries(
        realTechnicians: List<UserProfile>
    ): List<TechnicianSalesSummary> {
        val demoTemplates = buildDemoTechnicianSummaries()
        if (realTechnicians.isEmpty()) {
            return demoTemplates
        }

        return realTechnicians.mapIndexed { index, tech ->
            val template = demoTemplates[index % demoTemplates.size]
            val scaleFactor = if (index < demoTemplates.size) {
                1.0
            } else {
                val hashBucket = ((tech.uid.hashCode().toLong() and 0x7FFFFFFFL) % 41L)
                0.78 + (hashBucket * 0.01)
            }
            val monthlyInv = template.monthlyInvestmentCop.map { value ->
                round((value * scaleFactor) / 10_000.0) * 10_000.0
            }
            val monthlyRet = template.monthlyReturnCop.map { value ->
                round((value * scaleFactor) / 10_000.0) * 10_000.0
            }
            val unitsAcquired = (template.unitsAcquired * scaleFactor).toInt().coerceAtLeast(10)
            val unitsSold = (template.unitsSold * scaleFactor).toInt().coerceIn(5, unitsAcquired)
            val resolvedName = tech.displayName.trim().ifBlank {
                tech.email.substringBefore("@").ifBlank { tech.uid }
            }

            TechnicianSalesSummary(
                technicianId = tech.uid,
                technicianName = resolvedName,
                monthlyInvestmentCop = monthlyInv,
                monthlyReturnCop = monthlyRet,
                totalInvestmentCop = monthlyInv.sum(),
                totalReturnCop = monthlyRet.sum(),
                unitsAcquired = unitsAcquired,
                unitsSold = unitsSold
            )
        }
    }

    /**
     * Series anuales de respaldo demo (solo cuando Firebase RTDB tiene cero técnicos).
     */
    private fun buildDemoTechnicianSummaries(): List<TechnicianSalesSummary> {
        val tech1Inv = listOf(
            980_000.0, 1_050_000.0, 1_120_000.0, 1_040_000.0, 1_180_000.0, 1_240_000.0,
            1_290_000.0, 1_210_000.0, 1_310_000.0, 1_350_000.0, 1_410_000.0, 1_460_000.0
        )
        val tech1Ret = listOf(
            1_420_000.0, 1_540_000.0, 1_650_000.0, 1_510_000.0, 1_760_000.0, 1_850_000.0,
            1_940_000.0, 1_820_000.0, 1_980_000.0, 2_050_000.0, 2_120_000.0, 2_210_000.0
        )

        val tech2Inv = listOf(
            820_000.0, 860_000.0, 910_000.0, 880_000.0, 950_000.0, 990_000.0,
            1_020_000.0, 970_000.0, 1_050_000.0, 1_080_000.0, 1_120_000.0, 1_150_000.0
        )
        val tech2Ret = listOf(
            1_140_000.0, 1_210_000.0, 1_290_000.0, 1_240_000.0, 1_360_000.0, 1_420_000.0,
            1_480_000.0, 1_390_000.0, 1_510_000.0, 1_560_000.0, 1_620_000.0, 1_680_000.0
        )

        val tech3Inv = listOf(
            640_000.0, 680_000.0, 710_000.0, 690_000.0, 750_000.0, 780_000.0,
            810_000.0, 770_000.0, 830_000.0, 850_000.0, 890_000.0, 920_000.0
        )
        val tech3Ret = listOf(
            850_000.0, 910_000.0, 960_000.0, 920_000.0, 1_010_000.0, 1_060_000.0,
            1_120_000.0, 1_050_000.0, 1_150_000.0, 1_180_000.0, 1_230_000.0, 1_290_000.0
        )

        val tech4Inv = listOf(
            480_000.0, 510_000.0, 540_000.0, 520_000.0, 560_000.0, 590_000.0,
            610_000.0, 580_000.0, 630_000.0, 660_000.0, 690_000.0, 720_000.0
        )
        val tech4Ret = listOf(
            620_000.0, 670_000.0, 710_000.0, 680_000.0, 750_000.0, 790_000.0,
            820_000.0, 780_000.0, 850_000.0, 890_000.0, 940_000.0, 980_000.0
        )

        return listOf(
            TechnicianSalesSummary(
                technicianId = "tech_1",
                technicianName = "Mateo Vargas",
                monthlyInvestmentCop = tech1Inv,
                monthlyReturnCop = tech1Ret,
                totalInvestmentCop = tech1Inv.sum(),
                totalReturnCop = tech1Ret.sum(),
                unitsAcquired = 98,
                unitsSold = 84
            ),
            TechnicianSalesSummary(
                technicianId = "tech_2",
                technicianName = "Sofía Mendoza",
                monthlyInvestmentCop = tech2Inv,
                monthlyReturnCop = tech2Ret,
                totalInvestmentCop = tech2Inv.sum(),
                totalReturnCop = tech2Ret.sum(),
                unitsAcquired = 82,
                unitsSold = 69
            ),
            TechnicianSalesSummary(
                technicianId = "tech_3",
                technicianName = "Julián Herrera",
                monthlyInvestmentCop = tech3Inv,
                monthlyReturnCop = tech3Ret,
                totalInvestmentCop = tech3Inv.sum(),
                totalReturnCop = tech3Ret.sum(),
                unitsAcquired = 64,
                unitsSold = 51
            ),
            TechnicianSalesSummary(
                technicianId = "tech_4",
                technicianName = "Valentina Rojas",
                monthlyInvestmentCop = tech4Inv,
                monthlyReturnCop = tech4Ret,
                totalInvestmentCop = tech4Inv.sum(),
                totalReturnCop = tech4Ret.sum(),
                unitsAcquired = 48,
                unitsSold = 37
            )
        )
    }

    companion object {
        private const val TECHNICIANS_LOAD_TIMEOUT_MS = 2_000L
    }
}

data class SalesUiState(
    val isLoading: Boolean = true,
    val currentRole: UserRole = UserRole.TECHNICIAN,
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
