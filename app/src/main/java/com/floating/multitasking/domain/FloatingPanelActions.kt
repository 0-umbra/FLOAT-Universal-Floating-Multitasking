package com.floating.multitasking.domain

import com.floating.multitasking.domain.model.AppInfo
import com.floating.multitasking.domain.model.AppLaunchResult
import com.floating.multitasking.domain.model.RecentApp
import com.floating.multitasking.domain.repository.InstalledAppsRepository
import com.floating.multitasking.domain.repository.RecentAppsRepository

/** Pure panel projections keep favorite and FLOAT-launched recent semantics testable. */
object FloatingPanelApps {
    fun favorites(apps: List<AppInfo>, favoritePackageNames: Set<String>): List<AppInfo> =
        apps.filter { it.packageName in favoritePackageNames }

    fun recents(apps: List<AppInfo>, recentApps: List<RecentApp>): List<AppInfo> =
        recentApps.asSequence()
            .mapNotNull { recent -> apps.firstOrNull { it.packageName == recent.packageName } }
            .distinctBy(AppInfo::packageName)
            .toList()

    fun search(apps: List<AppInfo>, query: String): List<AppInfo> {
        val normalized = query.trim().lowercase()
        if (normalized.isEmpty()) return apps
        return apps.filter { it.label.lowercase().contains(normalized) || it.packageName.lowercase().contains(normalized) }
    }
}

/** Records a recent item only when FLOAT's existing repository reports a successful app launch. */
class FloatingPanelLauncher(
    private val installedAppsRepository: InstalledAppsRepository,
    private val recentAppsRepository: RecentAppsRepository,
    private val clockMillis: () -> Long = System::currentTimeMillis,
) {
    suspend fun launch(app: AppInfo): AppLaunchResult {
        val result = installedAppsRepository.launchApp(app.packageName)
        if (result == AppLaunchResult.Started) {
            recentAppsRepository.recordLaunch(RecentApp(app.packageName, app.label, clockMillis()))
        }
        return result
    }
}
