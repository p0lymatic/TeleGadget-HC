package ru.plmtc.telegadget.hc

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.core.content.ContextCompat
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import ru.plmtc.telegadget.hc.ui.BackgroundSurvivalSheet
import ru.plmtc.telegadget.hc.ui.HealthDataScreen
import ru.plmtc.telegadget.hc.ui.OverviewScreen
import ru.plmtc.telegadget.hc.ui.SettingsScreen
import ru.plmtc.telegadget.hc.ui.theme.TeleGadgetExpressiveTheme

private enum class TopDestination(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    OVERVIEW("Overview", Icons.Filled.MonitorHeart, Icons.Outlined.MonitorHeart),
    HEALTH_DATA("Metrics", Icons.Filled.HealthAndSafety, Icons.Outlined.HealthAndSafety),
    SETTINGS("Settings", Icons.Filled.Tune, Icons.Outlined.Tune),
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TeleGadgetExpressiveTheme {
                TeleGadgetHcApp()
            }
        }
    }
}

@Composable
private fun TeleGadgetHcApp() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val serviceState by HcSyncService.state.collectAsState()

    var currentDest by rememberSaveable { mutableStateOf(TopDestination.OVERVIEW) }
    var clientId by remember { mutableStateOf(HcPrefs.getClientId(ctx)) }
    var stepGoal by remember { mutableIntStateOf(HcPrefs.getDailyStepGoal(ctx)) }
    var lookbackHours by remember { mutableIntStateOf(HcPrefs.getLookbackHours(ctx)) }
    var enabledCategories by remember { mutableStateOf(HcPrefs.getEnabledCategoryIds(ctx)) }
    var survivalStatus by remember { mutableStateOf(BackgroundSurvivalHelper.getStatus(ctx)) }
    var showBackgroundSheet by rememberSaveable {
        mutableStateOf(
            !HcPrefs.isBackgroundOnboardingDone(ctx) ||
                !BackgroundSurvivalHelper.isBatteryOptimizationIgnored(ctx)
        )
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                survivalStatus = BackgroundSurvivalHelper.getStatus(ctx)
                scope.launch(Dispatchers.IO) { HcSyncService.refreshLocalPreview(ctx) }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        survivalStatus = BackgroundSurvivalHelper.getStatus(ctx)
    }

    val hcPermissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract(),
    ) { granted ->
        scope.launch(Dispatchers.IO) {
            HcSyncService.refreshLocalPreview(ctx)
        }
        scope.launch {
            snackbarHostState.showSnackbar("Granted ${granted.size} Health Connect permissions")
        }
    }

    fun requestHcPermissions() {
        val perms = HealthConnectReader.getRequestablePermissions(ctx)
        if (perms.isEmpty()) {
            scope.launch { snackbarHostState.showSnackbar("Health Connect is not available on this device") }
        } else {
            hcPermissionLauncher.launch(perms)
        }
    }

    fun openHealthConnectApp() {
        val intent = runCatching {
            Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)
        }.getOrNull()
        val launched = intent != null && runCatching { ctx.startActivity(intent); true }.getOrDefault(false)
        if (!launched) {
            runCatching {
                ctx.startActivity(
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("market://details?id=com.google.android.apps.healthdata"),
                    )
                )
            }
        }
    }

    fun ensureNotifPermissionAndStart(action: String, fullHours: Int? = null) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        HcSyncService.startService(ctx, action, fullHours)
    }

    LaunchedEffect(Unit) {
        scope.launch(Dispatchers.IO) {
            HcSyncService.refreshLocalPreview(ctx)
        }
        if (HcPrefs.isServiceEnabled(ctx) && !serviceState.running) {
            HcSyncService.startService(ctx, HcSyncService.ACTION_START)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            // M3 Expressive Flexible Navigation Bar (ShortNavigationBar)
            ShortNavigationBar {
                TopDestination.entries.forEach { dest ->
                    val selected = currentDest == dest
                    ShortNavigationBarItem(
                        selected = selected,
                        onClick = { currentDest = dest },
                        icon = {
                            Icon(
                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                contentDescription = dest.label,
                            )
                        },
                        label = {
                            Text(
                                text = dest.label,
                                style = if (selected) {
                                    MaterialTheme.typography.labelMediumEmphasized
                                } else {
                                    MaterialTheme.typography.labelMedium
                                },
                            )
                        },
                    )
                }
            }
        },
    ) { innerPadding ->
        Crossfade(
            targetState = currentDest,
            animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
            label = "navCrossfade",
        ) { dest ->
            when (dest) {
                TopDestination.OVERVIEW -> OverviewScreen(
                    state = serviceState,
                    survival = survivalStatus,
                    clientId = clientId,
                    stepGoal = stepGoal,
                    onStartOrSync = {
                        val action = if (serviceState.running) HcSyncService.ACTION_SYNC_NOW else HcSyncService.ACTION_START
                        ensureNotifPermissionAndStart(action)
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (serviceState.running) "Syncing Health Connect…" else "Starting TeleGadget bridge…"
                            )
                        }
                    },
                    onSyncFull = { hrs ->
                        ensureNotifPermissionAndStart(HcSyncService.ACTION_SYNC_FULL, hrs)
                        scope.launch { snackbarHostState.showSnackbar("Full sync (${hrs}h) started") }
                    },
                    onReconnect = {
                        ensureNotifPermissionAndStart(HcSyncService.ACTION_RECONNECT)
                        scope.launch { snackbarHostState.showSnackbar("Reconnecting transports…") }
                    },
                    onStop = {
                        HcSyncService.startService(ctx, HcSyncService.ACTION_STOP)
                        scope.launch { snackbarHostState.showSnackbar("Bridge stopped") }
                    },
                    onGrantPermissions = { requestHcPermissions() },
                    onOpenHealthConnect = { openHealthConnectApp() },
                    onOpenBackgroundSetup = { showBackgroundSheet = true },
                    onRefreshLocal = {
                        scope.launch(Dispatchers.IO) { HcSyncService.refreshLocalPreview(ctx) }
                        scope.launch { snackbarHostState.showSnackbar("Refreshed local Health Connect data") }
                    },
                    contentPadding = innerPadding,
                )

                TopDestination.HEALTH_DATA -> HealthDataScreen(
                    state = serviceState,
                    lookbackHours = lookbackHours,
                    enabledCategoryIds = enabledCategories,
                    onLookbackChange = { hrs ->
                        lookbackHours = hrs
                        HcPrefs.setLookbackHours(ctx, hrs)
                        scope.launch(Dispatchers.IO) { HcSyncService.refreshLocalPreview(ctx) }
                    },
                    onToggleCategory = { id, enabled ->
                        HcPrefs.setCategoryEnabled(ctx, id, enabled)
                        enabledCategories = HcPrefs.getEnabledCategoryIds(ctx)
                    },
                    onGrantPermissions = { requestHcPermissions() },
                    onRefreshLocal = {
                        scope.launch(Dispatchers.IO) { HcSyncService.refreshLocalPreview(ctx) }
                    },
                    contentPadding = innerPadding,
                )

                TopDestination.SETTINGS -> SettingsScreen(
                    survival = survivalStatus,
                    onOpenBackgroundSetup = { showBackgroundSheet = true },
                    onSavedAndReconnect = { newCid ->
                        clientId = newCid
                        stepGoal = HcPrefs.getDailyStepGoal(ctx)
                        ensureNotifPermissionAndStart(HcSyncService.ACTION_RECONNECT)
                        scope.launch { snackbarHostState.showSnackbar("Saved & reconnecting ($newCid)") }
                    },
                    onResetTofu = {
                        if (serviceState.running) {
                            ensureNotifPermissionAndStart(HcSyncService.ACTION_RECONNECT)
                        }
                        scope.launch { snackbarHostState.showSnackbar("Server TOFU pin cleared") }
                    },
                    onResetCursors = {
                        HcPrefs.resetAllCursors(ctx)
                        scope.launch { snackbarHostState.showSnackbar("Incremental sync cursors reset") }
                    },
                    contentPadding = innerPadding,
                )
            }
        }

        if (showBackgroundSheet) {
            val hcGrantedCount = HcCategory.entries.count { it.permission in serviceState.grantedPermissions }
            BackgroundSurvivalSheet(
                survival = survivalStatus,
                hcGrantedCount = hcGrantedCount,
                hcTotalCount = HcCategory.entries.size,
                onRequestNotifications = {
                    if (Build.VERSION.SDK_INT >= 33) {
                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        BackgroundSurvivalHelper.openAppDetailsSettings(ctx)
                    }
                },
                onRequestBatteryIgnore = {
                    BackgroundSurvivalHelper.requestIgnoreBatteryOptimizations(ctx)
                },
                onOpenOemAutostart = {
                    BackgroundSurvivalHelper.openOemBackgroundSettings(ctx)
                },
                onOpenAppSettings = {
                    BackgroundSurvivalHelper.openAppDetailsSettings(ctx)
                },
                onRequestHealthConnect = {
                    requestHcPermissions()
                },
                onDismiss = {
                    HcPrefs.setBackgroundOnboardingDone(ctx, true)
                    showBackgroundSheet = false
                    survivalStatus = BackgroundSurvivalHelper.getStatus(ctx)
                },
            )
        }
    }
}
