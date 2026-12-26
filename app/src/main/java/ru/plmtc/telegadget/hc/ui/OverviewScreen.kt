package ru.plmtc.telegadget.hc.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bloodtype
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ru.plmtc.telegadget.hc.BackgroundSurvivalHelper
import ru.plmtc.telegadget.hc.HcCategory
import ru.plmtc.telegadget.hc.HcLatestSummary
import ru.plmtc.telegadget.hc.HcPrefs
import ru.plmtc.telegadget.hc.HcSdkAvailability
import ru.plmtc.telegadget.hc.HcServiceState
import ru.plmtc.telegadget.hc.SleepSummary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun OverviewScreen(
    state: HcServiceState,
    survival: BackgroundSurvivalHelper.SurvivalStatus,
    clientId: String,
    stepGoal: Int,
    onStartOrSync: () -> Unit,
    onSyncFull: (Int) -> Unit,
    onReconnect: () -> Unit,
    onStop: () -> Unit,
    onGrantPermissions: () -> Unit,
    onOpenHealthConnect: () -> Unit,
    onOpenBackgroundSetup: () -> Unit,
    onRefreshLocal: () -> Unit,
    contentPadding: PaddingValues,
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val serverHost = remember(clientId) {
        when {
            HcPrefs.isMqttEnabled(ctx) -> HcPrefs.getMqttHost(ctx)
            HcPrefs.isTcpEnabled(ctx) -> HcPrefs.getTcpHost(ctx)
            HcPrefs.isNtfyEnabled(ctx) -> HcPrefs.getNtfyUrl(ctx).removePrefix("https://").removePrefix("http://")
            else -> "no transport"
        }
    }

    val extraCards = buildExtraMetricCards(state.summary)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Brand Header Row
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "TeleGadget",
                        style = MaterialTheme.typography.headlineMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "$clientId · $serverHost",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalIconButton(onClick = onRefreshLocal) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh local Health Connect data",
                        )
                    }
                    FilledTonalIconButton(onClick = onOpenHealthConnect) {
                        Icon(
                            imageVector = Icons.Rounded.HealthAndSafety,
                            contentDescription = "Open Health Connect",
                        )
                    }
                }
            }
        }

        // HERO MOMENT #1: Connection & Sync Status Card
        item(key = "hero_bridge") {
            BridgeHeroCard(
                state = state,
                onStartOrSync = onStartOrSync,
                onSyncFull = onSyncFull,
                onReconnect = onReconnect,
                onStop = onStop,
            )
        }

        // Background survival banner (shown whenever battery optimization or notifications are restricted)
        if (!survival.batteryOptimizationIgnored || !survival.notificationsGranted) {
            item(key = "bg_survival_banner") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.tertiary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Защита от выгрузки (${survival.manufacturerLabel})",
                                style = MaterialTheme.typography.titleSmallEmphasized,
                            )
                            Text(
                                text = "Разреши работу без ограничений батареи, чтобы сервис не убивался в фоне.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        FilledTonalButton(onClick = onOpenBackgroundSetup) {
                            Text("Настроить")
                        }
                    }
                }
            }
        }

        // Health Connect Permissions Banner (when incomplete or unavailable)
        val grantedDataCount = HcCategory.entries.count { it.permission in state.grantedPermissions }
        val totalDataCount = HcCategory.entries.size
        if (state.hcAvailability != HcSdkAvailability.AVAILABLE || grantedDataCount < totalDataCount) {
            item(key = "hc_perm_banner") {
                PermissionProgressCard(
                    availability = state.hcAvailability,
                    grantedCount = grantedDataCount,
                    totalCount = totalDataCount,
                    onGrantPermissions = onGrantPermissions,
                    onOpenHealthConnect = onOpenHealthConnect,
                )
            }
        }

        // Section Label
        item(key = "vitals_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Today & latest vitals",
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (state.summary.readTs > 0L) {
                    Text(
                        text = "Read ${formatShortTime(state.summary.readTs)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // HERO MOMENT #2: Expressive Vitality Bento Grid
        item(key = "steps_hero") {
            StepsHeroTile(summary = state.summary, stepGoal = stepGoal)
        }

        item(key = "vitals_row_1") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                VitalBentoTile(
                    modifier = Modifier.weight(1f),
                    title = "Heart rate",
                    value = state.summary.heartRateBpm?.toString() ?: "—",
                    unit = if (state.summary.heartRateBpm != null) "bpm" else "",
                    supporting = state.summary.restingHrBpm?.let { "Resting $it bpm" }
                        ?: if (state.summary.heartRateTs > 0L) formatShortTime(state.summary.heartRateTs) else "No samples",
                    icon = Icons.Rounded.Favorite,
                    badgeShape = MaterialShapes.Heart.toShape(),
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    badgeContainer = MaterialTheme.colorScheme.tertiary,
                    badgeContent = MaterialTheme.colorScheme.onTertiary,
                )
                VitalBentoTile(
                    modifier = Modifier.weight(1f),
                    title = "SpO2",
                    value = state.summary.spo2Percent?.toString() ?: "—",
                    unit = if (state.summary.spo2Percent != null) "%" else "",
                    supporting = state.summary.respiratoryRate?.let {
                        String.format(Locale.US, "Resp %.1f/m", it)
                    } ?: if (state.summary.spo2Ts > 0L) formatShortTime(state.summary.spo2Ts) else "No samples",
                    icon = Icons.Rounded.Air,
                    badgeShape = MaterialShapes.Clover4Leaf.toShape(),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    badgeContainer = MaterialTheme.colorScheme.primary,
                    badgeContent = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }

        item(key = "vitals_row_2") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                VitalBentoTile(
                    modifier = Modifier.weight(1f),
                    title = "HRV (RMSSD)",
                    value = state.summary.hrvRmssdMs?.roundToInt()?.toString() ?: "—",
                    unit = if (state.summary.hrvRmssdMs != null) "ms" else "",
                    supporting = if (state.summary.hrvTs > 0L) formatShortTime(state.summary.hrvTs) else "Overnight recovery",
                    icon = Icons.Rounded.MonitorHeart,
                    badgeShape = MaterialShapes.SoftBurst.toShape(),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    badgeContainer = MaterialTheme.colorScheme.secondaryContainer,
                    badgeContent = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                VitalBentoTile(
                    modifier = Modifier.weight(1f),
                    title = if (state.summary.tempType == "skin") "Skin temp" else "Temperature",
                    value = state.summary.tempCelsius?.let { String.format(Locale.US, "%.1f", it) } ?: "—",
                    unit = if (state.summary.tempCelsius != null) "°C" else "",
                    supporting = if (state.summary.tempTs > 0L) formatShortTime(state.summary.tempTs) else "No readings",
                    icon = Icons.Rounded.Thermostat,
                    badgeShape = MaterialShapes.Sunny.toShape(),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    badgeContainer = MaterialTheme.colorScheme.tertiaryContainer,
                    badgeContent = MaterialTheme.colorScheme.onTertiaryContainer,
                )
            }
        }

        // Sleep Breakdown Panel (if sleep data available)
        state.summary.lastSleep?.let { sleep ->
            item(key = "sleep_panel") {
                SleepBreakdownCard(sleep = sleep)
            }
        }

        // Dynamic Additional Metrics Cards (only shown when readings exist)
        if (extraCards.isNotEmpty()) {
            item(key = "extra_metrics") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    extraCards.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            pair.forEach { card ->
                                VitalBentoTile(
                                    modifier = Modifier.weight(1f),
                                    title = card.title,
                                    value = card.value,
                                    unit = card.unit,
                                    supporting = card.supporting,
                                    icon = card.icon,
                                    badgeShape = card.shape,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    badgeContainer = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    badgeContent = MaterialTheme.colorScheme.primary,
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BridgeHeroCard(
    state: HcServiceState,
    onStartOrSync: () -> Unit,
    onSyncFull: (Int) -> Unit,
    onReconnect: () -> Unit,
    onStop: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val hasError = state.lastError.isNotBlank() && !state.connected
    val targetBg = when {
        hasError -> cs.errorContainer
        state.connected -> cs.primaryContainer
        state.running -> cs.secondaryContainer
        else -> cs.surfaceContainerHigh
    }
    val targetFg = when {
        hasError -> cs.onErrorContainer
        state.connected -> cs.onPrimaryContainer
        state.running -> cs.onSecondaryContainer
        else -> cs.onSurface
    }
    // Effects spring: damping 1.0, never overshoots on color changes (M3 Expressive guideline)
    val bgColor by animateColorAsState(
        targetValue = targetBg,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "heroBg",
    )
    val fgColor by animateColorAsState(
        targetValue = targetFg,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "heroFg",
    )

    var menuExpanded by remember { mutableStateOf(false) }
    // Split button trailing chevron uses standard motion scheme (per M3 Split Button spec)
    val chevronRotation by animateFloatAsState(
        targetValue = if (menuExpanded) 180f else 0f,
        animationSpec = MotionScheme.standard().fastSpatialSpec(),
        label = "splitChevron",
    )

    // Outer radius 32dp (extraLargeIncreased), padding 20dp -> optical inner radius = 12dp
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLargeIncreased,
        color = bgColor,
        contentColor = fgColor,
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Expressive 64dp decorative shape medallion (never holds text)
                if (state.syncing) {
                    ContainedLoadingIndicator(
                        modifier = Modifier.size(64.dp),
                        containerColor = cs.surface,
                        indicatorColor = cs.primary,
                    )
                } else {
                    val emblemShape = when {
                        hasError -> MaterialShapes.Burst.toShape()
                        state.connected -> MaterialShapes.Cookie9Sided.toShape()
                        else -> MaterialShapes.SoftBurst.toShape()
                    }
                    val emblemBg = when {
                        hasError -> cs.error
                        state.connected -> cs.primary
                        state.running -> cs.secondary
                        else -> cs.surfaceContainerHighest
                    }
                    val emblemFg = when {
                        hasError -> cs.onError
                        state.connected -> cs.onPrimary
                        state.running -> cs.onSecondary
                        else -> cs.onSurfaceVariant
                    }
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(emblemShape)
                            .background(emblemBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = when {
                                hasError -> Icons.Rounded.ErrorOutline
                                state.connected -> Icons.Rounded.CloudDone
                                else -> Icons.Rounded.CloudOff
                            },
                            contentDescription = null,
                            tint = emblemFg,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = when {
                            state.syncing -> "Syncing vitals…"
                            hasError -> "Connection issue"
                            state.connected -> "Bridge active"
                            state.running -> "Connecting…"
                            else -> "Bridge paused"
                        },
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                    )
                    Text(
                        text = if (hasError) state.lastError else state.transportDetail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = fgColor.copy(alpha = 0.85f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Status pills row — optical inner radius = 32dp - 20dp = 12dp
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusPill(
                    icon = Icons.Rounded.Lock,
                    label = if (state.e2eActive) "E2E · ${state.tofuStatus}" else "E2E standby",
                    containerColor = cs.surface.copy(alpha = 0.55f),
                    contentColor = cs.onSurface,
                )
                if (state.lastSyncTs > 0L) {
                    StatusPill(
                        icon = Icons.Rounded.CheckCircle,
                        label = "${formatShortTime(state.lastSyncTs)} (${state.lastSamplesSent})",
                        containerColor = cs.surface.copy(alpha = 0.55f),
                        contentColor = cs.onSurface,
                    )
                }
            }

            // Single High-Emphasis Primary Action: M3 Expressive SplitButtonLayout
            Box(modifier = Modifier.fillMaxWidth()) {
                SplitButtonLayout(
                    leadingButton = {
                        SplitButtonDefaults.LeadingButton(
                            onClick = onStartOrSync,
                        ) {
                            Icon(
                                imageVector = if (state.running) Icons.Rounded.Sync else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(SplitButtonDefaults.LeadingIconSize),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (state.running) "Sync now" else "Start bridge",
                                style = MaterialTheme.typography.labelLargeEmphasized,
                            )
                        }
                    },
                    trailingButton = {
                        SplitButtonDefaults.TrailingButton(
                            checked = menuExpanded,
                            onCheckedChange = { menuExpanded = it },
                            modifier = Modifier.semantics { contentDescription = "More sync actions" },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(SplitButtonDefaults.TrailingIconSize)
                                    .graphicsLayer { rotationZ = chevronRotation },
                            )
                        }
                    },
                )

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("Full sync (48 hours)") },
                        leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onSyncFull(48)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Full sync (7 days)") },
                        leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onSyncFull(168)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Reconnect transports") },
                        leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onReconnect()
                        },
                    )
                    if (state.running) {
                        DropdownMenuItem(
                            text = { Text("Stop bridge") },
                            leadingIcon = { Icon(Icons.Rounded.Stop, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onStop()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPill(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
) {
    Surface(
        shape = RoundedCornerShape(12.dp), // optical inner radius = 32 - 20
        color = containerColor,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PermissionProgressCard(
    availability: HcSdkAvailability,
    grantedCount: Int,
    totalCount: Int,
    onGrantPermissions: () -> Unit,
    onOpenHealthConnect: () -> Unit,
) {
    val progress = (grantedCount.toFloat() / totalCount.coerceAtLeast(1)).coerceIn(0f, 1f)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge, // 28dp
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp)) // 28 - 18 = 10dp optical inner
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.HealthAndSafety,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (availability) {
                            HcSdkAvailability.AVAILABLE -> "Health Connect access ($grantedCount/$totalCount)"
                            HcSdkAvailability.UPDATE_REQUIRED -> "Update Health Connect"
                            HcSdkAvailability.UNAVAILABLE -> "Health Connect unavailable"
                        },
                        style = MaterialTheme.typography.titleMediumEmphasized,
                    )
                    Text(
                        text = when (availability) {
                            HcSdkAvailability.AVAILABLE -> "Grant read permissions so sleep, SpO2, HRV & all vitals sync automatically."
                            HcSdkAvailability.UPDATE_REQUIRED -> "Install or update Google Health Connect to sync Pixel Watch metrics."
                            HcSdkAvailability.UNAVAILABLE -> "Health Connect is not supported on this Android build."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (availability == HcSdkAvailability.AVAILABLE) {
                LinearWavyProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (availability == HcSdkAvailability.AVAILABLE) {
                    FilledTonalButton(onClick = onGrantPermissions) {
                        Text(
                            text = if (grantedCount == 0) "Grant all permissions" else "Grant remaining",
                            style = MaterialTheme.typography.labelLargeEmphasized,
                        )
                    }
                } else {
                    FilledTonalButton(onClick = onOpenHealthConnect) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open Health Connect", style = MaterialTheme.typography.labelLargeEmphasized)
                    }
                }
            }
        }
    }
}

@Composable
private fun StepsHeroTile(summary: HcLatestSummary, stepGoal: Int) {
    val progress = (summary.stepsToday.toFloat() / stepGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = MaterialTheme.motionScheme.slowSpatialSpec(),
        label = "stepProgress",
    )
    val pct = (progress * 100f).roundToInt()

    // Outer 28dp, padding 20dp -> inner 8dp
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(MaterialShapes.Pill.toShape())
                            .background(MaterialTheme.colorScheme.secondary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DirectionsWalk,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Text(
                        text = "Steps today",
                        style = MaterialTheme.typography.titleMediumEmphasized,
                    )
                }
                Text(
                    text = String.format(Locale.US, "%d%% of %,d", pct, stepGoal),
                    style = MaterialTheme.typography.labelMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                )
            }

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = String.format(Locale.US, "%,d", summary.stepsToday),
                    style = MaterialTheme.typography.displaySmallEmphasized,
                )
                val extras = buildList {
                    if (summary.activeCaloriesToday > 0) add("${summary.activeCaloriesToday} kcal")
                    if (summary.distanceMetersToday > 0) add(String.format(Locale.US, "%.2f km", summary.distanceMetersToday / 1000.0))
                    if (summary.floorsToday > 0.0) add(String.format(Locale.US, "%.0f fl", summary.floorsToday))
                }.joinToString(" · ")
                if (extras.isNotEmpty()) {
                    Text(
                        text = extras,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
            }

            LinearWavyProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.secondary,
                trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
            )
        }
    }
}

@Composable
private fun VitalBentoTile(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    unit: String,
    supporting: String,
    icon: ImageVector,
    badgeShape: Shape,
    containerColor: Color,
    contentColor: Color,
    badgeContainer: Color,
    badgeContent: Color,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.largeIncreased, // 20dp
        color = containerColor,
        contentColor = contentColor,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(badgeShape)
                        .background(badgeContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = badgeContent,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineMediumEmphasized,
                )
                if (unit.isNotEmpty()) {
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = unit,
                        style = MaterialTheme.typography.labelLarge,
                        color = contentColor.copy(alpha = 0.75f),
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
            }

            Text(
                text = supporting,
                style = MaterialTheme.typography.bodySmall,
                color = contentColor.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SleepBreakdownCard(sleep: SleepSummary) {
    val cs = MaterialTheme.colorScheme
    val totalStageMs = (sleep.deepMs + sleep.lightMs + sleep.remMs + sleep.awakeMs).coerceAtLeast(1L)
    val deepFrac = (sleep.deepMs.toFloat() / totalStageMs).coerceAtLeast(0.02f)
    val lightFrac = (sleep.lightMs.toFloat() / totalStageMs).coerceAtLeast(0.02f)
    val remFrac = (sleep.remMs.toFloat() / totalStageMs).coerceAtLeast(0.02f)
    val awakeFrac = (sleep.awakeMs.toFloat() / totalStageMs).coerceAtLeast(0.02f)

    // Outer 24dp, padding 16dp -> inner 8dp
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = cs.surfaceContainerLow,
        contentColor = cs.onSurface,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(MaterialShapes.Arch.toShape())
                            .background(cs.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = null,
                            tint = cs.onPrimaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Column {
                        Text("Last sleep", style = MaterialTheme.typography.titleMediumEmphasized)
                        Text(
                            text = "${formatShortTime(sleep.startTs)} – ${formatShortTime(sleep.endTs)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = formatDuration(sleep.totalMs),
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = cs.primary,
                )
            }

            // Proportional M3 stage bar with 8dp optical inner corners
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(RoundedCornerShape(8.dp)),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (sleep.deepMs > 0) Box(Modifier.weight(deepFrac).fillMaxSize().background(cs.primary))
                if (sleep.lightMs > 0) Box(Modifier.weight(lightFrac).fillMaxSize().background(cs.secondary))
                if (sleep.remMs > 0) Box(Modifier.weight(remFrac).fillMaxSize().background(cs.tertiary))
                if (sleep.awakeMs > 0) Box(Modifier.weight(awakeFrac).fillMaxSize().background(cs.outlineVariant))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SleepLegendItem("Deep", formatDuration(sleep.deepMs), cs.primary)
                SleepLegendItem("Light", formatDuration(sleep.lightMs), cs.secondary)
                SleepLegendItem("REM", formatDuration(sleep.remMs), cs.tertiary)
                SleepLegendItem("Awake", formatDuration(sleep.awakeMs), cs.outline)
            }
        }
    }
}

@Composable
private fun SleepLegendItem(label: String, value: String, dotColor: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.labelMediumEmphasized)
        }
    }
}

private data class ExtraMetricCard(
    val title: String,
    val value: String,
    val unit: String,
    val supporting: String,
    val icon: ImageVector,
    val shape: Shape,
)

@Composable
private fun buildExtraMetricCards(s: HcLatestSummary): List<ExtraMetricCard> {
    val list = mutableListOf<ExtraMetricCard>()
    if (s.bpSystolic != null && s.bpDiastolic != null) {
        list.add(
            ExtraMetricCard(
                "Blood pressure", "${s.bpSystolic}/${s.bpDiastolic}", "mmHg",
                formatShortTime(s.bpTs), Icons.Rounded.Bloodtype, MaterialShapes.Cookie6Sided.toShape(),
            )
        )
    }
    if (s.bloodGlucoseMmol != null) {
        list.add(
            ExtraMetricCard(
                "Blood glucose", String.format(Locale.US, "%.1f", s.bloodGlucoseMmol), "mmol/L",
                formatShortTime(s.bloodGlucoseTs), Icons.Rounded.Bloodtype, MaterialShapes.Diamond.toShape(),
            )
        )
    }
    if (s.vo2Max != null) {
        list.add(
            ExtraMetricCard(
                "VO2 Max", String.format(Locale.US, "%.1f", s.vo2Max), "mL/kg",
                "Cardio fitness", Icons.Rounded.Speed, MaterialShapes.Gem.toShape(),
            )
        )
    }
    if (s.hydrationMlToday > 0) {
        list.add(
            ExtraMetricCard(
                "Hydration", String.format(Locale.US, "%.2f", s.hydrationMlToday / 1000.0), "L",
                "${s.hydrationMlToday} mL today", Icons.Rounded.WaterDrop, MaterialShapes.ClamShell.toShape(),
            )
        )
    }
    if (s.weightKg != null) {
        list.add(
            ExtraMetricCard(
                "Weight", String.format(Locale.US, "%.1f", s.weightKg), "kg",
                s.bodyFatPercent?.let { String.format(Locale.US, "Body fat %.1f%%", it) } ?: "Latest reading",
                Icons.Rounded.MonitorWeight, MaterialShapes.Bun.toShape(),
            )
        )
    }
    if (s.lastWorkoutTitle != null) {
        list.add(
            ExtraMetricCard(
                "Last workout", s.lastWorkoutTitle, "",
                "${s.lastWorkoutDurationMin ?: 0} min · ${s.workoutsCount} total",
                Icons.Rounded.FitnessCenter, MaterialShapes.Flower.toShape(),
            )
        )
    }
    return list
}

private fun formatShortTime(ts: Long): String {
    if (ts <= 0L) return "—"
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ts))
}

private fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "0m"
    val mins = (ms / 60_000L).toInt()
    val h = mins / 60
    val m = mins % 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}
