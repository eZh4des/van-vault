package com.vanvault.android.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vanvault.android.domain.model.MonthlyRoiPoint
import com.vanvault.android.ui.components.EmptyState
import com.vanvault.android.ui.components.M3TopBarWithBack
import com.vanvault.android.ui.components.OfflineBanner
import com.vanvault.android.ui.components.SkeletonMetricCard
import com.vanvault.android.ui.i18n.EnglishStrings
import com.vanvault.android.ui.i18n.LocalAppStrings
import com.vanvault.android.ui.theme.Dimens
import com.vanvault.android.ui.theme.successColor
import com.vanvault.android.ui.theme.warningColor
import com.vanvault.android.ui.util.A11y.merged
import com.vanvault.android.ui.util.rememberIsOnline
import com.vanvault.android.ui.viewmodel.RoiViewModel

/**
 * RoiScreen — análisis financiero del inventario.
 *
 * Cumple auditoría WCAG 2.2 AA & Material 3:
 *  - Item 02: retícula 8dp con tokens [Dimens] y zonas seguras vía [Scaffold].
 *  - Item 03/04: tipografía M3 y roles semánticos sin hex hardcodeados.
 *  - Item 11/12: [SkeletonMetricCard] durante carga y [OfflineBanner] con reintento.
 *  - Item 17/18/19: TalkBack descriptivo, reflow al 200%, íconos semánticos junto a colores.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoiScreen(
    onBackClick: () -> Unit,
    viewModel: RoiViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val isEnglish = strings == EnglishStrings
    val isOnline by rememberIsOnline()
    val isLargeFont = LocalDensity.current.fontScale >= 1.5f
    val scrollState = rememberScrollState()

    val screenTitle = if (isEnglish) "ROI & metrics" else "ROI y métricas"
    val revenueLabel = if (isEnglish) "Revenue" else "Ingresos"
    val costsLabel = if (isEnglish) "Costs" else "Costos"
    val profitLabel = if (isEnglish) "Net profit" else "Ganancia"
    val annualRoiLabel = if (isEnglish) "Annual ROI" else "ROI anual"
    val chartSubtitle = if (isEnglish) {
        "${strings.returnLabel} vs. ${strings.investmentLabel} — last 12 months"
    } else {
        "${strings.returnLabel} vs. ${strings.investmentLabel} — últimos 12 meses"
    }
    val turnoverTitle = if (isEnglish) "Inventory turnover" else "Rotación de inventario"
    val turnoverSubtitle = if (isEnglish) {
        "Times inventory turns over per year"
    } else {
        "Veces que rota el stock al año"
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            M3TopBarWithBack(
                title = screenTitle,
                onBackClick = onBackClick
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(scrollState)
                .padding(
                    horizontal = Dimens.HorizontalPadding,
                    vertical = Dimens.ItemGap
                )
        ) {
            OfflineBanner(
                isOnline = isOnline,
                modifier = Modifier.padding(bottom = Dimens.ItemGap),
                onRetry = viewModel::loadRoi
            )

            if (state.isLoading) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
                    ) {
                        SkeletonMetricCard(modifier = Modifier.weight(1f))
                        SkeletonMetricCard(modifier = Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
                    ) {
                        SkeletonMetricCard(modifier = Modifier.weight(1f))
                        SkeletonMetricCard(modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(Dimens.ItemGap))
                    SkeletonMetricCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(168.dp)
                    )
                }
            } else if (state.metrics == null) {
                EmptyState(
                    icon = Icons.Filled.ReceiptLong,
                    title = strings.noSalesData,
                    description = if (isEnglish) {
                        "ROI metrics will be calculated automatically once sales are recorded from the app."
                    } else {
                        "Las métricas de ROI se calcularán automáticamente cuando se registren ventas desde la app."
                    },
                    scrollable = false
                )
            } else {
                val metrics = state.metrics!!
                val metricItems = listOf(
                    RoiMetricItem(
                        label = revenueLabel,
                        value = metrics.totalRevenue.toDisplayString(),
                        accent = MaterialTheme.successColor,
                        icon = Icons.Filled.ArrowUpward
                    ),
                    RoiMetricItem(
                        label = costsLabel,
                        value = metrics.totalCost.toDisplayString(),
                        accent = MaterialTheme.colorScheme.secondary,
                        icon = Icons.Filled.ArrowDownward
                    ),
                    RoiMetricItem(
                        label = profitLabel,
                        value = metrics.netProfit.toDisplayString(),
                        accent = MaterialTheme.colorScheme.primary,
                        icon = Icons.Filled.TrendingUp
                    ),
                    RoiMetricItem(
                        label = annualRoiLabel,
                        value = "${"%.1f".format(metrics.roiPercent)}%",
                        accent = MaterialTheme.warningColor,
                        icon = Icons.Filled.Percent
                    )
                )

                // === 4 tarjetas KPI (grid 2×2 con reflow a 1 columna al >= 150%) ===
                if (isLargeFont) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
                    ) {
                        metricItems.forEach { item ->
                            MetricCard(
                                label = item.label,
                                value = item.value,
                                accent = item.accent,
                                icon = item.icon,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
                    ) {
                        metricItems.chunked(2).forEach { rowItems ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Max),
                                horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
                            ) {
                                rowItems.forEach { item ->
                                    MetricCard(
                                        label = item.label,
                                        value = item.value,
                                        accent = item.accent,
                                        icon = item.icon,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(Dimens.SectionGap))

                // === Gráfico mensual ===
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Column(modifier = Modifier.padding(Dimens.CardPadding)) {
                        Text(
                            text = strings.annualInvestmentVsReturn,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(Dimens.MicroGap))
                        Text(
                            text = chartSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(Dimens.FieldGap))
                        SimpleBarChart(
                            data = metrics.monthlyData,
                            revenueLegendLabel = revenueLabel,
                            costLegendLabel = costsLabel,
                            totalRevenueDisplay = metrics.totalRevenue.toDisplayString(),
                            totalCostDisplay = metrics.totalCost.toDisplayString(),
                            isEnglish = isEnglish
                        )
                    }
                }

                Spacer(Modifier.height(Dimens.SectionGap))

                // === Rotación de inventario ===
                val turnoverValue = "%.1fx".format(metrics.inventoryTurnover)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .merged(
                            description = "$turnoverTitle: $turnoverValue. $turnoverSubtitle",
                            role = null
                        ),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(Dimens.CardPadding),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(Dimens.AvatarMedium)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Autorenew,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)) {
                                Text(
                                    text = turnoverTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = turnoverSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Text(
                            text = turnoverValue,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(Modifier.height(Dimens.SectionGap))
            }
        }
    }
}

private data class RoiMetricItem(
    val label: String,
    val value: String,
    val accent: Color,
    val icon: ImageVector
)

@Composable
private fun MetricCard(
    label: String,
    value: String,
    accent: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .heightIn(min = 96.dp)
            .merged(description = "$label: $value", role = null),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(Dimens.CardPadding),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(Dimens.ItemGap))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/**
 * Gráfico de barras simple — Ingresos (success) y Costos (secondary) lado a lado por mes.
 *
 * Cumple auditoría:
 *  - Item 17: descripción accesible completa del gráfico para TalkBack.
 *  - Item 18: anchos flexibles + etiquetas adaptables al 200% de escala de fuente.
 *  - Item 19: leyenda con punto de color + ícono semántico + texto.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SimpleBarChart(
    data: List<MonthlyRoiPoint>,
    revenueLegendLabel: String,
    costLegendLabel: String,
    totalRevenueDisplay: String,
    totalCostDisplay: String,
    isEnglish: Boolean
) {
    if (data.isEmpty()) return

    val revenueColor = MaterialTheme.successColor
    val costColor = MaterialTheme.colorScheme.secondary
    val maxValue = data.maxOf { maxOf(it.revenue.cents, it.cost.cents) }.coerceAtLeast(1L)
    val chartHeight = 148.dp

    val fontScale = LocalDensity.current.fontScale
    val compactLabels = fontScale >= 1.2f
    val alternateLabels = fontScale >= 1.8f

    val chartAccessibilityDesc = if (isEnglish) {
        "Monthly bar chart. Total $revenueLegendLabel: $totalRevenueDisplay. " +
            "Total $costLegendLabel: $totalCostDisplay."
    } else {
        "Gráfico de barras mensual. Total $revenueLegendLabel: $totalRevenueDisplay. " +
            "Total $costLegendLabel: $totalCostDisplay."
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = chartAccessibilityDesc
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight),
            verticalAlignment = Alignment.Bottom
        ) {
            data.forEach { point ->
                val revFraction = (point.revenue.cents.toFloat() / maxValue).coerceIn(0f, 1f)
                val costFraction = (point.cost.cents.toFloat() / maxValue).coerceIn(0f, 1f)

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height((chartHeight * revFraction).coerceAtLeast(4.dp))
                            .clip(MaterialTheme.shapes.extraSmall)
                            .background(revenueColor)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height((chartHeight * costFraction).coerceAtLeast(4.dp))
                            .clip(MaterialTheme.shapes.extraSmall)
                            .background(costColor)
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(Dimens.MicroGap))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            data.forEachIndexed { index, point ->
                val displayLabel = when {
                    alternateLabels && index % 2 != 0 -> ""
                    compactLabels -> point.monthLabel.take(1)
                    else -> point.monthLabel
                }
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = displayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }

    Spacer(Modifier.height(Dimens.CardGap))

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.HorizontalPadding),
        verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
    ) {
        LegendDot(
            color = revenueColor,
            icon = Icons.Filled.ArrowUpward,
            label = revenueLegendLabel
        )
        LegendDot(
            color = costColor,
            icon = Icons.Filled.ArrowDownward,
            label = costLegendLabel
        )
    }
}

/**
 * Leyenda accesible: combina muestra de color + ícono semántico + etiqueta textual (Item 19).
 */
@Composable
private fun LegendDot(
    color: Color,
    icon: ImageVector,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color, CircleShape)
        )
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
