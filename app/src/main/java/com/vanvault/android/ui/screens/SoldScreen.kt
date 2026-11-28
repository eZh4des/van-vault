package com.vanvault.android.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vanvault.android.domain.model.Money
import com.vanvault.android.domain.model.SoldItem
import com.vanvault.android.ui.components.EmptyState
import com.vanvault.android.ui.components.M3TopBarWithBack
import com.vanvault.android.ui.components.OfflineBanner
import com.vanvault.android.ui.components.SkeletonSoldItem
import com.vanvault.android.ui.i18n.EnglishStrings
import com.vanvault.android.ui.i18n.LocalAppStrings
import com.vanvault.android.ui.theme.Dimens
import com.vanvault.android.ui.theme.successColor
import com.vanvault.android.ui.util.A11y.merged
import com.vanvault.android.ui.util.rememberIsOnline
import com.vanvault.android.ui.viewmodel.SoldViewModel

/**
 * SoldScreen — historial de productos vendidos.
 *
 * Cumple auditoría WCAG 2.2 AA & Material 3:
 *  - Item 02: retícula 8dp con tokens [Dimens] y zonas seguras vía [Scaffold].
 *  - Item 03/04: tipografía y roles semánticos M3 sin valores hardcodeados.
 *  - Item 11/12: [SkeletonSoldItem], [OfflineBanner] y [EmptyState] con acción clara.
 *  - Item 17/18/19: semántica agrupada TalkBack, reflow al 200% y métricas con ícono + texto.
 */
@Composable
fun SoldScreen(
    onBackClick: () -> Unit,
    viewModel: SoldViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val isEnglish = strings == EnglishStrings
    val isOnline by rememberIsOnline()
    val isLargeFont = LocalDensity.current.fontScale >= 1.5f

    val bannerOverline = strings.soldEquipment.uppercase()
    val bannerHeading = if (isEnglish) "Recent sales history" else "Historial reciente"
    val totalSoldLabel = if (isEnglish) "Total sold" else "Total vendido"
    val revenueLabel = if (isEnglish) "Revenue" else "Ingresos"
    val emptyDescription = if (isEnglish) {
        "When you record a sale, the history and total amount will appear here."
    } else {
        "Cuando registres una venta aparecerá aquí el historial con su total."
    }
    val emptyAction = if (isEnglish) "Go to ${strings.inventoryTitle.lowercase()}" else "Ir al inventario"
    val eachSuffix = if (isEnglish) "ea." else "c/u"

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            M3TopBarWithBack(
                title = strings.soldLabel,
                onBackClick = onBackClick
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            OfflineBanner(
                isOnline = isOnline,
                modifier = Modifier.padding(
                    horizontal = Dimens.HorizontalPadding,
                    vertical = Dimens.ItemGap
                ),
                onRetry = viewModel::loadSold
            )

            if (state.isLoading) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(Dimens.HorizontalPadding),
                    verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                ) {
                    repeat(4) { SkeletonSoldItem() }
                }
            } else if (state.items.isEmpty()) {
                EmptyState(
                    icon = Icons.Filled.ShoppingCart,
                    title = strings.noSalesData,
                    description = emptyDescription,
                    actionLabel = emptyAction,
                    onAction = onBackClick,
                    scrollable = true
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = Dimens.HorizontalPadding,
                        vertical = Dimens.ItemGap
                    ),
                    verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                ) {
                    item(key = "sold_banner") {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = Dimens.ItemGap)
                                .merged(description = "$bannerOverline, $bannerHeading", role = null),
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(Dimens.CardPadding),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(Dimens.MinTouchTarget)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.ReceiptLong,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(Dimens.IconSize)
                                        )
                                    }
                                }
                                Spacer(Modifier.width(Dimens.HorizontalPadding))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = bannerOverline,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Spacer(Modifier.height(Dimens.MicroGap))
                                    Text(
                                        text = bannerHeading,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }

                    item(key = "sold_summary") {
                        val totalRevenueDisplay = Money
                            .fromDouble(state.totalRevenue / 100.0)
                            .toDisplayString()

                        if (isLargeFont) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = Dimens.ItemGap),
                                verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                            ) {
                                SummaryChip(
                                    label = totalSoldLabel,
                                    value = "${state.totalSold} ${strings.unitsSuffix}",
                                    icon = Icons.Filled.Inventory2,
                                    accentColor = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                SummaryChip(
                                    label = revenueLabel,
                                    value = totalRevenueDisplay,
                                    icon = Icons.Filled.Payments,
                                    accentColor = MaterialTheme.successColor,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Max)
                                    .padding(bottom = Dimens.ItemGap),
                                horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
                            ) {
                                SummaryChip(
                                    label = totalSoldLabel,
                                    value = "${state.totalSold} ${strings.unitsSuffix}",
                                    icon = Icons.Filled.Inventory2,
                                    accentColor = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                                SummaryChip(
                                    label = revenueLabel,
                                    value = totalRevenueDisplay,
                                    icon = Icons.Filled.Payments,
                                    accentColor = MaterialTheme.successColor,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            }
                        }
                    }

                    items(state.items, key = { it.id }) { item ->
                        SoldItemCard(item = item, eachSuffix = eachSuffix)
                    }

                    item(key = "sold_bottom_spacer") {
                        Spacer(Modifier.height(Dimens.SectionGap))
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryChip(
    label: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.merged(description = "$label: $value", role = null),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(Dimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SoldItemCard(
    item: SoldItem,
    eachSuffix: String
) {
    val talkBackDesc = "${item.productName}, ${item.quantitySold}, " +
        "${item.total.toDisplayString()}, ${item.buyerLabel}, ${item.soldAtLabel}"

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .merged(description = talkBackDesc, role = null),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardPadding),
            horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap),
            verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
        ) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(Dimens.MinTouchTarget)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "${item.quantitySold}×",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(min = 140.dp),
                verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
            ) {
                Text(
                    text = item.productName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "SKU: ${item.modelOrBarcode}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${item.buyerLabel} · ${item.soldAtLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
            ) {
                Text(
                    text = item.total.toDisplayString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${item.unitPrice.toDisplayString()} $eachSuffix",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
