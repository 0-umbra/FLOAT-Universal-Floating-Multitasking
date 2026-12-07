package com.floating.multitasking.ui.dashboard

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.floating.multitasking.data.apps.AndroidInstalledAppsRepository
import com.floating.multitasking.data.preferences.DataStoreFavoritesRepository
import com.floating.multitasking.data.preferences.DataStoreRecentAppsRepository
import com.floating.multitasking.data.preferences.FloatDataStore
import com.floating.multitasking.domain.FloatingPanelLauncher
import com.floating.multitasking.domain.model.AppInfo
import com.floating.multitasking.domain.model.AppLaunchResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun CompatibilityQuickLaunchCard(
    mutedText: Color,
    accent: Color,
    onOpenDrawer: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { FloatDataStore.get(context.applicationContext) }
    val installedAppsRepository = remember(context) { AndroidInstalledAppsRepository(context.applicationContext) }
    val favoritesRepository = remember(store) { DataStoreFavoritesRepository(store) }
    val recentsRepository = remember(store) { DataStoreRecentAppsRepository(store) }
    val launcher = remember(installedAppsRepository, recentsRepository) {
        FloatingPanelLauncher(installedAppsRepository, recentsRepository)
    }
    val favorites by favoritesRepository.favoritePackageNames.collectAsState(initial = emptySet())
    val recents by recentsRepository.recentApps.collectAsState(initial = emptyList())
    var apps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var loadFailed by remember { mutableStateOf(false) }

    LaunchedEffect(installedAppsRepository) {
        try {
            apps = withContext(Dispatchers.IO) { installedAppsRepository.loadLaunchableApps() }
            loadFailed = false
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            loadFailed = true
        }
    }
    val appByPackage = remember(apps) { apps.associateBy(AppInfo::packageName) }
    val quickApps = remember(appByPackage, favorites, recents) {
        (favorites.mapNotNull(appByPackage::get) + recents.mapNotNull { appByPackage[it.packageName] })
            .distinctBy(AppInfo::packageName)
            .take(MAX_QUICK_APPS)
    }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("QUICK LAUNCH", style = MaterialTheme.typography.labelMedium, color = accent)
            Text("Favorites and recent FLOAT launches", style = MaterialTheme.typography.titleMedium)
            Text(
                "Launch apps normally from FLOAT. Recent history includes only apps opened through FLOAT.",
                color = mutedText,
                style = MaterialTheme.typography.bodySmall,
            )
            when {
                loadFailed -> Text("Could not load quick-launch apps. Open the drawer to retry.", color = mutedText)
                quickApps.isEmpty() -> Text("Favorite apps in the drawer to add quick-launch buttons here.", color = mutedText)
                else -> quickApps.forEach { app ->
                    TextButton(
                        onClick = {
                            scope.launch {
                                try {
                                    when (launcher.launch(app)) {
                                        AppLaunchResult.Started -> Unit
                                        AppLaunchResult.MissingLaunchIntent -> Toast.makeText(context, "No launch intent for ${app.label}.", Toast.LENGTH_SHORT).show()
                                        AppLaunchResult.Unavailable -> Toast.makeText(context, "${app.label} is unavailable.", Toast.LENGTH_SHORT).show()
                                    }
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (_: Exception) {
                                    Toast.makeText(context, "Could not launch ${app.label}.", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(app.label, modifier = Modifier.fillMaxWidth()) }
                }
            }
            TextButton(onClick = onOpenDrawer, modifier = Modifier.fillMaxWidth()) {
                Text("OPEN APP DRAWER")
            }
        }
    }

}

private const val MAX_QUICK_APPS = 4
