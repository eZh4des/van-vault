package com.vanvault.android.di

import com.vanvault.android.data.repository.ProductRepositoryImpl
import com.vanvault.android.data.repository.SalesRepositoryImpl
import com.vanvault.android.data.repository.ServiceRepositoryImpl
import com.vanvault.android.data.repository.UserRepositoryImpl
import com.vanvault.android.domain.repository.ProductRepository
import com.vanvault.android.domain.repository.SalesRepository
import com.vanvault.android.domain.repository.ServiceRepository
import com.vanvault.android.domain.repository.UserRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Vincula las implementaciones de repositorios a sus contratos de dominio.
 *
 * `@Binds` es más eficiente que `@Provides` cuando solo se delega al
 * constructor (Hilt genera código sin lógica adicional).
 *
 * Pragmatic tip: "Code to an interface" — el dominio depende solo de
 * [ProductRepository] (interfaz), no de la implementación concreta.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindProductRepository(impl: ProductRepositoryImpl): ProductRepository

    @Binds
    @Singleton
    abstract fun bindUserRepository(impl: UserRepositoryImpl): UserRepository

    @Binds
    @Singleton
    abstract fun bindServiceRepository(impl: ServiceRepositoryImpl): ServiceRepository

    @Binds
    @Singleton
    abstract fun bindSalesRepository(impl: SalesRepositoryImpl): SalesRepository
}