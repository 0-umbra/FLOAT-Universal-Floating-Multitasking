package com.floating.multitasking.domain

import com.floating.multitasking.domain.model.AppInfo
import com.floating.multitasking.domain.model.AppLaunchResult
import com.floating.multitasking.domain.model.RecentApp
import com.floating.multitasking.domain.repository.InstalledAppsRepository
import com.floating.multitasking.domain.repository.RecentAppsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FloatingPanelActionsTest {
    private val apps = listOf(
        AppInfo("com.example.mail", "Mail", null),
        AppInfo("com.example.maps", "Maps", null),
        AppInfo("com.example.music", "Music", null),
    )

    @Test
    fun favoritesAndRecentsOnlyIncludeInstalledAppsAndRespectRecentOrder() {
        val favorites = FloatingPanelApps.favorites(apps, setOf("com.example.maps", "missing.package"))
        assertEquals(listOf("com.example.maps"), favorites.map(AppInfo::packageName))

        val recents = FloatingPanelApps.recents(
            apps,
            listOf(
                RecentApp("com.example.music", "Music", 30),
                RecentApp("missing.package", "Missing", 20),
                RecentApp("com.example.mail", "Mail", 10),
                RecentApp("com.example.music", "Music", 5),
            ),
        )
        assertEquals(listOf("com.example.music", "com.example.mail"), recents.map(AppInfo::packageName))
    }

    @Test
    fun appSearchMatchesLabelsAndPackageNamesCaseInsensitively() {
        assertEquals(listOf("com.example.maps"), FloatingPanelApps.search(apps, "  MAPS ").map(AppInfo::packageName))
        assertEquals(listOf("com.example.music"), FloatingPanelApps.search(apps, "EXAMPLE.MUSIC").map(AppInfo::packageName))
        assertEquals(apps, FloatingPanelApps.search(apps, "  "))
    }

    @Test
    fun successfulLaunchRecordsRecentButFailedLaunchDoesNot() = runBlocking {
        val installed = FakeInstalledApps(AppLaunchResult.Started)
        val recent = FakeRecentApps()
        val launcher = FloatingPanelLauncher(installed, recent) { 1234L }

        assertEquals(AppLaunchResult.Started, launcher.launch(apps.first()))
        assertEquals("com.example.mail", installed.launchedPackage)
        assertEquals(listOf(RecentApp("com.example.mail", "Mail", 1234L)), recent.recorded)

        installed.result = AppLaunchResult.Unavailable
        assertEquals(AppLaunchResult.Unavailable, launcher.launch(apps[1]))
        assertEquals(1, recent.recorded.size)
    }

    private class FakeInstalledApps(var result: AppLaunchResult) : InstalledAppsRepository {
        var launchedPackage: String? = null
        override suspend fun loadLaunchableApps(): List<AppInfo> = emptyList()
        override suspend fun launchApp(packageName: String): AppLaunchResult {
            launchedPackage = packageName
            return result
        }
    }

    private class FakeRecentApps : RecentAppsRepository {
        private val mutableApps = MutableStateFlow<List<RecentApp>>(emptyList())
        override val recentApps: Flow<List<RecentApp>> = mutableApps
        val recorded = mutableListOf<RecentApp>()
        override suspend fun recordLaunch(app: RecentApp) {
            recorded += app
            mutableApps.value = listOf(app) + mutableApps.value.filterNot { it.packageName == app.packageName }
        }
        override suspend fun clearHistory() { mutableApps.value = emptyList() }
    }
}
