package com.vanvault.android.di

import com.vanvault.android.data.navigation.HybridRouteProvider
import com.vanvault.android.data.navigation.NominatimAddressGeocoder
import com.vanvault.android.domain.navigation.AddressGeocoder
import com.vanvault.android.domain.navigation.RouteProvider
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Módulo Hilt que vincula las estrategias de enrutamiento y geocodificación
 * OpenStreetMap ($0 costo) con sus contratos de dominio.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class NavigationModule {

    @Binds
    @Singleton
    abstract fun bindRouteProvider(impl: HybridRouteProvider): RouteProvider

    @Binds
    @Singleton
    abstract fun bindAddressGeocoder(impl: NominatimAddressGeocoder): AddressGeocoder
}
