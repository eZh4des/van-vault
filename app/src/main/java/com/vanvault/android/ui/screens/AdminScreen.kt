package com.vanvault.android.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PeopleOutline
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.WarningAmber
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
import com.vanvault.android.domain.model.PendingTask
import com.vanvault.android.ui.components.EmptyState
import com.vanvault.android.ui.components.M3TopBarWithBack
import com.vanvault.android.ui.components.ResponsiveUsersTable
import com.vanvault.android.ui.components.ScrollableColumn
import com.vanvault.android.ui.components.SkeletonMetricCard
import com.vanvault.android.ui.components.SkeletonUserCard
import com.vanvault.android.ui.i18n.EnglishStrings
import com.vanvault.android.ui.i18n.LocalAppStrings
import com.vanvault.android.ui.theme.Dimens
import com.vanvault.android.ui.theme.onWarningContainerColor
import com.vanvault.android.ui.theme.successColor
import com.vanvault.android.ui.theme.warningColor
import com.vanvault.android.ui.theme.warningContainerColor
import com.vanvault.android.ui.util.A11y.merged
import com.vanvault.android.ui.viewmodel.AdminViewModel

/**
 * AdminScreen — panel resumen de administración.
 *
 * Muestra:
 *  - TopBar M3 con botón back
 *  - Métricas de usuarios totales y usuarios activos
 *  - Tareas pendientes con íconos semánticos de prioridad (Item 19)
 *  - Tabla adaptativa de usuarios ([ResponsiveUsersTable]) con 3 roles diferenciados
 *
 * Cumple auditoría WCAG 2.2 AA & Material 3:
 *  - Items 02, 04, 11, 12, 17, 18, 19.
 */
@Composable
fun AdminScreen(
    onBackClick: () -> Unit,
    viewModel: AdminViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val isEnglish = strings == EnglishStrings
    val isLargeFont = LocalDensity.current.fontScale >= 1.5f

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            M3TopBarWithBack(
                title = strings.usersDashboardTitle,
                onBackClick = onBackClick
            )
        }
    ) { innerPadding ->
        if (state.isLoading || state.snapshot == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(Dimens.HorizontalPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
            ) {
                if (isLargeFont) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                    ) {
                        SkeletonMetricCard(modifier = Modifier.fillMaxWidth())
                        SkeletonMetricCard(modifier = Modifier.fillMaxWidth())
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                    ) {
                        SkeletonMetricCard(modifier = Modifier.weight(1f))
                        SkeletonMetricCard(modifier = Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(Dimens.CardGap))
                repeat(4) { SkeletonUserCard() }
            }
        } else {
            val snapshot = state.snapshot!!
            ScrollableColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(
                    horizontal = Dimens.HorizontalPadding,
                    vertical = Dimens.HorizontalPadding
                ),
                verticalArrangement = Arrangement.spacedBy(Dimens.SectionGap)
            ) {
                // Resumen de métricas (reflujo vertical >= 150% — Item 18)
                if (isLargeFont) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                    ) {
                        StatCard(
                            label = strings.totalUsers,
                            value = "${snapshot.totalUsers}",
                            icon = Icons.Filled.People,
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.fillMaxWidth()
                        )
                        StatCard(
                            label = strings.activeUsers,
                            value = "${snapshot.activeUsers}",
                            icon = Icons.Filled.CheckCircle,
                            accent = MaterialTheme.successColor,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                    ) {
                        StatCard(
                            label = strings.totalUsers,
                            value = "${snapshot.totalUsers}",
                            icon = Icons.Filled.People,
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        StatCard(
                            label = strings.activeUsers,
                            value = "${snapshot.activeUsers}",
                            icon = Icons.Filled.CheckCircle,
                            accent = MaterialTheme.successColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Tareas pendientes
                if (snapshot.pendingTasks.isNotEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                    ) {
                        Text(
                            text = if (isEnglish) "Pending tasks" else "Tareas pendientes",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        snapshot.pendingTasks.forEach { task ->
                            PendingTaskCard(task = task, isEnglish = isEnglish)
                        }
                    }
                }

                // Lista / tabla adaptativa de usuarios
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
                ) {
                    Text(
                        text = strings.listUsers,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (snapshot.users.isEmpty()) {
                        EmptyState(
                            icon = Icons.Filled.PeopleOutline,
                            title = if (isEnglish) "No users yet" else "Sin usuarios registrados",
                            description = if (isEnglish) {
                                "Users added to the platform will appear here."
                            } else {
                                "Los usuarios registrados en la plataforma aparecerán aquí."
                            }
                        )
                    } else {
                        ResponsiveUsersTable(
                            users = snapshot.users,
                            modifier = Modifier.heightIn(max = 600.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .heightIn(min = 88.dp)
            .merged(description = "$label: $value", role = null),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )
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
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PendingTaskCard(
    task: PendingTask,
    isEnglish: Boolean
) {
    val (priorityIcon, priorityTint, badgeBg, badgeFg, priorityLabel) = when (task.priority) {
        PendingTask.Priority.HIGH -> PriorityVisuals(
            icon = Icons.Filled.ErrorOutline,
            tint = MaterialTheme.colorScheme.error,
            badgeBg = MaterialTheme.colorScheme.errorContainer,
            badgeFg = MaterialTheme.colorScheme.onErrorContainer,
            label = if (isEnglish) "High" else task.priority.label
        )
        PendingTask.Priority.MEDIUM -> PriorityVisuals(
            icon = Icons.Filled.WarningAmber,
            tint = MaterialTheme.warningColor,
            badgeBg = MaterialTheme.warningContainerColor,
            badgeFg = MaterialTheme.onWarningContainerColor,
            label = if (isEnglish) "Medium" else task.priority.label
        )
        PendingTask.Priority.LOW -> PriorityVisuals(
            icon = Icons.Filled.Info,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            badgeBg = MaterialTheme.colorScheme.surfaceContainerHigh,
            badgeFg = MaterialTheme.colorScheme.onSurfaceVariant,
            label = if (isEnglish) "Low" else task.priority.label
        )
    }

    val badgeIcon = when (task.priority) {
        PendingTask.Priority.HIGH -> Icons.Filled.PriorityHigh
        PendingTask.Priority.MEDIUM -> Icons.Filled.WarningAmber
        PendingTask.Priority.LOW -> Icons.Filled.Info
    }

    val accessibilityDescription = if (isEnglish) {
        "${task.title}. ${task.description}. Priority $priorityLabel"
    } else {
        "${task.title}. ${task.description}. Prioridad $priorityLabel"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .merged(description = accessibilityDescription, role = null),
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
            verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
            ) {
                Icon(
                    imageVector = priorityIcon,
                    contentDescription = null,
                    tint = priorityTint,
                    modifier = Modifier.size(Dimens.IconSize)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                ) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = task.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Badge de prioridad con ícono + texto en FlowRow para reflujo al 200% (Item 18 & 19)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = badgeBg,
                    contentColor = badgeFg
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
                            imageVector = badgeIcon,
                            contentDescription = null,
                            tint = badgeFg,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = priorityLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = badgeFg
                        )
                    }
                }
            }
        }
    }
}

private data class PriorityVisuals(
    val icon: ImageVector,
    val tint: Color,
    val badgeBg: Color,
    val badgeFg: Color,
    val label: String
)
