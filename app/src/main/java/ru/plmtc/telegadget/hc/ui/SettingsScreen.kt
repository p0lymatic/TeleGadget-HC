package ru.plmtc.telegadget.hc.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import ru.plmtc.telegadget.hc.BackgroundSurvivalHelper
import ru.plmtc.telegadget.hc.HcPrefs

@Composable
fun SettingsScreen(
    survival: BackgroundSurvivalHelper.SurvivalStatus,
    onOpenBackgroundSetup: () -> Unit,
    onSavedAndReconnect: (String) -> Unit,
    onResetTofu: () -> Unit,
    onResetCursors: () -> Unit,
    contentPadding: PaddingValues,
) {
    val ctx = LocalContext.current

    var clientId by remember { mutableStateOf(HcPrefs.getClientId(ctx)) }
    var deviceName by remember { mutableStateOf(HcPrefs.getDeviceName(ctx)) }
    var stepGoal by remember { mutableStateOf(HcPrefs.getDailyStepGoal(ctx).toString()) }

    var mqttEnabled by remember { mutableStateOf(HcPrefs.isMqttEnabled(ctx)) }
    var mqttHost by remember { mutableStateOf(HcPrefs.getMqttHost(ctx)) }
    var mqttPort by remember { mutableStateOf(HcPrefs.getMqttPort(ctx).toString()) }
    var mqttUser by remember { mutableStateOf(HcPrefs.getMqttUsername(ctx)) }
    var mqttPass by remember { mutableStateOf(HcPrefs.getMqttPassword(ctx)) }
    var mqttPrefix by remember { mutableStateOf(HcPrefs.getMqttPrefix(ctx)) }
    var mqttTls by remember { mutableStateOf(HcPrefs.isMqttTls(ctx)) }
    var mqttWs by remember { mutableStateOf(HcPrefs.isMqttWs(ctx)) }
    var showMqttPass by remember { mutableStateOf(false) }

    var ntfyEnabled by remember { mutableStateOf(HcPrefs.isNtfyEnabled(ctx)) }
    var ntfyUrl by remember { mutableStateOf(HcPrefs.getNtfyUrl(ctx)) }
    var ntfyTopic by remember { mutableStateOf(HcPrefs.getNtfyTopic(ctx)) }
    var ntfyToken by remember { mutableStateOf(HcPrefs.getNtfyToken(ctx)) }

    var tcpEnabled by remember { mutableStateOf(HcPrefs.isTcpEnabled(ctx)) }
    var tcpHost by remember { mutableStateOf(HcPrefs.getTcpHost(ctx)) }
    var tcpPort by remember { mutableStateOf(HcPrefs.getTcpPort(ctx).toString()) }
    var tcpTls by remember { mutableStateOf(HcPrefs.isTcpTls(ctx)) }

    var screenOffMin by remember { mutableStateOf(HcPrefs.screenOffMinutes(ctx)) }
    var intervalMin by remember { mutableStateOf(HcPrefs.getIntervalMinutes(ctx)) }
    var wakeGbEnabled by remember { mutableStateOf(HcPrefs.isWakeGadgetBridgeEnabled(ctx)) }
    var e2eEnabled by remember { mutableStateOf(HcPrefs.isE2eEnabled(ctx)) }

    var clientFp by remember { mutableStateOf(HcPrefs.getClientFingerprint(ctx)) }
    var serverFp by remember { mutableStateOf(HcPrefs.getPinnedServerFingerprint(ctx)) }
    var confirmResetTofu by remember { mutableStateOf(false) }

    if (confirmResetTofu) {
        AlertDialog(
            onDismissRequest = { confirmResetTofu = false },
            icon = { Icon(Icons.Rounded.Key, contentDescription = null) },
            title = { Text("Reset server TOFU pin?") },
            text = {
                Text("The app will forget the pinned server X25519 key and accept the server's public key on the next handshake.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmResetTofu = false
                        HcPrefs.clearPinnedServerPub(ctx)
                        serverFp = null
                        onResetTofu()
                    }
                ) {
                    Text("Reset pin")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmResetTofu = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "set_header") {
            Column(modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineMediumEmphasized,
                )
                Text(
                    text = "Pre-configured for ${HcPrefs.DEFAULT_CLIENT_ID} · fully customizable",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Identity Section
        item(key = "sec_identity") {
            SettingsCard(title = "Identity & goal") {
                OutlinedTextField(
                    value = clientId,
                    onValueChange = { clientId = it },
                    label = { Text("Client ID") },
                    supportingText = { Text("Unique identifier used in tg/1 envelopes & MQTT topics") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = deviceName,
                    onValueChange = { deviceName = it },
                    label = { Text("Device label on dashboard") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = stepGoal,
                    onValueChange = { stepGoal = it.filter(Char::isDigit) },
                    label = { Text("Daily step goal") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // Active Transports Multi-Select Connected Button Group
        item(key = "sec_transports") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Transports (protocol tg/1)",
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                ) {
                    val items = listOf(
                        Triple("MQTT", mqttEnabled) { v: Boolean -> mqttEnabled = v },
                        Triple("ntfy.sh", ntfyEnabled) { v: Boolean -> ntfyEnabled = v },
                        Triple("Raw TCP", tcpEnabled) { v: Boolean -> tcpEnabled = v },
                    )
                    items.forEachIndexed { idx, (label, checked, onChange) ->
                        val shapes = when (idx) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            items.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        }
                        FilledTonalToggleButton(
                            checked = checked,
                            onCheckedChange = onChange,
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

        // MQTT Config Card
        item(key = "sec_mqtt") {
            AnimatedVisibility(
                visible = mqttEnabled,
                enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
                exit = shrinkVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeOut(MaterialTheme.motionScheme.defaultEffectsSpec()),
            ) {
                SettingsCard(title = "MQTT 3.1.1") {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = mqttHost,
                            onValueChange = { mqttHost = it },
                            label = { Text("Host") },
                            singleLine = true,
                            modifier = Modifier.weight(2f),
                        )
                        OutlinedTextField(
                            value = mqttPort,
                            onValueChange = { mqttPort = it.filter(Char::isDigit) },
                            label = { Text("Port") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    OutlinedTextField(
                        value = mqttUser,
                        onValueChange = { mqttUser = it },
                        label = { Text("Username") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = mqttPass,
                        onValueChange = { mqttPass = it },
                        label = { Text("Password") },
                        singleLine = true,
                        visualTransformation = if (showMqttPass) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showMqttPass = !showMqttPass }) {
                                Icon(
                                    imageVector = if (showMqttPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Toggle password visibility",
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = mqttPrefix,
                        onValueChange = { mqttPrefix = it },
                        label = { Text("Topic prefix") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    SwitchRow("TLS encryption (port 8883 / 443)", mqttTls) { mqttTls = it }
                    SwitchRow("WebSocket transport (/mqtt)", mqttWs) { mqttWs = it }
                }
            }
        }

        // ntfy.sh Config Card
        item(key = "sec_ntfy") {
            AnimatedVisibility(
                visible = ntfyEnabled,
                enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
                exit = shrinkVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeOut(MaterialTheme.motionScheme.defaultEffectsSpec()),
            ) {
                SettingsCard(title = "ntfy.sh transport") {
                    OutlinedTextField(
                        value = ntfyUrl,
                        onValueChange = { ntfyUrl = it },
                        label = { Text("Server URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = ntfyTopic,
                        onValueChange = { ntfyTopic = it },
                        label = { Text("Base topic (-up / -down)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = ntfyToken,
                        onValueChange = { ntfyToken = it },
                        label = { Text("Bearer token (optional)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // TCP Config Card
        item(key = "sec_tcp") {
            AnimatedVisibility(
                visible = tcpEnabled,
                enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
                exit = shrinkVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeOut(MaterialTheme.motionScheme.defaultEffectsSpec()),
            ) {
                SettingsCard(title = "Raw TCP (+TLS)") {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = tcpHost,
                            onValueChange = { tcpHost = it },
                            label = { Text("Host") },
                            singleLine = true,
                            modifier = Modifier.weight(2f),
                        )
                        OutlinedTextField(
                            value = tcpPort,
                            onValueChange = { tcpPort = it.filter(Char::isDigit) },
                            label = { Text("Port") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    SwitchRow("TLS socket (port 9443)", tcpTls) { tcpTls = it }
                }
            }
        }

        // Sync Interval & GadgetBridge Trigger Card
        item(key = "sec_schedule") {
            SettingsCard(title = "Auto-sync & GadgetBridge trigger") {
                Text("Screen on")
                IntervalButtons(listOf(1 to "1m", 2 to "2m", 5 to "5m", 15 to "15m", 30 to "30m"), intervalMin) {
                    intervalMin = it
                }
                Text("Screen off")
                IntervalButtons(listOf(0 to "Same", 10 to "10m", 20 to "20m", 30 to "30m"), screenOffMin) {
                    screenOffMin = it
                }
                Text(
                    "Same uses the screen-on interval. Android may delay background sync.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SwitchRow("Wake GadgetBridge on sync (ACTIVITY_SYNC)", wakeGbEnabled) { wakeGbEnabled = it }
                Text(
                    text = "Sends ACTIVITY_SYNC to official GadgetBridge every interval and pushes immediately when ACTIVITY_SYNC_FINISH arrives. Enable Intent API in GadgetBridge Settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = onResetCursors,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Reset incremental cursors")
                }
            }
        }

        // Background survival & OEM protection card
        item(key = "sec_survival") {
            SettingsCard(title = "Background reliability (${survival.manufacturerLabel})") {
                Text(
                    text = buildString {
                        append("Battery optimization: ")
                        append(if (survival.batteryOptimizationIgnored) "Unrestricted (OK)" else "Restricted!")
                        append(" · Notifications: ")
                        append(if (survival.notificationsGranted) "Allowed" else "Missing")
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = survival.oemHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = onOpenBackgroundSetup,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Configure background & autostart")
                }
            }
        }

        // E2E & TOFU Security Card
        item(key = "sec_e2e") {
            SettingsCard(title = "E2E encryption & TOFU") {
                SwitchRow("X25519 + AES-256-GCM", e2eEnabled) { e2eEnabled = it }

                FingerprintBox(label = "Client fingerprint", value = clientFp)
                FingerprintBox(label = "Pinned server fingerprint", value = serverFp ?: "Not pinned yet (Trust On First Use)")

                OutlinedButton(
                    onClick = { confirmResetTofu = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Reset server TOFU pin")
                }
            }
        }

        // Save Action (single high-emphasis Filled button on Settings)
        item(key = "sec_actions") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        HcPrefs.setClientId(ctx, clientId)
                        HcPrefs.setDeviceName(ctx, deviceName)
                        HcPrefs.setDailyStepGoal(ctx, stepGoal.toIntOrNull() ?: HcPrefs.DEFAULT_STEP_GOAL)
                        HcPrefs.setMqttEnabled(ctx, mqttEnabled)
                        HcPrefs.setMqttHost(ctx, mqttHost)
                        HcPrefs.setMqttPort(ctx, mqttPort.toIntOrNull() ?: HcPrefs.DEFAULT_MQTT_PORT)
                        HcPrefs.setMqttUsername(ctx, mqttUser)
                        HcPrefs.setMqttPassword(ctx, mqttPass)
                        HcPrefs.setMqttPrefix(ctx, mqttPrefix)
                        HcPrefs.setMqttTls(ctx, mqttTls)
                        HcPrefs.setMqttWs(ctx, mqttWs)
                        HcPrefs.setNtfyEnabled(ctx, ntfyEnabled)
                        HcPrefs.setNtfyUrl(ctx, ntfyUrl)
                        HcPrefs.setNtfyTopic(ctx, ntfyTopic)
                        HcPrefs.setNtfyToken(ctx, ntfyToken)
                        HcPrefs.setTcpEnabled(ctx, tcpEnabled)
                        HcPrefs.setTcpHost(ctx, tcpHost)
                        HcPrefs.setTcpPort(ctx, tcpPort.toIntOrNull() ?: HcPrefs.DEFAULT_TCP_PORT)
                        HcPrefs.setTcpTls(ctx, tcpTls)
                        HcPrefs.setScreenOffMinutes(ctx, screenOffMin)
                        HcPrefs.setIntervalMinutes(ctx, intervalMin)
                        HcPrefs.setWakeGadgetBridgeEnabled(ctx, wakeGbEnabled)
                        HcPrefs.setE2eEnabled(ctx, e2eEnabled)
                        onSavedAndReconnect(HcPrefs.getClientId(ctx))
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Save & reconnect", style = MaterialTheme.typography.labelLargeEmphasized)
                }

                TextButton(
                    onClick = {
                        clientId = HcPrefs.DEFAULT_CLIENT_ID
                        deviceName = HcPrefs.DEFAULT_DEVICE_NAME
                        stepGoal = HcPrefs.DEFAULT_STEP_GOAL.toString()
                        mqttEnabled = true
                        mqttHost = HcPrefs.DEFAULT_MQTT_HOST
                        mqttPort = HcPrefs.DEFAULT_MQTT_PORT.toString()
                        mqttUser = HcPrefs.DEFAULT_MQTT_USER
                        mqttPass = HcPrefs.DEFAULT_MQTT_PASS
                        mqttPrefix = HcPrefs.DEFAULT_MQTT_PREFIX
                        mqttTls = true
                        mqttWs = false
                        ntfyEnabled = false
                        tcpEnabled = false
                        tcpHost = HcPrefs.DEFAULT_TCP_HOST
                        tcpPort = HcPrefs.DEFAULT_TCP_PORT.toString()
                        tcpTls = true
                        screenOffMin = HcPrefs.DEFAULT_SCREEN_OFF_MIN
                        intervalMin = HcPrefs.DEFAULT_INTERVAL_MIN
                        wakeGbEnabled = HcPrefs.DEFAULT_WAKE_GB
                        e2eEnabled = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Restore defaults")
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    // Outer 24dp, padding 16dp -> inner 8dp
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmallEmphasized,
                color = MaterialTheme.colorScheme.primary,
            )
            content()
        }
    }
}

@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun FingerprintBox(label: String, value: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp), // optical inner radius = 24 - 16
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}


@Composable
private fun IntervalButtons(presets: List<Pair<Int, String>>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        presets.forEachIndexed { idx, (mins, label) ->
            val checked = selected == mins
            val shapes = when (idx) {
                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                presets.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            FilledTonalToggleButton(
                checked = checked,
                onCheckedChange = { if (it) onSelect(mins) },
                contentPadding = PaddingValues(horizontal = 2.dp),
                modifier = Modifier.weight(1f),
                shapes = shapes,
            ) {
                Text(
                    text = label,
                    style = if (checked) MaterialTheme.typography.labelLargeEmphasized else MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                )
            }
        }
    }
}
