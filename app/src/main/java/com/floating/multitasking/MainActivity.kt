package com.floating.multitasking

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.floating.multitasking.data.apps.AndroidInstalledAppsRepository
import com.floating.multitasking.data.preferences.DataStoreFavoritesRepository
import com.floating.multitasking.data.preferences.DataStoreRecentAppsRepository
import com.floating.multitasking.data.preferences.FloatDataStore
import com.floating.multitasking.data.preferences.FloatingPreferencesRepository
import com.floating.multitasking.domain.model.FloatingPreferences
import com.floating.multitasking.domain.overlay.FloatingServiceState
import com.floating.multitasking.notifications.CompatibilityNotificationShortcuts
import com.floating.multitasking.notifications.NotificationShortcutResult
import com.floating.multitasking.permissions.OverlayCapabilityDetector
import com.floating.multitasking.permissions.OverlayCompatibilityPreference
import com.floating.multitasking.permissions.OverlayPermissionSettingsLauncher
import com.floating.multitasking.permissions.OverlaySettingsLaunchResult
import com.floating.multitasking.services.FloatingServiceController
import com.floating.multitasking.services.StartFloatingResult
import com.floating.multitasking.ui.dashboard.CompatibilityQuickLaunchCard
import com.floating.multitasking.ui.drawer.AppDrawerScreen
import com.floating.multitasking.ui.drawer.AppDrawerViewModel
import com.floating.multitasking.ui.drawer.AppDrawerViewModelFactory
import com.floating.multitasking.ui.diagnostics.MultitaskingDiagnosticsScreen
import com.floating.multitasking.ui.theme.FloatTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            FloatTheme {
                val appContext = applicationContext
                val store = remember(appContext) { FloatDataStore.get(appContext) }
                val viewModelFactory = remember(appContext, store) {
                    AppDrawerViewModelFactory(
                        installedAppsRepository = AndroidInstalledAppsRepository(appContext),
                        favoritesRepository = DataStoreFavoritesRepository(store),
                        recentAppsRepository = DataStoreRecentAppsRepository(store),
                    )
                }
                val drawerViewModel: AppDrawerViewModel = viewModel(factory = viewModelFactory)
                var drawerOpen by rememberSaveable {
                    mutableStateOf(this@MainActivity.intent.getBooleanExtra(EXTRA_OPEN_DRAWER, false))
                }
                var diagnosticsOpen by rememberSaveable { mutableStateOf(false) }
                var diagnosticsRefresh by rememberSaveable { mutableStateOf(0) }
                BackHandler(enabled = drawerOpen || diagnosticsOpen) {
                    if (drawerOpen) drawerOpen = false else diagnosticsOpen = false
                }
                when {
                    drawerOpen -> AppDrawerScreen(viewModel = drawerViewModel, onBack = { drawerOpen = false })
                    diagnosticsOpen -> MultitaskingDiagnosticsScreen(
                        activity = this@MainActivity,
                        onBack = { diagnosticsOpen = false },
                        refreshToken = diagnosticsRefresh,
                        onRefresh = { diagnosticsRefresh += 1 },
                    )
                    else -> FloatDashboard(
                        onOpenDrawer = { drawerOpen = true },
                        onOpenDiagnostics = { diagnosticsOpen = true },
                        onOpenOverlaySettings = { OverlayPermissionSettingsLauncher.open(this@MainActivity) },
                    )
                }
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_DRAWER = "com.float.multitasking.extra.OPEN_DRAWER"
    }
}

@Composable
private fun FloatDashboard(
    onOpenDrawer: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenOverlaySettings: () -> OverlaySettingsLaunchResult,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val preferencesRepository = remember(context) {
        FloatingPreferencesRepository(FloatDataStore.get(context.applicationContext))
    }
    val compatibilityPreference = remember(context) { OverlayCompatibilityPreference(context) }
    val preferences by preferencesRepository.preferences.collectAsState(initial = FloatingPreferences())
    val serviceState by FloatingServiceController.state.collectAsState()
    var userReportedMissingControl by remember(context) {
        mutableStateOf(compatibilityPreference.userReportedMissingControl())
    }
    var overlaySnapshot by remember(context, userReportedMissingControl) {
        mutableStateOf(
            OverlayCapabilityDetector(
                context,
                userReportedMissingControl,
                compatibilityPreference.settingsActionPreviouslyOpened(),
            ).detectSnapshot(),
        )
    }
    var actionMessage by remember { mutableStateOf<String?>(null) }
    var requestNotificationAfterPermission by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val shouldPublish = requestNotificationAfterPermission
        requestNotificationAfterPermission = false
        actionMessage = when {
            !shouldPublish -> actionMessage
            granted -> publishCompatibilityShortcuts(context)
            else -> "Notification permission was not granted; use FLOAT's on-screen quick-launch buttons instead."
        }
    }

    DisposableEffect(lifecycleOwner, context, compatibilityPreference, userReportedMissingControl) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                overlaySnapshot = OverlayCapabilityDetector(
                    context,
                    compatibilityPreference.userReportedMissingControl(),
                    compatibilityPreference.settingsActionPreviouslyOpened(),
                ).detectSnapshot()
                userReportedMissingControl = compatibilityPreference.userReportedMissingControl()
                if (overlaySnapshot.capability != com.floating.multitasking.domain.overlay.OverlayCapability.OVERLAY_AVAILABLE &&
                    FloatingServiceController.isRunning(context)
                ) {
                    FloatingServiceController.stop(context)
                } else {
                    FloatingServiceController.isRunning(context)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val capability = overlaySnapshot.capability
    val dark = isSystemInDarkTheme()
    val mutedText = if (dark) Color(0xFFB5B8C2) else Color(0xFF5D626F)
    val accent = if (dark) Color(0xFFA99AE8) else Color(0xFF6955A8)
    val serviceRunning = serviceState == FloatingServiceState.RUNNING ||
        serviceState == FloatingServiceState.STARTING || serviceState == FloatingServiceState.STOPPING
    val serviceActive = serviceState == FloatingServiceState.RUNNING
    val fullMode = capability == com.floating.multitasking.domain.overlay.OverlayCapability.OVERLAY_AVAILABLE

    val openSettingsAndReport: () -> Unit = {
        val launchResult = onOpenOverlaySettings()
        if (launchResult == OverlaySettingsLaunchResult.OPENED) {
            compatibilityPreference.markSettingsActionOpened()
        } else {
            compatibilityPreference.clearSettingsActionOpened()
        }
        overlaySnapshot = OverlayCapabilityDetector(
            context,
            compatibilityPreference.userReportedMissingControl(),
            compatibilityPreference.settingsActionPreviouslyOpened(),
        ).detectSnapshot()
        actionMessage = when (launchResult) {
            OverlaySettingsLaunchResult.OPENED -> "Settings opened. FLOAT will re-check Settings.canDrawOverlays when you return; opening the page does not grant access."
            OverlaySettingsLaunchResult.NO_SETTINGS_ACTIVITY -> "Android did not provide the per-app overlay settings activity. FLOAT stays in Compatibility Mode."
            OverlaySettingsLaunchResult.SECURITY_DENIED -> "Android denied access to overlay settings. FLOAT stays in Compatibility Mode."
            OverlaySettingsLaunchResult.FAILED -> "Could not open overlay settings. FLOAT stays in Compatibility Mode."
        }
    }

    val addNotificationShortcuts: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestNotificationAfterPermission = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            actionMessage = publishCompatibilityShortcuts(context)
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("FLOAT", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = accent)
                    Text("Your apps, one tap away.", color = mutedText)
                }
                Text(if (serviceActive && fullMode) "●" else "○", color = if (serviceActive && fullMode) Color(0xFF69B786) else mutedText, fontSize = 25.sp)
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("OVERLAY CAPABILITY", style = MaterialTheme.typography.labelMedium, color = accent)
                    Text(capabilityTitle(capability), style = MaterialTheme.typography.titleLarge)
                    Text(capabilityDescription(capability), color = mutedText)
                    Text("Device · ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})", color = mutedText, style = MaterialTheme.typography.bodySmall)
                    Text("Settings.canDrawOverlays · ${overlaySnapshot.canDrawOverlays?.toString() ?: "unknown"}", color = mutedText, style = MaterialTheme.typography.bodySmall)
                    Text("Overlay Settings action handler · ${overlaySnapshot.settingsRouteAvailable?.let { if (it) "found" else "not found" } ?: "unknown"}", color = mutedText, style = MaterialTheme.typography.bodySmall)
                    Text("Settings action opened before · ${overlaySnapshot.settingsActionPreviouslyOpened}", color = mutedText, style = MaterialTheme.typography.bodySmall)

                    when (capability) {
                        com.floating.multitasking.domain.overlay.OverlayCapability.OVERLAY_AVAILABLE -> {
                            Button(
                                onClick = {
                                    actionMessage = when (FloatingServiceController.start(context)) {
                                        StartFloatingResult.START_REQUESTED -> "Starting FLOAT. The bubble appears only after Android accepts the overlay window."
                                        StartFloatingResult.ALREADY_RUNNING -> "FLOAT service is already running."
                                        StartFloatingResult.OVERLAY_PERMISSION_REQUIRED -> "Android reports overlay access is not granted. Recheck permission settings."
                                        StartFloatingResult.START_NOT_ALLOWED -> "Android did not allow the foreground service to start. Open FLOAT and try again."
                                    }
                                },
                                enabled = !serviceRunning,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    when (serviceState) {
                                        FloatingServiceState.RUNNING -> "FLOATING MODE RUNNING"
                                        FloatingServiceState.STARTING -> "FLOATING MODE STARTING…"
                                        FloatingServiceState.STOPPING -> "FLOATING MODE STOPPING…"
                                        FloatingServiceState.STOPPED -> "START FULL FLOATING MODE"
                                    },
                                )
                            }
                        }
                        com.floating.multitasking.domain.overlay.OverlayCapability.OVERLAY_PERMISSION_REQUIRED -> {
                            Button(onClick = openSettingsAndReport, modifier = Modifier.fillMaxWidth()) {
                                Text("OPEN OVERLAY PERMISSION SETTINGS")
                            }
                            TextButton(
                                onClick = {
                                    compatibilityPreference.markControlUnavailable()
                                    userReportedMissingControl = true
                                    overlaySnapshot = OverlayCapabilityDetector(context, true).detectSnapshot()
                                    actionMessage = "Compatibility Mode selected. FLOAT will not create an overlay bubble on this device."
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("I cannot find this permission on my device") }
                        }
                        com.floating.multitasking.domain.overlay.OverlayCapability.OVERLAY_UNAVAILABLE -> {
                            Text("Compatibility Mode is active. FLOAT will not create a bubble or claim floating mode is running.", color = mutedText)
                            TextButton(onClick = {
                                compatibilityPreference.clearReport()
                                userReportedMissingControl = false
                                overlaySnapshot = OverlayCapabilityDetector(context, false).detectSnapshot()
                                openSettingsAndReport()
                            }, modifier = Modifier.fillMaxWidth()) { Text("RECHECK AND TRY OVERLAY SETTINGS") }
                        }
                        com.floating.multitasking.domain.overlay.OverlayCapability.OVERLAY_UNKNOWN -> {
                            Text("FLOAT cannot verify overlay permission on this system. Compatibility Mode remains active until Android's access is confirmed.", color = mutedText)
                            TextButton(onClick = openSettingsAndReport, modifier = Modifier.fillMaxWidth()) {
                                Text("TRY OVERLAY PERMISSION SETTINGS")
                            }
                        }
                    }
                    if (serviceRunning) {
                        Text("Service state · ${serviceState.name.lowercase().replaceFirstChar(Char::uppercase)}", color = mutedText)
                        if (fullMode) {
                            TextButton(
                                onClick = {
                                    if (preferences.bubbleVisible) {
                                        FloatingServiceController.hideBubble(context)
                                        actionMessage = "Bubble hidden. Use Show bubble to bring it back."
                                    } else {
                                        FloatingServiceController.showBubble(context)
                                        actionMessage = "Bubble shown."
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(if (preferences.bubbleVisible) "HIDE BUBBLE" else "SHOW BUBBLE") }
                        }
                        TextButton(
                            onClick = {
                                FloatingServiceController.stop(context)
                                actionMessage = "FLOAT service stopped."
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("STOP FLOAT") }
                    }
                    actionMessage?.let { Text(it, color = accent) }
                }
            }

            if (fullMode) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("BUBBLE SETTINGS", style = MaterialTheme.typography.labelMedium, color = accent)
                        Text("Size · ${preferences.bubbleSizeDp} dp")
                        Slider(
                            value = preferences.bubbleSizeDp.toFloat(),
                            onValueChange = { value -> coroutineScope.launch { preferencesRepository.setBubbleSize(value.toInt()) } },
                            valueRange = FloatingPreferences.MIN_BUBBLE_SIZE_DP.toFloat()..FloatingPreferences.MAX_BUBBLE_SIZE_DP.toFloat(),
                            steps = 7,
                        )
                        Text("Opacity · ${(preferences.bubbleOpacity * 100).toInt()}%")
                        Slider(
                            value = preferences.bubbleOpacity,
                            onValueChange = { value -> coroutineScope.launch { preferencesRepository.setBubbleOpacity(value) } },
                            valueRange = FloatingPreferences.MIN_BUBBLE_OPACITY..FloatingPreferences.MAX_BUBBLE_OPACITY,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Snap bubble to nearest screen edge", modifier = Modifier.weight(1f))
                            Switch(
                                checked = preferences.edgeSnappingEnabled,
                                onCheckedChange = { enabled -> coroutineScope.launch { preferencesRepository.setEdgeSnapping(enabled) } },
                            )
                        }
                        Text("Saved on this device. A running bubble applies size and opacity changes immediately.", color = mutedText, style = MaterialTheme.typography.bodySmall)
                    }
                }
            } else {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("COMPATIBILITY MODE", style = MaterialTheme.typography.labelMedium, color = accent)
                        Text("No floating window is shown in this mode.", style = MaterialTheme.typography.titleMedium)
                        Text("The app drawer, favorites, FLOAT-launched recents, and quick launch remain available. The current checks do not confirm a usable overlay grant path on this installation.", color = mutedText)
                        Button(onClick = addNotificationShortcuts, modifier = Modifier.fillMaxWidth()) {
                            Text("ADD NOTIFICATION QUICK-LAUNCH SHORTCUTS")
                        }
                        Text("Notification shortcuts are optional and depend on notification permission and device policy.", color = mutedText, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            CompatibilityQuickLaunchCard(mutedText = mutedText, accent = accent, onOpenDrawer = onOpenDrawer)

            Button(onClick = onOpenDiagnostics, modifier = Modifier.fillMaxWidth()) {
                Text("OPEN MULTITASKING DIAGNOSTICS")
            }
            Text("Read-only Android feature and app-metadata checks. This does not enable PiP or freeform windows.", color = mutedText, style = MaterialTheme.typography.bodySmall)

            Text("DEVICE STATUS", style = MaterialTheme.typography.labelMedium, color = accent)
            StatusCard("Overlay capability", capability.name.lowercase().replace('_', ' '), mutedText)
            StatusCard("Floating service", serviceState.name.lowercase().replaceFirstChar(Char::uppercase), mutedText)
            StatusCard("Accessibility", "Not used", mutedText)
            StatusCard("PiP", "Controlled by each app and Android", mutedText)
            Spacer(Modifier.height(8.dp))
            Text("FLOAT launches apps normally; compatibility mode does not embed other apps or imitate a floating window. Android and device-maker background rules may stop services.", color = mutedText, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun capabilityTitle(capability: com.floating.multitasking.domain.overlay.OverlayCapability): String = when (capability) {
    com.floating.multitasking.domain.overlay.OverlayCapability.OVERLAY_AVAILABLE -> "Full Floating Mode available"
    com.floating.multitasking.domain.overlay.OverlayCapability.OVERLAY_PERMISSION_REQUIRED -> "Overlay permission not granted"
    com.floating.multitasking.domain.overlay.OverlayCapability.OVERLAY_UNAVAILABLE -> "Overlay access unavailable · Compatibility Mode"
    com.floating.multitasking.domain.overlay.OverlayCapability.OVERLAY_UNKNOWN -> "Overlay access could not be verified · Compatibility Mode"
}

private fun capabilityDescription(capability: com.floating.multitasking.domain.overlay.OverlayCapability): String = when (capability) {
    com.floating.multitasking.domain.overlay.OverlayCapability.OVERLAY_AVAILABLE -> "Android currently reports Settings.canDrawOverlays as true. The service can be started by your tap while FLOAT is visible."
    com.floating.multitasking.domain.overlay.OverlayCapability.OVERLAY_PERMISSION_REQUIRED -> "Android reports access is not granted and a Settings handler exists for the overlay action. This does not prove that the handler shows a usable control on every firmware."
    com.floating.multitasking.domain.overlay.OverlayCapability.OVERLAY_UNAVAILABLE -> "The overlay Settings action did not resolve, or you reported that this firmware does not expose a usable overlay control. This is a limitation detected for this installation, not a claim about all Android Go devices."
    com.floating.multitasking.domain.overlay.OverlayCapability.OVERLAY_UNKNOWN -> "Android did not provide enough information to confirm overlay access. FLOAT will use Compatibility Mode unless the system reports access granted."
}

private fun publishCompatibilityShortcuts(context: android.content.Context): String = when (
    CompatibilityNotificationShortcuts.publish(context)
) {
    NotificationShortcutResult.PUBLISHED -> "FLOAT notification shortcuts added."
    NotificationShortcutResult.PERMISSION_REQUIRED -> "Android requires notification permission before adding shortcuts."
    NotificationShortcutResult.UNAVAILABLE -> "This device could not publish notification shortcuts; use the on-screen quick-launch controls."
}

@Composable
private fun StatusCard(title: String, value: String, mutedText: Color) {
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
        Row(modifier = Modifier.padding(horizontal = 18.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.width(10.dp))
            Text(value, color = mutedText, style = MaterialTheme.typography.bodySmall)
        }
    }
}
