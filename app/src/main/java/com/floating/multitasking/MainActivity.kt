package com.floating.multitasking

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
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
import com.floating.multitasking.permissions.OverlayPermissionChecker
import com.floating.multitasking.services.FloatingServiceController
import com.floating.multitasking.services.StartFloatingResult
import com.floating.multitasking.ui.drawer.AppDrawerScreen
import com.floating.multitasking.ui.drawer.AppDrawerViewModel
import com.floating.multitasking.ui.drawer.AppDrawerViewModelFactory
import com.floating.multitasking.ui.theme.FloatTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope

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
                var drawerOpen by rememberSaveable { mutableStateOf(false) }
                BackHandler(enabled = drawerOpen) { drawerOpen = false }
                if (drawerOpen) {
                    AppDrawerScreen(viewModel = drawerViewModel, onBack = { drawerOpen = false })
                } else {
                    FloatDashboard(
                        onOpenDrawer = { drawerOpen = true },
                        onOpenOverlaySettings = {
                            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatDashboard(
    onOpenDrawer: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val preferencesRepository = remember(context) {
        FloatingPreferencesRepository(FloatDataStore.get(context.applicationContext))
    }
    val preferences by preferencesRepository.preferences.collectAsState(initial = FloatingPreferences())
    val serviceState by FloatingServiceController.state.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    var overlayAllowed by remember(context) { mutableStateOf(OverlayPermissionChecker.isGranted(context)) }
    var actionMessage by remember { mutableStateOf<String?>(null) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* Starting a foreground service remains possible; OS still surfaces it in task manager. */ }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                overlayAllowed = OverlayPermissionChecker.isGranted(context)
                if (!overlayAllowed && FloatingServiceController.isRunning(context)) {
                    FloatingServiceController.stop(context)
                } else {
                    FloatingServiceController.isRunning(context)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val dark = isSystemInDarkTheme()
    val mutedText = if (dark) Color(0xFFB5B8C2) else Color(0xFF5D626F)
    val accent = if (dark) Color(0xFFA99AE8) else Color(0xFF6955A8)
    val serviceRunning = serviceState == FloatingServiceState.RUNNING ||
        serviceState == FloatingServiceState.STARTING || serviceState == FloatingServiceState.STOPPING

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
                Text(if (serviceRunning) "●" else "○", color = if (serviceRunning) Color(0xFF69B786) else mutedText, fontSize = 25.sp)
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("FLOATING CONTROLS", style = MaterialTheme.typography.labelMedium, color = accent)
                    Text(
                        when (serviceState) {
                            FloatingServiceState.RUNNING -> "Floating service is active"
                            FloatingServiceState.STARTING -> "Starting floating controls…"
                            FloatingServiceState.STOPPING -> "Stopping floating controls…"
                            FloatingServiceState.STOPPED -> "Floating service is off"
                        },
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        "A movable app-launcher bubble stays above other apps while FLOAT is active. Android may stop background work; the persistent notification has a stop action.",
                        color = mutedText,
                    )
                    Button(
                        onClick = {
                            if (!overlayAllowed) {
                                onOpenOverlaySettings()
                            } else {
                                val result = FloatingServiceController.start(context)
                                actionMessage = when (result) {
                                    StartFloatingResult.START_REQUESTED -> "Starting FLOAT controls."
                                    StartFloatingResult.ALREADY_RUNNING -> "FLOAT is already active."
                                    StartFloatingResult.OVERLAY_PERMISSION_REQUIRED -> "Grant overlay access, then return and tap Start."
                                    StartFloatingResult.START_NOT_ALLOWED -> "Android did not allow the service to start. Open FLOAT and try again."
                                }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                        },
                        enabled = !serviceRunning,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (overlayAllowed) "Start floating controls" else "Grant overlay access")
                    }
                    TextButton(onClick = onOpenOverlaySettings, modifier = Modifier.fillMaxWidth()) {
                        Text("OVERLAY PERMISSION SETTINGS")
                    }
                    if (serviceRunning) {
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
                        TextButton(
                            onClick = {
                                FloatingServiceController.stop(context)
                                actionMessage = "FLOAT controls stopped."
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("STOP FLOAT") }
                    }
                    if (!overlayAllowed) {
                        Text("Overlay access is off. FLOAT will not start until you enable ‘Display over other apps’ and return here.", color = mutedText)
                    }
                    actionMessage?.let { Text(it, color = accent) }
                }
            }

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
                    Text("Changes are stored on this device. A running bubble updates size and opacity immediately.", color = mutedText, style = MaterialTheme.typography.bodySmall)
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("QUICK ACCESS", style = MaterialTheme.typography.labelMedium, color = accent)
                    Text("App drawer", style = MaterialTheme.typography.titleMedium)
                    Text("Browse installed apps, manage favorites, and launch apps from FLOAT.", color = mutedText)
                    TextButton(onClick = onOpenDrawer, modifier = Modifier.align(Alignment.End)) { Text("OPEN DRAWER") }
                }
            }

            Text("DEVICE STATUS", style = MaterialTheme.typography.labelMedium, color = accent)
            StatusCard("Overlay access", if (overlayAllowed) "Granted" else "Not granted", mutedText)
            StatusCard("Floating service", serviceState.name.lowercase().replaceFirstChar(Char::uppercase), mutedText)
            StatusCard("Accessibility", "Not used", mutedText)
            StatusCard("PiP", "Controlled by each app and Android", mutedText)
            Spacer(Modifier.height(8.dp))
            Text("FLOAT launches apps normally; it does not capture screens, force picture-in-picture, or guarantee uninterrupted background execution.", color = mutedText, style = MaterialTheme.typography.bodySmall)
        }
    }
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
