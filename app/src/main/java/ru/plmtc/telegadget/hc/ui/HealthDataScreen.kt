package ru.plmtc.telegadget.hc.ui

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ru.plmtc.telegadget.hc.HcCategory
import ru.plmtc.telegadget.hc.HcGroup
import ru.plmtc.telegadget.hc.HcServiceState

@Composable
fun HealthDataScreen(
    state: HcServiceState,
    lookbackHours: Int,
    enabledCategoryIds: Set<String>,
    onLookbackChange: (Int) -> Unit,
    onToggleCategory: (String, Boolean) -> Unit,
    onGrantPermissions: () -> Unit,
    onRefreshLocal: () -> Unit,
    contentPadding: PaddingValues,
) {
    var selectedGroup by remember { mutableStateOf<HcGroup?>(null) }

    val filteredCategories = remember(selectedGroup) {
        if (selectedGroup == null) HcCategory.entries
        else HcCategory.entries.filter { it.group == selectedGroup }
    }

    val grantedCount = HcCategory.entries.count { it.permission in state.grantedPermissions }
    val enabledCount = enabledCategoryIds.size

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
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "hd_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Health Connect",
                        style = MaterialTheme.typography.headlineMediumEmphasized,
                    )
                    Text(
                        text = "All ${HcCategory.entries.size} record types · $grantedCount granted · $enabledCount active",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FilledTonalIconButton(onClick = onRefreshLocal) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh records")
                }
            }
        }

        // Permissions & Background Status Card
        item(key = "hd_summary") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge, // 28dp
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CapabilityBadge(
                            label = "Permissions $grantedCount/${HcCategory.entries.size}",
                            active = grantedCount > 0,
                        )
                        if (state.backgroundSupported) {
                            CapabilityBadge(
                                label = if (state.backgroundGranted) "Background ON" else "Background OFF",
                                active = state.backgroundGranted,
                            )
                        }
                        if (state.historySupported) {
                            CapabilityBadge(
                                label = if (state.historyGranted) "History >30d" else "30d limit",
                                active = state.historyGranted,
                            )
                        }
                    }

                    FilledTonalButton(
                        onClick = onGrantPermissions,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Manage all Health Connect permissions",
                            style = MaterialTheme.typography.labelLargeEmphasized,
                        )
                    }
                }
            }
        }

        // Lookback Window — M3 Expressive Connected Button Group (replaces deprecated SegmentedButton)
        item(key = "lookback_selector") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Lookback window",
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                val presets = listOf(24 to "24h", 48 to "48h", 168 to "7d", 720 to "30d")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                ) {
                    presets.forEachIndexed { index, (hrs, label) ->
                        val checked = lookbackHours == hrs
                        val shapes = when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            presets.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        }
                        FilledTonalToggleButton(
                            checked = checked,
                            onCheckedChange = { if (it) onLookbackChange(hrs) },
                            modifier = Modifier.weight(1f),
                            shapes = shapes,
                        ) {
                            if (checked) {
                                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                            }
                            Text(
                                text = label,
                                style = if (checked) MaterialTheme.typography.labelLargeEmphasized else MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        // Group Filter Chips
        item(key = "group_filters") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 2.dp),
            ) {
                item(key = "all") {
                    FilterChip(
                        selected = selectedGroup == null,
                        onClick = { selectedGroup = null },
                        label = { Text("All (${HcCategory.entries.size})") },
                        leadingIcon = if (selectedGroup == null) {
                            { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                    )
                }
                items(HcGroup.entries, key = { it.id }) { grp ->
                    val count = HcCategory.entries.count { it.group == grp }
                    val sel = selectedGroup == grp
                    FilterChip(
                        selected = sel,
                        onClick = { selectedGroup = if (sel) null else grp },
                        label = { Text("${grp.label} ($count)") },
                        leadingIcon = if (sel) {
                            { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                    )
                }
            }
        }

        // Expressive Segmented List (2dp gaps, no dividers, segmentedShapes per item)
        itemsIndexed(
            items = filteredCategories,
            key = { _, cat -> cat.id },
        ) { index, cat ->
            val isUnsupported = cat.id in state.unsupportedCategories
            val isGranted = cat.permission in state.grantedPermissions && !isUnsupported
            val isEnabled = cat.id in enabledCategoryIds
            val sampleCount = state.summary.categoryCounts[cat.id] ?: 0
            val latestText = state.summary.categoryLatestText[cat.id]

            Column {
                ListItem(
                    onClick = {
                        if (!isUnsupported) onToggleCategory(cat.id, !isEnabled)
                    },
                    shapes = ListItemDefaults.segmentedShapes(index = index, count = filteredCategories.size),
                    colors = ListItemDefaults.segmentedColors(),
                    leadingContent = {
                        Icon(
                            imageVector = when {
                                isUnsupported -> Icons.Rounded.Block
                                isGranted -> Icons.Rounded.CheckCircle
                                else -> Icons.Rounded.Lock
                            },
                            contentDescription = null,
                            tint = when {
                                isUnsupported -> MaterialTheme.colorScheme.outline
                                isGranted && isEnabled -> MaterialTheme.colorScheme.primary
                                isGranted -> MaterialTheme.colorScheme.onSurfaceVariant
                                else -> MaterialTheme.colorScheme.outline
                            },
                        )
                    },
                    supportingContent = {
                        val statusLine = when {
                            isUnsupported -> "Not supported by this device's Health Connect"
                            !isGranted -> "${cat.subtitle} · permission required"
                            latestText != null -> "$latestText · $sampleCount rec · → ${cat.protocolType}"
                            sampleCount > 0 -> "$sampleCount records · → ${cat.protocolType}"
                            else -> "${cat.subtitle} · → ${cat.protocolType}"
                        }
                        Text(
                            text = statusLine,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    trailingContent = {
                        Switch(
                            checked = isEnabled && !isUnsupported,
                            enabled = !isUnsupported,
                            onCheckedChange = { onToggleCategory(cat.id, it) },
                        )
                    },
                    content = {
                        Text(
                            text = cat.title,
                            style = if (latestText != null) {
                                MaterialTheme.typography.titleMediumEmphasized
                            } else {
                                MaterialTheme.typography.titleMedium
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
                if (index < filteredCategories.lastIndex) {
                    Spacer(modifier = Modifier.height(2.dp))
                }
            }
        }
    }
}

@Composable
private fun CapabilityBadge(label: String, active: Boolean) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMediumEmphasized,
                maxLines = 1,
            )
        }
    }
}
