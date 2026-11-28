package com.vanvault.android.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.WhereToVote
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.vanvault.android.ui.components.ScrollableColumn
import com.vanvault.android.ui.i18n.EnglishStrings
import com.vanvault.android.ui.i18n.LocalAppStrings
import com.vanvault.android.ui.theme.Dimens
import com.vanvault.android.ui.theme.onWarningColor
import com.vanvault.android.ui.theme.onWarningContainerColor
import com.vanvault.android.ui.theme.warningColor
import com.vanvault.android.ui.theme.warningContainerColor
import com.vanvault.android.ui.util.NotificationHelper
import com.vanvault.android.ui.util.minTouchTarget

/**
 * Pantalla de Notificaciones con permiso en tiempo de ejecución Android 13+ (POST_NOTIFICATIONS),
 * creación de canal vía [NotificationHelper.ensureChannel] y 3 categorías de alertas de servicio.
 *
 * Cumple auditoría Items 02, 03, 04, 05, 15, 16, 17, 18, 19, 20.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    isNotificationsEnabled: Boolean,
    onNotificationsChange: (Boolean) -> Unit,
    onBackClick: () -> Unit,
    notifyProblemReported: Boolean = true,
    onNotifyProblemReportedChange: (Boolean) -> Unit = {},
    notifyTechOnWay: Boolean = true,
    onNotifyTechOnWayChange: (Boolean) -> Unit = {},
    notifyTechArrived: Boolean = true,
    onNotifyTechArrivedChange: (Boolean) -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val isEnglish = strings == EnglishStrings
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasPermission by remember {
        mutableStateOf(NotificationHelper.hasNotificationPermission(context))
    }
    var permissionDenied by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = NotificationHelper.hasNotificationPermission(context)
                hasPermission = granted
                if (granted) {
                    permissionDenied = false
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(isNotificationsEnabled, hasPermission) {
        if (isNotificationsEnabled && hasPermission) {
            NotificationHelper.ensureChannel(context)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        permissionDenied = !granted
        if (granted) {
            NotificationHelper.ensureChannel(context)
            onNotificationsChange(true)
        } else {
            onNotificationsChange(false)
        }
    }

    fun requestOrEnablePush() {
        if (NotificationHelper.hasNotificationPermission(context)) {
            hasPermission = true
            permissionDenied = false
            NotificationHelper.ensureChannel(context)
            onNotificationsChange(true)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            NotificationHelper.ensureChannel(context)
            onNotificationsChange(true)
        }
    }

    val effectivePushEnabled = isNotificationsEnabled && hasPermission
    val switchColors = SwitchDefaults.colors(
        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
        checkedTrackColor = MaterialTheme.colorScheme.primary,
        checkedBorderColor = MaterialTheme.colorScheme.primary,
        uncheckedThumbColor = MaterialTheme.colorScheme.outline,
        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        uncheckedBorderColor = MaterialTheme.colorScheme.outline,
        disabledCheckedThumbColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        disabledCheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        disabledUncheckedThumbColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        disabledUncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerLow
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = strings.notifications,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.headlineSmall
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.size(Dimens.MinTouchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = strings.back,
                            modifier = Modifier.size(Dimens.IconSize)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { innerPadding ->
        ScrollableColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                horizontal = Dimens.HorizontalPadding,
                vertical = Dimens.ItemGap
            ),
            verticalArrangement = Arrangement.spacedBy(Dimens.FieldGap)
        ) {
            // === Interruptor maestro de notificaciones push ===
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = effectivePushEnabled,
                            role = Role.Switch,
                            onValueChange = { enabled ->
                                if (enabled) {
                                    requestOrEnablePush()
                                } else {
                                    onNotificationsChange(false)
                                }
                            }
                        )
                        .minTouchTarget()
                        .padding(Dimens.CardPadding),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
                ) {
                    Icon(
                        imageVector = if (effectivePushEnabled) {
                            Icons.Outlined.NotificationsActive
                        } else {
                            Icons.Outlined.NotificationsOff
                        },
                        contentDescription = null,
                        tint = if (effectivePushEnabled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(Dimens.IconSize)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
                    ) {
                        Text(
                            text = strings.pushNotifications,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (effectivePushEnabled) strings.enabled else strings.disabled,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = effectivePushEnabled,
                        onCheckedChange = null,
                        colors = switchColors
                    )
                }
            }

            // === Tarjeta de permiso denegado con reintento ===
            if (permissionDenied || (isNotificationsEnabled && !hasPermission)) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.warningContainerColor
                    ),
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, MaterialTheme.warningColor)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(Dimens.CardPadding),
                        verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.CardGap)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.NotificationsOff,
                                contentDescription = null,
                                tint = MaterialTheme.onWarningContainerColor,
                                modifier = Modifier.size(Dimens.IconSize)
                            )
                            Text(
                                text = strings.notificationPermissionDenied,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.onWarningContainerColor,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Button(
                            onClick = { requestOrEnablePush() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = Dimens.MinTouchTarget),
                            shape = MaterialTheme.shapes.medium,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.warningColor,
                                contentColor = MaterialTheme.onWarningColor
                            )
                        ) {
                            Text(
                                text = strings.requestPermission,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // === 3 categorías de alertas push ===
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap)
            ) {
                Text(
                    text = if (isEnglish) "Alert events" else "Eventos de alerta",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Dimens.MicroGap)
                )

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        NotificationCategoryRow(
                            icon = Icons.Outlined.ReportProblem,
                            title = strings.notifProblemReportedTitle,
                            description = strings.notifProblemReportedDesc,
                            checked = notifyProblemReported && effectivePushEnabled,
                            enabled = effectivePushEnabled,
                            switchColors = switchColors,
                            onCheckedChange = onNotifyProblemReportedChange
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        NotificationCategoryRow(
                            icon = Icons.Outlined.DirectionsCar,
                            title = strings.notifTechOnWayTitle,
                            description = strings.notifTechOnWayDesc,
                            checked = notifyTechOnWay && effectivePushEnabled,
                            enabled = effectivePushEnabled,
                            switchColors = switchColors,
                            onCheckedChange = onNotifyTechOnWayChange
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        NotificationCategoryRow(
                            icon = Icons.Outlined.WhereToVote,
                            title = strings.notifTechArrivedTitle,
                            description = strings.notifTechArrivedDesc,
                            checked = notifyTechArrived && effectivePushEnabled,
                            enabled = effectivePushEnabled,
                            switchColors = switchColors,
                            onCheckedChange = onNotifyTechArrivedChange
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(Dimens.ItemGap))
        }
    }
}

@Composable
private fun NotificationCategoryRow(
    icon: ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean,
    switchColors: SwitchColors,
    onCheckedChange: (Boolean) -> Unit
) {
    val contentAlpha = if (enabled) 1f else 0.5f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .minTouchTarget()
            .padding(Dimens.CardPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked && enabled) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha)
            },
            modifier = Modifier.size(Dimens.IconSize)
        )
        Spacer(modifier = Modifier.width(Dimens.CardGap))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Dimens.MicroGap)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha)
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha)
            )
        }
        Spacer(modifier = Modifier.width(Dimens.ItemGap))
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = switchColors
        )
    }
}
