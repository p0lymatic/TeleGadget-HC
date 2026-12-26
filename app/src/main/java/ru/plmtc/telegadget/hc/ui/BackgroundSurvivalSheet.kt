package ru.plmtc.telegadget.hc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.SettingsApplications
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import ru.plmtc.telegadget.hc.BackgroundSurvivalHelper

@Composable
fun BackgroundSurvivalSheet(
    survival: BackgroundSurvivalHelper.SurvivalStatus,
    hcGrantedCount: Int,
    hcTotalCount: Int,
    onRequestNotifications: () -> Unit,
    onRequestBatteryIgnore: () -> Unit,
    onOpenOemAutostart: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onRequestHealthConnect: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val cs = MaterialTheme.colorScheme

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = cs.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header with expressive decorative shield medallion
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(MaterialShapes.Cookie9Sided.toShape())
                        .background(cs.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = cs.onPrimaryContainer,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Работа в фоне 24/7",
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                    )
                    Text(
                        text = "Настрой разрешения один раз, чтобы ${survival.manufacturerLabel} не выгружал TeleGadget HC.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }

            // OEM-specific hint pill (especially helpful on Vivo / OriginOS / Xiaomi)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = if (survival.isAggressiveOem) cs.tertiaryContainer else cs.surfaceContainerHigh,
                contentColor = if (survival.isAggressiveOem) cs.onTertiaryContainer else cs.onSurface,
            ) {
                Text(
                    text = survival.oemHint,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(14.dp),
                )
            }

            // 4-step Expressive Segmented List
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val totalSteps = 4

                // Step 1: Notifications
                ListItem(
                    onClick = onRequestNotifications,
                    shapes = ListItemDefaults.segmentedShapes(0, totalSteps),
                    colors = ListItemDefaults.segmentedColors(),
                    leadingContent = {
                        Icon(
                            imageVector = if (survival.notificationsGranted) Icons.Rounded.CheckCircle else Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = if (survival.notificationsGranted) cs.primary else cs.tertiary,
                        )
                    },
                    supportingContent = {
                        Text(
                            if (survival.notificationsGranted) "Разрешено — foreground-сервис защищён"
                            else "Нужно для постоянного уведомления сервиса",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    },
                    trailingContent = {
                        if (!survival.notificationsGranted) {
                            FilledTonalButton(onClick = onRequestNotifications) {
                                Text("Разрешить")
                            }
                        }
                    },
                    content = {
                        Text("1. Уведомления", style = MaterialTheme.typography.titleSmallEmphasized)
                    },
                )

                // Step 2: Ignore Battery Optimization (Doze whitelist)
                ListItem(
                    onClick = onRequestBatteryIgnore,
                    shapes = ListItemDefaults.segmentedShapes(1, totalSteps),
                    colors = ListItemDefaults.segmentedColors(),
                    leadingContent = {
                        Icon(
                            imageVector = if (survival.batteryOptimizationIgnored) Icons.Rounded.CheckCircle else Icons.Rounded.BatteryChargingFull,
                            contentDescription = null,
                            tint = if (survival.batteryOptimizationIgnored) cs.primary else cs.tertiary,
                        )
                    },
                    supportingContent = {
                        Text(
                            if (survival.batteryOptimizationIgnored) "Без ограничений (Doze отключён)"
                            else "Исключить из системной оптимизации батареи",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    },
                    trailingContent = {
                        if (!survival.batteryOptimizationIgnored) {
                            FilledTonalButton(onClick = onRequestBatteryIgnore) {
                                Text("Включить")
                            }
                        }
                    },
                    content = {
                        Text("2. Энергосбережение Android", style = MaterialTheme.typography.titleSmallEmphasized)
                    },
                )

                // Step 3: OEM Autostart & High Background Power (Vivo iManager, MIUI, etc.)
                ListItem(
                    onClick = onOpenOemAutostart,
                    shapes = ListItemDefaults.segmentedShapes(2, totalSteps),
                    colors = ListItemDefaults.segmentedColors(),
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Rounded.SettingsApplications,
                            contentDescription = null,
                            tint = cs.secondary,
                        )
                    },
                    supportingContent = {
                        Text(
                            if (survival.isAggressiveOem) "Автозапуск + высокое потребление в фоне (${survival.manufacturerLabel})"
                            else "Проверить фон в настройках приложения",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    },
                    trailingContent = {
                        FilledTonalButton(onClick = onOpenOemAutostart) {
                            Text("Открыть")
                        }
                    },
                    content = {
                        Text("3. Автозапуск и фон (${survival.manufacturerLabel})", style = MaterialTheme.typography.titleSmallEmphasized)
                    },
                )

                // Step 4: Health Connect + Background Read
                val hcOk = hcGrantedCount > 0
                ListItem(
                    onClick = onRequestHealthConnect,
                    shapes = ListItemDefaults.segmentedShapes(3, totalSteps),
                    colors = ListItemDefaults.segmentedColors(),
                    leadingContent = {
                        Icon(
                            imageVector = if (hcOk) Icons.Rounded.CheckCircle else Icons.Rounded.HealthAndSafety,
                            contentDescription = null,
                            tint = if (hcOk) cs.primary else cs.tertiary,
                        )
                    },
                    supportingContent = {
                        Text(
                            "Выдано $hcGrantedCount/$hcTotalCount типов + фоновое чтение",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    },
                    trailingContent = {
                        FilledTonalButton(onClick = onRequestHealthConnect) {
                            Text(if (hcOk) "Проверить" else "Выдать")
                        }
                    },
                    content = {
                        Text("4. Доступ Health Connect", style = MaterialTheme.typography.titleSmallEmphasized)
                    },
                )
            }

            // Secondary button for direct App Info -> Battery -> Unrestricted
            OutlinedButton(
                onClick = onOpenAppSettings,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("О приложении → Батарея (Не ограничивать)")
            }

            // Primary Done button
            Button(
                onClick = onDismiss,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Text("Готово, продолжить", style = MaterialTheme.typography.labelLargeEmphasized)
            }
        }
    }
}
