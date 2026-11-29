package com.vanvault.android.domain.usecase

import com.vanvault.android.domain.model.Money
import com.vanvault.android.domain.model.MonthlyRoiPoint
import com.vanvault.android.domain.model.RoiMetrics
import com.vanvault.android.domain.repository.SalesRepository
import java.util.Calendar
import javax.inject.Inject

/**
 * Calcula métricas reales de ROI a partir de las ventas persistidas en `/sales`.
 * Devuelve `null` si aún no se ha registrado ninguna venta desde la app.
 */
class GetRoiMetricsUseCase @Inject constructor(
    private val salesRepository: SalesRepository
) {
    suspend operator fun invoke(): RoiMetrics? {
        val sales = salesRepository.getSalesOnce()
        if (sales.isEmpty()) return null

        val monthLabels = listOf(
            "Ene", "Feb", "Mar", "Abr", "May", "Jun",
            "Jul", "Ago", "Sep", "Oct", "Nov", "Dic"
        )
        val revenueByMonth = DoubleArray(12)
        val costByMonth = DoubleArray(12)
        val calendar = Calendar.getInstance()

        for (sale in sales) {
            if (sale.createdAt > 0L) {
                calendar.timeInMillis = sale.createdAt
            } else {
                calendar.timeInMillis = System.currentTimeMillis()
            }
            val monthIdx = calendar.get(Calendar.MONTH).coerceIn(0, 11)
            revenueByMonth[monthIdx] += sale.effectiveRevenueCop.toDouble()
            costByMonth[monthIdx] += sale.effectiveCostCop.toDouble()
        }

        val monthlyData = monthLabels.mapIndexed { index, label ->
            val rev = revenueByMonth[index]
            val cost = costByMonth[index]
            MonthlyRoiPoint(
                monthLabel = label,
                revenue = Money.fromDouble(rev),
                cost = Money.fromDouble(cost),
                profit = Money.fromDouble(rev - cost)
            )
        }

        val totalRevenue = revenueByMonth.sum()
        val totalCost = costByMonth.sum()
        val netProfit = totalRevenue - totalCost
        val roiPercent = if (totalCost > 0.0) {
            ((netProfit / totalCost) * 100.0).toFloat()
        } else if (totalRevenue > 0.0) {
            100f
        } else {
            0f
        }

        val totalUnitsSold = sales.sumOf { it.totalUnitsSold }

        return RoiMetrics(
            totalRevenue = Money.fromDouble(totalRevenue),
            totalCost = Money.fromDouble(totalCost),
            netProfit = Money.fromDouble(netProfit),
            roiPercent = roiPercent,
            bestSellingProduct = null,
            monthlyData = monthlyData,
            inventoryTurnover = totalUnitsSold.toFloat()
        )
    }
}
