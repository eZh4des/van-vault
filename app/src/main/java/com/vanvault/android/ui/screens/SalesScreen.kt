package com.vanvault.android.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vanvault.android.domain.model.Money
import com.vanvault.android.domain.model.TechnicianSalesSummary
import com.vanvault.android.domain.model.UserProfile
import com.vanvault.android.domain.model.UserRole
import com.vanvault.android.ui.components.AvatarCircle
import com.vanvault.android.ui.components.EmptyState
import com.vanvault.android.ui.components.NavItem
import com.vanvault.android.ui.components.OfflineBanner
import com.vanvault.android.ui.components.SkeletonMetricCard
import com.vanvault.android.ui.components.VanVaultBottomNavBar
import com.vanvault.android.ui.i18n.AppStrings
import com.vanvault.android.ui.i18n.EnglishStrings
import com.vanvault.android.ui.i18n.LocalAppStrings
import com.vanvault.android.ui.theme.Dimens
import com.vanvault.android.ui.theme.onSuccessContainerColor
import com.vanvault.android.ui.theme.successColor
import com.vanvault.android.ui.theme.successContainerColor
import com.vanvault.android.ui.util.A11y.merged
import com.vanvault.android.ui.util.rememberIsOnline
import com.vanvault.android.ui.viewmodel.SalesUiState
import com.vanvault.android.ui.viewmodel.SalesViewModel
import kotlin.math.roundToInt

/**
 * Pantalla unificada de Ventas y Analítica para la pestaña [NavItem.SALES].
 *
 * Adapta el contenido según el rol activo ([SalesUiState.currentRole]):
 *  - [UserRole.TECHNICIAN]: 4 tarjetas KPI agrupadas en retícula 2×2, gráfica anual
 *    de inversión vs retorno y comparativa visual de productos adquiridos vs vendidos.
 *  - [UserRole.ADMIN]: resumen global en 2 tarjetas y una fila con tarjeta + gráfica
 *    dedicada de inversión vs retorno por cada técnico contratado.
 *
 * Cumple auditoría WCAG 2.2 AA & Material 3:
 *  - Item 01/02/03/04: M3 Cards, retícula 8dp ([Dimens]), tipografía M3, colorScheme sin hex.
 *  - Item 11/12: SkeletonMetricCard durante carga, OfflineBanner y EmptyState con reintento.
 *  - Item 15/17/18/19: Touch targets >= 48dp, TalkBack descriptivo, reflow al 200%, íconos + texto.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalesScreen(
    onNavigate: (NavItem) -> Unit,
    onOpenSold: () -> Unit = {},
    onOpenRoi: () -> Unit = {},
    viewModel: SalesViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val isOnline by rememberIsOnline()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = strings.salesTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        bottomBar = {
            VanVaultBottomNavBar(
                currentRoute = NavItem.SALES,
                onNavigate = onNavigate,
                userRole = state.currentRole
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
                onRetry = viewModel::refresh
            )

            when {
                state.isLoading -> {
                    SalesLoadingSkeleton()
                }
                state.errorMessage != null && !state.hasSales -> {
                    EmptyState(
                        icon = Icons.Filled.ErrorOutline,
                        title = strings.loadErrorTitle,
                        description = strings.noSalesData,
                        actionLabel = strings.retry,
                        onAction = viewModel::refresh,
                        scrollable = true
                    )
                }
                !state.hasSales -> {
                    val isEnglish = strings == EnglishStrings
                    EmptyState(
                        icon = Icons.Filled.ReceiptLong,
                        title = strings.noSalesData,
                        description = if (isEnglish) {
                            "No sales have been recorded from the app yet. Completed services and product sales will appear here automatically."
                        } else {
                            "Aún no se ha registrado ninguna venta desde la app. Cuando se completen servicios o ventas de productos, aparecerán aquí automáticamente."
                        },
                        scrollable = true
                    )
                }
                state.currentRole == UserRole.ADMIN -> {
                    AdminSalesContent(
                        state = state,
                        strings = strings,
                        onOpenSold = onOpenSold,
                        onOpenRoi = onOpenRoi
                    )
                }
                else -> {
                    TechnicianSalesContent(
                        state = state,
                        strings = strings,
                        onOpenSold = onOpenSold,
                        onOpenRoi = onOpenRoi
                    )
                }
            }
        }
    }
}

@Composable
private fun SalesLoadingSkeleton() {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = Dimens.HorizontalPadding,
            vertical = Dimens.ItemGap
        ),
        verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
    ) {
        item(key = "sk_row_1") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
            ) {
                SkeletonMetricCard(modifier = Modifier.weight(1f))
                SkeletonMetricCard(modifier = Modifier.weight(1f))
            }
        }
        item(key = "sk_row_2") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
            ) {
                SkeletonMetricCard(modifier = Modifier.weight(1f))
                SkeletonMetricCard(modifier = Modifier.weight(1f))
            }
        }
        item(key = "sk_chart_1") {
            Spacer(Modifier.height(Dimens.ItemGap))
            SkeletonMetricCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(168.dp)
            )
        }
        item(key = "sk_chart_2") {
            SkeletonMetricCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(144.dp)
            )
        }
    }
}

// ============================================================================
// VISTA DE TÉCNICO (4 KPIs en 2×2 + Gráfica Anual + Adquiridos vs Vendidos)
// ============================================================================

@Composable
private fun TechnicianSalesContent(
    state: SalesUiState,
    strings: AppStrings,
    onOpenSold: () -> Unit,
    onOpenRoi: () -> Unit
) {
    val isEnglish = strings == EnglishStrings
    val isLargeFont = LocalDensity.current.fontScale >= 1.5f

    val monthlyInvestmentTitle = if (isEnglish) "Monthly avg. investment" else "Inversión mensual promedio"
    val monthlyReturnTitle = if (isEnglish) "Monthly avg. return" else "Retorno mensual promedio"
    val summarySectionTitle = if (isEnglish) "Performance summary" else "Resumen de rendimiento"

    val statCards = listOf(
        SalesStatCardData(
            label = strings.soldEquipment,
            value = "${state.soldEquipmentCount} ${strings.unitsSuffix}",
            icon = Icons.Filled.Devices,
            iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
            iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
            valueColor = MaterialTheme.colorScheme.onSurface
        ),
        SalesStatCardData(
            label = strings.monthlySalesAvg,
            value = state.monthlyAverageSales.toDisplayString(),
            icon = Icons.Filled.TrendingUp,
            iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
            iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
            valueColor = MaterialTheme.colorScheme.onSurface
        ),
        SalesStatCardData(
            label = monthlyInvestmentTitle,
            value = state.monthlyAverageInvestment.toDisplayString(),
            icon = Icons.Filled.AccountBalanceWallet,
            iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
            valueColor = MaterialTheme.colorScheme.onSurface
        ),
        SalesStatCardData(
            label = monthlyReturnTitle,
            value = state.monthlyAverageReturn.toDisplayString(),
            icon = Icons.Filled.Savings,
            iconContainerColor = MaterialTheme.successContainerColor,
            iconTint = MaterialTheme.onSuccessContainerColor,
            valueColor = MaterialTheme.successColor
        )
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = Dimens.HorizontalPadding,
            vertical = Dimens.ItemGap
        ),
        verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
    ) {
        item(key = "tech_stats_header") {
            Text(
                text = summarySectionTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // 4 Stat Cards agrupadas en retícula 2×2 (reflow a 1 columna al >= 150% de fuente)
        item(key = "tech_stats_grid") {
            GroupedStatCardGrid(
                cards = statCards,
                reflowSingleColumn = isLargeFont
            )
        }

        // Chart Card 1: Gráfica anual — Inversión vs Retorno
        item(key = "tech_annual_chart") {
            Spacer(Modifier.height(Dimens.CardGap))
            AnnualInvestmentVsReturnCard(
                title = strings.annualInvestmentVsReturn,
                monthLabels = localizedMonthLabels(isEnglish, state.annualMonthlyData.map { it.monthLabel }),
                investmentValuesCop = state.annualMonthlyData.map { it.cost.cents / 100.0 },
                returnValuesCop = state.annualMonthlyData.map { it.revenue.cents / 100.0 },
                strings = strings,
                isEnglish = isEnglish
            )
        }

        // Chart Card 2: Productos adquiridos vs vendidos
        item(key = "tech_acquired_vs_sold") {
            Spacer(Modifier.height(Dimens.MicroGap))
            AcquiredVsSoldComparisonCard(
                acquiredCount = state.acquiredProductsCount,
                soldCount = state.soldProductsCount,
                strings = strings,
                isEnglish = isEnglish
            )
        }

        // Accesos rápidos al detalle de ventas y métricas ROI
        item(key = "tech_quick_links") {
            Spacer(Modifier.height(Dimens.CardGap))
            SalesDetailQuickLinks(
                isEnglish = isEnglish,
                onOpenSold = onOpenSold,
                onOpenRoi = onOpenRoi
            )
            Spacer(Modifier.height(Dimens.SectionGap))
        }
    }
}

// ============================================================================
// VISTA DE ADMINISTRADOR (Una tarjeta/gráfica dedicada por técnico contratado)
// ============================================================================

@Composable
private fun AdminSalesContent(
    state: SalesUiState,
    strings: AppStrings,
    onOpenSold: () -> Unit,
    onOpenRoi: () -> Unit
) {
    val isEnglish = strings == EnglishStrings
    val isLargeFont = LocalDensity.current.fontScale >= 1.5f

    val totalTeamInvestment = state.technicianSummaries.sumOf { it.totalInvestmentCop }
    val totalTeamReturn = state.technicianSummaries.sumOf { it.totalReturnCop }

    val teamSummaryCards = listOf(
        SalesStatCardData(
            label = if (isEnglish) "Team total investment" else "Inversión total equipo",
            value = Money.fromDouble(totalTeamInvestment).toDisplayString(),
            icon = Icons.Filled.AccountBalanceWallet,
            iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
            valueColor = MaterialTheme.colorScheme.onSurface
        ),
        SalesStatCardData(
            label = if (isEnglish) "Team total return" else "Retorno total equipo",
            value = Money.fromDouble(totalTeamReturn).toDisplayString(),
            icon = Icons.Filled.Savings,
            iconContainerColor = MaterialTheme.successContainerColor,
            iconTint = MaterialTheme.onSuccessContainerColor,
            valueColor = MaterialTheme.successColor
        )
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = Dimens.HorizontalPadding,
            vertical = Dimens.ItemGap
        ),
        verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
    ) {
        // Resumen consolidado en grupo de 2 tarjetas
        item(key = "admin_team_totals") {
            GroupedStatCardGrid(
                cards = teamSummaryCards,
                reflowSingleColumn = isLargeFont
            )
        }

        // Encabezado de sección por técnico contratado
        item(key = "admin_tech_section_title") {
            Spacer(Modifier.height(Dimens.CardGap))
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)) {
                Text(
                    text = strings.technicianSalesByUserTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = if (isEnglish) {
                        "${state.technicianSummaries.size} contracted technicians — annual investment vs. return"
                    } else {
                        "${state.technicianSummaries.size} técnicos contratados — inversión vs. retorno anual"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (state.technicianSummaries.isEmpty()) {
            item(key = "admin_empty_techs") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = strings.noSalesData,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(Dimens.CardPadding)
                    )
                }
            }
        } else {
            // Una fila/Card individual con gráfica dedicada para CADA técnico contratado
            items(
                items = state.technicianSummaries,
                key = { it.technicianId }
            ) { summary ->
                TechnicianAnalyticsCard(
                    summary = summary,
                    strings = strings,
                    isEnglish = isEnglish,
                    reflowSingleColumn = isLargeFont
                )
            }
        }

        // Botones de acceso al historial completo de ventas y métricas ROI
        item(key = "admin_quick_links") {
            Spacer(Modifier.height(Dimens.CardGap))
            SalesDetailQuickLinks(
                isEnglish = isEnglish,
                onOpenSold = onOpenSold,
                onOpenRoi = onOpenRoi
            )
            Spacer(Modifier.height(Dimens.SectionGap))
        }
    }
}

// ============================================================================
// COMPONENTES DE TARJETAS Y GRÁFICAS (M3 + WCAG 2.2 AA)
// ============================================================================

private data class SalesStatCardData(
    val label: String,
    val value: String,
    val icon: ImageVector,
    val iconContainerColor: Color,
    val iconTint: Color,
    val valueColor: Color
)

@Composable
private fun GroupedStatCardGrid(
    cards: List<SalesStatCardData>,
    reflowSingleColumn: Boolean
) {
    if (reflowSingleColumn) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
        ) {
            cards.forEach { card ->
                SalesStatCard(
                    data = card,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
        ) {
            cards.chunked(2).forEach { rowCards ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
                ) {
                    rowCards.forEach { card ->
                        SalesStatCard(
                            data = card,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                    if (rowCards.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun SalesStatCard(
    data: SalesStatCardData,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .heightIn(min = 104.dp)
            .merged(
                description = "${data.label}: ${data.value}",
                role = null
            ),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(Dimens.CardPadding),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = data.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = Dimens.ItemGap)
                )
                Surface(
                    shape = CircleShape,
                    color = data.iconContainerColor,
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = data.icon,
                            contentDescription = null,
                            tint = data.iconTint,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(Dimens.CardGap))

            Text(
                text = data.value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = data.valueColor
            )
        }
    }
}

/**
 * Gráfica anual de doble barra (Inversión vs Retorno) para 12 meses.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnnualInvestmentVsReturnCard(
    title: String,
    monthLabels: List<String>,
    investmentValuesCop: List<Double>,
    returnValuesCop: List<Double>,
    strings: AppStrings,
    isEnglish: Boolean
) {
    val totalInvestment = Money.fromDouble(investmentValuesCop.sum())
    val totalReturn = Money.fromDouble(returnValuesCop.sum())
    val investmentColor = MaterialTheme.colorScheme.secondary
    val returnColor = MaterialTheme.successColor

    val summaryTalkBack = if (isEnglish) {
        "$title. Annual ${strings.investmentLabel}: ${totalInvestment.toDisplayString()}. " +
            "Annual ${strings.returnLabel}: ${totalReturn.toDisplayString()}."
    } else {
        "$title. ${strings.investmentLabel} anual: ${totalInvestment.toDisplayString()}. " +
            "${strings.returnLabel} anual: ${totalReturn.toDisplayString()}."
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${strings.investmentLabel}: ${totalInvestment.toDisplayString()} · " +
                        "${strings.returnLabel}: ${totalReturn.toDisplayString()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Leyenda independiente del color: ícono semántico + muestra + texto (Item 19)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.HorizontalPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
            ) {
                ChartLegendBadge(
                    color = investmentColor,
                    icon = Icons.Filled.ArrowDownward,
                    label = strings.investmentLabel
                )
                ChartLegendBadge(
                    color = returnColor,
                    icon = Icons.Filled.ArrowUpward,
                    label = strings.returnLabel
                )
            }

            DualBarChartBody(
                monthLabels = monthLabels,
                investmentValues = investmentValuesCop,
                returnValues = returnValuesCop,
                investmentColor = investmentColor,
                returnColor = returnColor,
                chartHeight = 148.dp,
                accessibilityDescription = summaryTalkBack
            )
        }
    }
}

/**
 * Gráfica comparativa horizontal de productos adquiridos vs vendidos.
 * Diseñada con barras horizontales + encabezados FlowRow para escalar al 200% sin recortes.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AcquiredVsSoldComparisonCard(
    acquiredCount: Int,
    soldCount: Int,
    strings: AppStrings,
    isEnglish: Boolean
) {
    val maxUnits = maxOf(acquiredCount, soldCount, 1)
    val acquiredFraction = (acquiredCount.toFloat() / maxUnits).coerceIn(0f, 1f)
    val soldFraction = (soldCount.toFloat() / maxUnits).coerceIn(0f, 1f)
    val sellThroughPercent = if (acquiredCount > 0) {
        ((soldCount.toFloat() / acquiredCount) * 100f).roundToInt().coerceIn(0, 100)
    } else {
        0
    }

    val badgeLabel = if (isEnglish) {
        "$sellThroughPercent% sold"
    } else {
        "$sellThroughPercent% vendido"
    }

    val talkBackDescription = if (isEnglish) {
        "${strings.acquiredVsSoldProducts}. ${strings.acquiredLabel}: $acquiredCount ${strings.unitsSuffix}. " +
            "${strings.soldLabel}: $soldCount ${strings.unitsSuffix}. Sell-through rate: $sellThroughPercent percent."
    } else {
        "${strings.acquiredVsSoldProducts}. ${strings.acquiredLabel}: $acquiredCount ${strings.unitsSuffix}. " +
            "${strings.soldLabel}: $soldCount ${strings.unitsSuffix}. Porcentaje vendido: $sellThroughPercent por ciento."
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .merged(description = talkBackDescription, role = null),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.FieldGap)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
            ) {
                Text(
                    text = strings.acquiredVsSoldProducts,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.successContainerColor
                ) {
                    Row(
                        modifier = Modifier.padding(
                            horizontal = Dimens.ItemGap,
                            vertical = Dimens.MicroGap
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.onSuccessContainerColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.onSuccessContainerColor
                        )
                    }
                }
            }

            ComparisonBarItem(
                icon = Icons.Filled.ShoppingBag,
                label = strings.acquiredLabel,
                valueLabel = "$acquiredCount ${strings.unitsSuffix}",
                progress = acquiredFraction,
                barColor = MaterialTheme.colorScheme.secondary
            )

            ComparisonBarItem(
                icon = Icons.Filled.Sell,
                label = strings.soldLabel,
                valueLabel = "$soldCount ${strings.unitsSuffix}",
                progress = soldFraction,
                barColor = MaterialTheme.successColor
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ComparisonBarItem(
    icon: ImageVector,
    label: String,
    valueLabel: String,
    progress: Float,
    barColor: Color
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = barColor,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceAtLeast(0.04f))
                    .fillMaxHeight()
                    .clip(MaterialTheme.shapes.small)
                    .background(barColor)
            )
        }
    }
}

/**
 * Tarjeta individual de analítica para un técnico contratado en la vista Admin.
 * Incluye avatar, nombre, resumen de inversión/retorno + ROI% con ícono semántico,
 * y gráfica dedicada de inversión vs retorno.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TechnicianAnalyticsCard(
    summary: TechnicianSalesSummary,
    strings: AppStrings,
    isEnglish: Boolean,
    reflowSingleColumn: Boolean
) {
    val investmentMoney = Money.fromDouble(summary.totalInvestmentCop)
    val returnMoney = Money.fromDouble(summary.totalReturnCop)
    val roiPercent = if (summary.totalInvestmentCop > 0.0) {
        ((summary.totalReturnCop - summary.totalInvestmentCop) / summary.totalInvestmentCop) * 100.0
    } else {
        0.0
    }
    val isPositiveRoi = roiPercent >= 0.0
    val roiFormatted = "${if (isPositiveRoi) "+" else ""}${"%.1f".format(roiPercent)}% ROI"
    val initials = UserProfile.computeInitials(summary.technicianName, "")

    val investmentColor = MaterialTheme.colorScheme.secondary
    val returnColor = MaterialTheme.successColor
    val roiBadgeContainer = if (isPositiveRoi) {
        MaterialTheme.successContainerColor
    } else {
        MaterialTheme.colorScheme.errorContainer
    }
    val roiBadgeContent = if (isPositiveRoi) {
        MaterialTheme.onSuccessContainerColor
    } else {
        MaterialTheme.colorScheme.onErrorContainer
    }

    val months = localizedMonthLabels(
        isEnglish = isEnglish,
        fallbackLabels = defaultSpanishMonths().take(summary.monthlyInvestmentCop.size)
    )

    val chartTalkBack = if (isEnglish) {
        "Annual investment versus return chart for ${summary.technicianName}. " +
            "Total ${strings.investmentLabel}: ${investmentMoney.toDisplayString()}. " +
            "Total ${strings.returnLabel}: ${returnMoney.toDisplayString()}. " +
            "Return on investment: $roiFormatted."
    } else {
        "Gráfica anual de inversión contra retorno de ${summary.technicianName}. " +
            "${strings.investmentLabel} total: ${investmentMoney.toDisplayString()}. " +
            "${strings.returnLabel} total: ${returnMoney.toDisplayString()}. " +
            "Retorno sobre inversión: $roiFormatted."
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
        ) {
            // Cabecera del técnico: Avatar + Nombre + Badge de ROI con ícono semántico
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
                ) {
                    AvatarCircle(
                        initials = initials,
                        contentDescription = null,
                        size = Dimens.AvatarMedium,
                        textStyle = MaterialTheme.typography.titleSmall
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)) {
                        Text(
                            text = summary.technicianName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${strings.soldLabel}: ${summary.unitsSold} / " +
                                "${strings.acquiredLabel}: ${summary.unitsAcquired} ${strings.unitsSuffix}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = roiBadgeContainer
                ) {
                    Row(
                        modifier = Modifier.padding(
                            horizontal = Dimens.ItemGap,
                            vertical = Dimens.MicroGap
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                    ) {
                        Icon(
                            imageVector = if (isPositiveRoi) {
                                Icons.Filled.TrendingUp
                            } else {
                                Icons.Filled.TrendingDown
                            },
                            contentDescription = null,
                            tint = roiBadgeContent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = roiFormatted,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = roiBadgeContent
                        )
                    }
                }
            }

            // Mini resumen de 2 columnas: Total Inversión vs Total Retorno
            if (reflowSingleColumn) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                ) {
                    TechnicianMiniMetricTile(
                        label = strings.investmentLabel,
                        value = investmentMoney.toDisplayString(),
                        icon = Icons.Filled.ArrowDownward,
                        accentColor = investmentColor,
                        modifier = Modifier.fillMaxWidth()
                    )
                    TechnicianMiniMetricTile(
                        label = strings.returnLabel,
                        value = returnMoney.toDisplayString(),
                        icon = Icons.Filled.ArrowUpward,
                        accentColor = returnColor,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                ) {
                    TechnicianMiniMetricTile(
                        label = strings.investmentLabel,
                        value = investmentMoney.toDisplayString(),
                        icon = Icons.Filled.ArrowDownward,
                        accentColor = investmentColor,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    TechnicianMiniMetricTile(
                        label = strings.returnLabel,
                        value = returnMoney.toDisplayString(),
                        icon = Icons.Filled.ArrowUpward,
                        accentColor = returnColor,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }

            // Leyenda independiente del color para la gráfica del técnico (Item 19)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.HorizontalPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
            ) {
                ChartLegendBadge(
                    color = investmentColor,
                    icon = Icons.Filled.ArrowDownward,
                    label = strings.investmentLabel
                )
                ChartLegendBadge(
                    color = returnColor,
                    icon = Icons.Filled.ArrowUpward,
                    label = strings.returnLabel
                )
            }

            // Gráfica dedicada de Inversión vs Retorno de este técnico
            DualBarChartBody(
                monthLabels = months,
                investmentValues = summary.monthlyInvestmentCop,
                returnValues = summary.monthlyReturnCop,
                investmentColor = investmentColor,
                returnColor = returnColor,
                chartHeight = 120.dp,
                accessibilityDescription = chartTalkBack
            )
        }
    }
}

@Composable
private fun TechnicianMiniMetricTile(
    label: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.merged(description = "$label: $value", role = null),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(Dimens.CardGap),
            verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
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
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/**
 * Cuerpo reutilizable de gráfica de doble barra (Inversión vs Retorno).
 * Usa pesos flexibles para adaptarse a cualquier ancho de pantalla sin scroll horizontal.
 */
@Composable
private fun DualBarChartBody(
    monthLabels: List<String>,
    investmentValues: List<Double>,
    returnValues: List<Double>,
    investmentColor: Color,
    returnColor: Color,
    chartHeight: Dp,
    accessibilityDescription: String
) {
    val count = minOf(monthLabels.size, investmentValues.size, returnValues.size)
    if (count == 0) return

    val maxValue = (0 until count).maxOf { index ->
        maxOf(investmentValues[index], returnValues[index])
    }.coerceAtLeast(1.0)

    val fontScale = LocalDensity.current.fontScale
    val compactLabels = fontScale >= 1.2f
    val alternateLabels = fontScale >= 1.8f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = accessibilityDescription
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight),
            verticalAlignment = Alignment.Bottom
        ) {
            for (index in 0 until count) {
                val invFraction = (investmentValues[index] / maxValue).toFloat().coerceIn(0f, 1f)
                val retFraction = (returnValues[index] / maxValue).toFloat().coerceIn(0f, 1f)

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
                            .height((chartHeight * invFraction).coerceAtLeast(4.dp))
                            .clip(MaterialTheme.shapes.extraSmall)
                            .background(investmentColor)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height((chartHeight * retFraction).coerceAtLeast(4.dp))
                            .clip(MaterialTheme.shapes.extraSmall)
                            .background(returnColor)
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
            for (index in 0 until count) {
                val rawLabel = monthLabels[index]
                val displayLabel = when {
                    alternateLabels && index % 2 != 0 -> ""
                    compactLabels -> rawLabel.take(1)
                    else -> rawLabel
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
}

/**
 * Insignia de leyenda con punto de color + ícono semántico + etiqueta textual (Item 19).
 */
@Composable
private fun ChartLegendBadge(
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
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Accesos rápidos a las pantallas detalladas [SoldScreen] y [RoiScreen].
 * Garantiza objetivos táctiles >= 48dp y reflow con FlowRow al 200% de fuente.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SalesDetailQuickLinks(
    isEnglish: Boolean,
    onOpenSold: () -> Unit,
    onOpenRoi: () -> Unit
) {
    val soldHistoryLabel = if (isEnglish) "Sales history" else "Historial de ventas"
    val roiMetricsLabel = if (isEnglish) "Detailed ROI" else "Detalle de ROI"

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
        verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
    ) {
        FilledTonalButton(
            onClick = onOpenSold,
            modifier = Modifier.heightIn(min = Dimens.MinTouchTarget)
        ) {
            Icon(
                imageVector = Icons.Filled.ReceiptLong,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(Dimens.ItemGap))
            Text(text = soldHistoryLabel)
        }

        OutlinedButton(
            onClick = onOpenRoi,
            modifier = Modifier.heightIn(min = Dimens.MinTouchTarget)
        ) {
            Icon(
                imageVector = Icons.Filled.BarChart,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(Dimens.ItemGap))
            Text(text = roiMetricsLabel)
        }
    }
}

private fun defaultSpanishMonths(): List<String> = listOf(
    "Ene", "Feb", "Mar", "Abr", "May", "Jun",
    "Jul", "Ago", "Sep", "Oct", "Nov", "Dic"
)

private fun defaultEnglishMonths(): List<String> = listOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun",
    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
)

private fun localizedMonthLabels(
    isEnglish: Boolean,
    fallbackLabels: List<String>
): List<String> {
    val spanish = defaultSpanishMonths()
    val english = defaultEnglishMonths()
    if (!isEnglish) return fallbackLabels.ifEmpty { spanish }
    if (fallbackLabels.isEmpty()) return english
    return fallbackLabels.mapIndexed { index, label ->
        val mappedIdx = spanish.indexOfFirst { it.equals(label, ignoreCase = true) }
        when {
            mappedIdx in english.indices -> english[mappedIdx]
            index in english.indices -> english[index]
            else -> label
        }
    }
}
