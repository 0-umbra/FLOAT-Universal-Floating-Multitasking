package com.floating.multitasking

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.floating.multitasking.data.apps.AndroidInstalledAppsRepository
import com.floating.multitasking.data.preferences.DataStoreFavoritesRepository
import com.floating.multitasking.data.preferences.DataStoreRecentAppsRepository
import com.floating.multitasking.data.preferences.FloatDataStore
import com.floating.multitasking.ui.drawer.AppDrawerScreen
import com.floating.multitasking.ui.drawer.AppDrawerViewModel
import com.floating.multitasking.ui.drawer.AppDrawerViewModelFactory
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.floating.multitasking.ui.theme.FloatTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            FloatTheme {
                val appContext = applicationContext
                val viewModelFactory = remember(appContext) {
                    val dataStore = FloatDataStore.get(appContext)
                    AppDrawerViewModelFactory(
                        installedAppsRepository = AndroidInstalledAppsRepository(appContext),
                        favoritesRepository = DataStoreFavoritesRepository(dataStore),
                        recentAppsRepository = DataStoreRecentAppsRepository(dataStore),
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
                            startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:$packageName"),
                                ),
                            )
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
    var overlayAllowed by remember(context) { mutableStateOf(Settings.canDrawOverlays(context)) }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                overlayAllowed = Settings.canDrawOverlays(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val dark = isSystemInDarkTheme()
    val mutedText = if (dark) Color(0xFFB5B8C2) else Color(0xFF5D626F)
    val accent = if (dark) Color(0xFFA99AE8) else Color(0xFF6955A8)

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("FLOAT", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = accent)
                    Text("Your apps, one tap away.", color = mutedText)
                }
                Text("●", color = Color(0xFF83A6C9), fontSize = 25.sp)
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(24.dp),
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("FLOATING CONTROLS", style = MaterialTheme.typography.labelMedium, color = accent)
                    Text("Floating service is off", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "The overlay service is not enabled yet. When available, Android requires your explicit overlay permission and a persistent notification.",
                        color = mutedText,
                    )
                    Button(onClick = onOpenOverlaySettings, modifier = Modifier.fillMaxWidth()) {
                        Text(if (overlayAllowed) "Overlay permission granted" else "Review overlay permission")
                    }
                }
            }

            Text("QUICK ACCESS", style = MaterialTheme.typography.labelMedium, color = accent)
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(22.dp),
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("App drawer", style = MaterialTheme.typography.titleMedium)
                    Text("Browse and launch installed apps from FLOAT.", color = mutedText)
                    TextButton(onClick = onOpenDrawer, modifier = Modifier.align(Alignment.End)) {
                        Text("OPEN DRAWER")
                    }
                }
            }

            Text("DEVICE STATUS", style = MaterialTheme.typography.labelMedium, color = accent)
            StatusCard("Overlay access", if (overlayAllowed) "Granted" else "Not granted", mutedText)
            StatusCard("Accessibility", "Optional · not included yet", mutedText)
            StatusCard("PiP compatibility", "Per-app checks not implemented; cannot force PiP", mutedText)

            Spacer(Modifier.height(8.dp))
            Text(
                "FLOAT launches apps normally. Native Picture-in-Picture is controlled by each app and Android.",
                color = mutedText,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun StatusCard(title: String, value: String, mutedText: Color) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.width(10.dp))
            Text(value, color = mutedText, style = MaterialTheme.typography.bodySmall)
        }
    }
}
