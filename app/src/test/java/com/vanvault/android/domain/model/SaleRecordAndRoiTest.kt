package com.vanvault.android.domain.model

import com.vanvault.android.domain.repository.SalesRepository
import com.vanvault.android.domain.usecase.GetRoiMetricsUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SaleRecordAndRoiTest {

    private class FakeSalesRepository(
        private val records: List<SaleRecord>
    ) : SalesRepository {
        override fun observeSales(): Flow<List<SaleRecord>> = flowOf(records)
        override suspend fun getSalesOnce(): List<SaleRecord> = records
        override suspend fun recordSale(sale: SaleRecord): Result<String> = Result.success("sale_1")
    }

    @Test
    fun `GetRoiMetricsUseCase returns null when there are no recorded sales`() = runBlocking {
        val useCase = GetRoiMetricsUseCase(FakeSalesRepository(emptyList()))
        assertNull(useCase())
    }

    @Test
    fun `GetRoiMetricsUseCase aggregates real sales revenue cost and profit`() = runBlocking {
        val sale = SaleRecord(
            id = "sale-001",
            saleType = SaleType.QUOTATION_INSTALLATION,
            technicianId = "tech-1",
            technicianName = "Carlos",
            clientName = "Laura",
            items = listOf(
                SaleLineItem(
                    productId = "cam-1",
                    productName = "CAMARA 2MP",
                    modelOrBarcode = "DS-2CE16D0T",
                    quantity = 4,
                    unitPriceCop = 100_000L,
                    costPriceCop = 70_000L
                )
            ),
            laborCostCop = 150_000L,
            totalRevenueCop = 550_000L,
            totalCostCop = 280_000L,
            createdAt = 1_760_000_000_000L
        )

        val metrics = GetRoiMetricsUseCase(FakeSalesRepository(listOf(sale)))()!!
        assertEquals(Money.ofCop(550_000L), metrics.totalRevenue)
        assertEquals(Money.ofCop(280_000L), metrics.totalCost)
        assertEquals(Money.ofCop(270_000L), metrics.netProfit)
        assertEquals(4f, metrics.inventoryTurnover, 0.01f)
    }

    @Test
    fun `SaleRecord toSoldItems maps line items accurately`() {
        val sale = SaleRecord(
            id = "sale-002",
            clientName = "Andres",
            items = listOf(
                SaleLineItem(
                    productId = "hdd-1",
                    productName = "Disco Western Digital Purple 2TB",
                    modelOrBarcode = "WD20PURZ",
                    quantity = 2,
                    unitPriceCop = 320_000L
                )
            ),
            createdAt = 1_760_000_000_000L
        )

        val sold = sale.toSoldItems()
        assertEquals(1, sold.size)
        assertEquals(2, sold[0].quantitySold)
        assertEquals(Money.ofCop(640_000L), sold[0].total)
        assertEquals("Andres", sold[0].buyerLabel)
    }
}
