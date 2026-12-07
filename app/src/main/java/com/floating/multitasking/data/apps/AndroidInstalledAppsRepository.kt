package com.floating.multitasking.data.apps

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import com.floating.multitasking.domain.AppLaunchCoordinator
import com.floating.multitasking.domain.model.AppInfo
import com.floating.multitasking.domain.model.AppLaunchResult
import com.floating.multitasking.domain.repository.InstalledAppsRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AndroidInstalledAppsRepository(
    context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : InstalledAppsRepository {
    private val appContext = context.applicationContext
    private val packageManager = appContext.packageManager

    private val launchCoordinator = AppLaunchCoordinator<Intent>(
        resolveLaunchIntent = { packageName ->
            packageManager.getLaunchIntentForPackage(packageName)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        },
        startActivity = appContext::startActivity,
    )

    override suspend fun loadLaunchableApps(): List<AppInfo> = withContext(ioDispatcher) {
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        queryLauncherActivities(launcherIntent)
            .asSequence()
            .filter { resolved ->
                val activity = resolved.activityInfo ?: return@filter false
                activity.enabled && activity.applicationInfo?.enabled == true
            }
            .distinctBy { it.activityInfo.packageName }
            .mapNotNull(::toAppInfo)
            .sortedWith(
                compareBy<AppInfo, String>(String.CASE_INSENSITIVE_ORDER) { app -> app.label }
                    .thenBy(AppInfo::packageName),
            )
            .toList()
    }

    @Suppress("DEPRECATION")
    override suspend fun launchApp(packageName: String): AppLaunchResult = withContext(ioDispatcher) {
        try {
            if (!packageManager.getApplicationInfo(packageName, 0).enabled) {
                return@withContext AppLaunchResult.Unavailable
            }
            launchCoordinator.launch(packageName)
        } catch (_: ActivityNotFoundException) {
            AppLaunchResult.Unavailable
        } catch (_: PackageManager.NameNotFoundException) {
            AppLaunchResult.Unavailable
        } catch (_: SecurityException) {
            AppLaunchResult.Unavailable
        }
    }

    @Suppress("DEPRECATION")
    private fun queryLauncherActivities(intent: Intent): List<ResolveInfo> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            packageManager.queryIntentActivities(intent, 0)
        }

    private fun toAppInfo(resolveInfo: ResolveInfo): AppInfo? {
        val activity = resolveInfo.activityInfo ?: return null
        val appInfo = activity.applicationInfo ?: return null
        val label = runCatching { resolveInfo.loadLabel(packageManager)?.toString() }
            .getOrNull()
            ?.takeIf(String::isNotBlank)
            ?: appInfo.packageName
        val icon = runCatching { resolveInfo.loadIcon(packageManager) }
            .recoverCatching { appInfo.loadIcon(packageManager) }
            .getOrNull()
        return AppInfo(
            packageName = activity.packageName,
            label = label,
            icon = icon,
        )
    }
}
