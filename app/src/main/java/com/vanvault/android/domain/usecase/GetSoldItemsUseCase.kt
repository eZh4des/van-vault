package com.vanvault.android.domain.usecase

import com.vanvault.android.domain.model.SoldItem
import com.vanvault.android.domain.repository.SalesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class GetSoldItemsUseCase @Inject constructor(
    private val salesRepository: SalesRepository
) {
    operator fun invoke(): Flow<List<SoldItem>> =
        salesRepository.observeSales().map { records ->
            records.flatMap { it.toSoldItems() }
        }
}

class GetSoldItemsOnceUseCase @Inject constructor(
    private val salesRepository: SalesRepository
) {
    suspend operator fun invoke(): List<SoldItem> =
        salesRepository.getSalesOnce().flatMap { it.toSoldItems() }
}
