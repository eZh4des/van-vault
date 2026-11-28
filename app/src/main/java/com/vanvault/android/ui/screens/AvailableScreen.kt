package com.vanvault.android.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vanvault.android.domain.model.Product
import com.vanvault.android.domain.model.StockStatus
import com.vanvault.android.ui.components.M3TopBarWithBack
import com.vanvault.android.ui.components.OfflineBanner
import com.vanvault.android.ui.components.SkeletonProductList
import com.vanvault.android.ui.i18n.AppStrings
import com.vanvault.android.ui.i18n.LocalAppStrings
import com.vanvault.android.ui.theme.Dimens
import com.vanvault.android.ui.theme.onSuccessContainerColor
import com.vanvault.android.ui.theme.successColor
import com.vanvault.android.ui.theme.successContainerColor
import com.vanvault.android.ui.util.A11y.merged
import com.vanvault.android.ui.util.rememberIsOnline
import com.vanvault.android.ui.viewmodel.InventoryViewModel

/**
 * AvailableScreen — productos disponibles (status = AVAILABLE).
 *
 * Diseño basado en `screen-available.svg`:
 *  - TopBar con back
 *  - Banner de modo sin conexión ([OfflineBanner] — Ítem 12)
 *  - Chip "Activos" con roles semánticos M3 e i18n reactivo
 *  - Lista filtrada de productos con status AVAILABLE y tarjetas con [FlowRow] (Ítem 18)
 *
 * Reutiliza el InventoryViewModel existente (DRY).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AvailableScreen(
    onBackClick: () -> Unit,
    viewModel: InventoryViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val isOnline by rememberIsOnline()

    val availableProducts = remember(state.allProducts) {
        state.allProducts.filter { it.stockStatus == StockStatus.AVAILABLE }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            M3TopBarWithBack(
                title = strings.availableTitle,
                onBackClick = onBackClick
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // === Lista ===
            if (state.isLoading) {
                // T12: skeleton de lista de productos (Item 11)
                SkeletonProductList(
                    modifier = Modifier.padding(Dimens.HorizontalPadding),
                    itemCount = 4
                )
            } else if (availableProducts.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(Dimens.HorizontalPadding),
                    verticalArrangement = Arrangement.spacedBy(Dimens.SectionGap),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    OfflineBanner(
                        isOnline = isOnline,
                        onRetry = viewModel::onRefresh
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = Dimens.ItemGap,
                                vertical = Dimens.SectionGap
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(Dimens.LogoSize)
                        )
                        Spacer(Modifier.height(Dimens.FieldGap))
                        Text(
                            text = strings.noAvailableProductsTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(Dimens.MicroGap))
                        Text(
                            text = strings.noAvailableProductsDesc,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = Dimens.HorizontalPadding,
                        vertical = Dimens.ItemGap
                    ),
                    verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                ) {
                    item(key = "offline_banner") {
                        OfflineBanner(
                            isOnline = isOnline,
                            modifier = Modifier.padding(bottom = Dimens.MicroGap),
                            onRetry = viewModel::onRefresh
                        )
                    }

                    // T11: el chip "Activos" va dentro del LazyColumn para que
                    // también scrollee al 200% de fuente (WCAG 1.4.10)
                    item(key = "activos_chip") {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = Dimens.MicroGap),
                            horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                            verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                        ) {
                            Surface(
                                modifier = Modifier.merged(
                                    description = "${strings.activeLabel}: ${availableProducts.size}",
                                    role = null
                                ),
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(
                                        horizontal = Dimens.HorizontalPadding,
                                        vertical = Dimens.ItemGap
                                    ),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(Dimens.MicroGap))
                                    Text(
                                        text = strings.activeLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Spacer(Modifier.width(Dimens.ItemGap))
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary
                                    ) {
                                        Text(
                                            text = "${availableProducts.size}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(
                                                horizontal = Dimens.ItemGap,
                                                vertical = Dimens.MicroGap
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }

                    items(availableProducts, key = { it.id }) { product ->
                        AvailableItemCard(
                            product = product,
                            strings = strings
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AvailableItemCard(
    product: Product,
    strings: AppStrings
) {
    val quantityText = "${product.quantity} ${strings.unitsSuffix}"
    val priceText = product.unitPrice.toDisplayString()

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .merged(
                description = "${product.name}, SKU ${product.modelOrBarcode}, ${strings.statusAvailable}, $quantityText, ${strings.unitPriceLabel} $priceText",
                state = strings.statusAvailable,
                role = null
            ),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.successContainerColor,
                    modifier = Modifier.size(Dimens.AvatarMedium)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Inventory2,
                            contentDescription = null,
                            tint = MaterialTheme.onSuccessContainerColor,
                            modifier = Modifier.size(Dimens.IconSize)
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                ) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "SKU: ${product.modelOrBarcode}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.successColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${strings.statusAvailable} · $quantityText",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.successColor
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = priceText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = strings.unitPriceLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
