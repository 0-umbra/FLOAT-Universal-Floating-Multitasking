package com.floating.multitasking.data.diagnostics

import android.app.Activity
import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import com.floating.multitasking.MainActivity
import com.floating.multitasking.domain.diagnostics.CapabilityFinding
import com.floating.multitasking.domain.diagnostics.DiagnosticStatus
import com.floating.multitasking.domain.diagnostics.MultitaskingDiagnosticClassifier

private const val PIP_DOC = "https://developer.android.com/develop/ui/views/picture-in-picture"
private const val MULTI_WINDOW_DOC = "https://developer.android.com/develop/ui/views/layout/support-multi-window-mode"
private const val ACTIVITY_OPTIONS_DOC = "https://developer.android.com/reference/android/app/ActivityOptions#setLaunchBounds(android.graphics.Rect)"
private const val PACKAGE_MANAGER_DOC = "https://developer.android.com/reference/android/content/pm/PackageManager"

data class DeviceSnapshot(
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val apiLevel: Int,
    val lowRam: Boolean?,
)

data class ActivityWindowState(
    val isInMultiWindowMode: Boolean?,
    val isInPictureInPictureMode: Boolean?,
)

data class MultitaskingDiagnosticReport(
    val device: DeviceSnapshot,
    val findings: List<CapabilityFinding>,
    val activityState: ActivityWindowState,
    val pipLaunchableApps: List<String>,
    val launchableAppsInspected: Int?,
)

/**
 * Read-only adapter over public PackageManager, ActivityManager, and Activity APIs.
 * It never launches apps or changes system settings.
 */
class AndroidMultitaskingDiagnostic(context: Context) {
    private val appContext = context.applicationContext
    private val packageManager = appContext.packageManager

    fun inspect(activity: Activity): MultitaskingDiagnosticReport {
        val device = DeviceSnapshot(
            manufacturer = Build.MANUFACTURER.ifBlank { "Unknown" },
            model = Build.MODEL.ifBlank { "Unknown" },
            androidVersion = Build.VERSION.RELEASE.ifBlank { "Unknown" },
            apiLevel = Build.VERSION.SDK_INT,
            lowRam = MultitaskingDiagnosticClassifier.safeRead {
                (appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)
                    ?.isLowRamDevice
            },
        )

        val pipFeature = featureFinding(
            title = "Device Picture-in-Picture feature",
            featureName = PackageManager.FEATURE_PICTURE_IN_PICTURE,
            proves = "Whether PackageManager advertises the device-level PiP system feature.",
            unverified = "Whether a particular target app can enter PiP or whether its PiP flow succeeds.",
            limitations = "PiP still requires target-activity cooperation and Android system support; FLOAT cannot force an app into PiP.",
            documentation = PIP_DOC,
        )
        val freeformFeature = featureFinding(
            title = "Device freeform window management",
            featureName = PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT,
            proves = "Whether PackageManager advertises FEATURE_FREEFORM_WINDOW_MANAGEMENT on this firmware.",
            unverified = "Whether a specific app launch will be placed in freeform mode or whether user window controls are enabled.",
            limitations = "OEM/system configuration controls freeform availability. A missing feature is not inferred from the absent Recent Apps split-screen menu.",
            documentation = "$PACKAGE_MANAGER_DOC#FEATURE_FREEFORM_WINDOW_MANAGEMENT",
        )
        val secondaryDisplays = featureFinding(
            title = "Activities on secondary displays",
            featureName = PackageManager.FEATURE_ACTIVITIES_ON_SECONDARY_DISPLAYS,
            proves = "Whether Android advertises support for launching activities on secondary displays.",
            unverified = "Whether a secondary display is connected, usable, or accepts a specific activity launch.",
            limitations = "This feature is separate from freeform windows on the built-in display.",
            documentation = "$PACKAGE_MANAGER_DOC#FEATURE_ACTIVITIES_ON_SECONDARY_DISPLAYS",
        )

        val ownPip = ownActivityPipFinding()
        val appPipScan = inspectLaunchableAppPip()
        val appPip = CapabilityFinding(
            title = "PiP declarations in launchable apps",
            status = MultitaskingDiagnosticClassifier.declaredPipStatus(appPipScan.flags, appPipScan.querySucceeded),
            reportedValue = when {
                !appPipScan.querySucceeded -> "Scan unavailable"
                appPipScan.inspectedCount == 0 -> "No launchable activities found to inspect"
                else -> "${appPipScan.flags?.count { it == true } ?: 0} of ${appPipScan.inspectedCount} inspected launchable activities declare PiP support" +
                    (if (appPipScan.pipApps.isNotEmpty()) ": ${appPipScan.pipApps.take(8).joinToString()}" else "")
            },
            source = "PackageManager.queryIntentActivities(ACTION_MAIN + CATEGORY_LAUNCHER), ActivityInfo.FLAG_SUPPORTS_PICTURE_IN_PICTURE · $PIP_DOC",
            proves = "Only the PiP manifest flag on launcher activities returned by this package query.",
            unverified = "Non-launcher activities, dynamic runtime behavior, device-level PiP availability, and whether an app actually enters PiP.",
            limitations = "A declaration is not a guarantee of a successful transition. Apps control their own PiP entry and Android may reject it.",
        )

        val launchBounds = CapabilityFinding(
            title = "Public freeform launch request from FLOAT",
            status = DiagnosticStatus.CONDITIONALLY_SUPPORTED,
            reportedValue = "Public bounds request exists; system decides whether freeform is used",
            source = "ActivityOptions.setLaunchBounds(Rect) (public since API 24) · $ACTIVITY_OPTIONS_DOC; multi-window guidance · $MULTI_WINDOW_DOC",
            proves = "Launch bounds can request a preferred activity rectangle on supported configurations; they are not a freeform-mode selector.",
            unverified = "Whether OEM policy honors bounds for any particular launch on this device.",
            limitations = "Android documents that bounds may be ignored unless the device/display supports relevant windowing modes. Successful use of setLaunchBounds is not proof that freeform is supported.",
        )

        val frameworkMultiWindow = CapabilityFinding(
            title = "General multi-window capability API",
            status = DiagnosticStatus.NOT_VERIFIED,
            reportedValue = "No single public Boolean reports all multi-window modes",
            source = "PackageManager feature flags and Activity.isInMultiWindowMode() · $MULTI_WINDOW_DOC",
            proves = "This diagnostic checks the specific public PiP, freeform, and secondary-display feature flags separately; Activity reports only current activity state.",
            unverified = "Other OEM-specific or system UI windowing behavior not represented by those public feature flags.",
            limitations = "Do not treat an activity currently outside multi-window mode or a missing split-screen menu as proof that every multi-window mode is unavailable.",
        )

        val state = try {
            ActivityWindowState(
                isInMultiWindowMode = activity.isInMultiWindowMode,
                isInPictureInPictureMode = activity.isInPictureInPictureMode,
            )
        } catch (_: Exception) {
            ActivityWindowState(null, null)
        }

        return MultitaskingDiagnosticReport(
            device = device,
            findings = listOf(pipFeature, ownPip, appPip, freeformFeature, launchBounds, frameworkMultiWindow, secondaryDisplays),
            activityState = state,
            pipLaunchableApps = appPipScan.pipApps,
            launchableAppsInspected = appPipScan.inspectedCount,
        )
    }

    private fun featureFinding(
        title: String,
        featureName: String,
        proves: String,
        unverified: String,
        limitations: String,
        documentation: String,
    ): CapabilityFinding {
        val value = MultitaskingDiagnosticClassifier.safeRead { packageManager.hasSystemFeature(featureName) }
        return CapabilityFinding(
            title = title,
            status = when (value) {
                true -> DiagnosticStatus.SUPPORTED
                false -> DiagnosticStatus.NOT_SUPPORTED
                null -> DiagnosticStatus.NOT_VERIFIED
            },
            reportedValue = value?.toString() ?: "Unavailable",
            source = "PackageManager.hasSystemFeature($featureName) · $documentation",
            proves = proves,
            unverified = unverified,
            limitations = limitations,
        )
    }

    private fun ownActivityPipFinding(): CapabilityFinding {
        val flag = try {
            val info = packageManager.getActivityInfo(ComponentName(appContext, MainActivity::class.java), 0)
            info.flags and ActivityInfo.FLAG_SUPPORTS_PICTURE_IN_PICTURE != 0
        } catch (_: PackageManager.NameNotFoundException) {
            null
        } catch (_: Exception) {
            null
        }
        val status = MultitaskingDiagnosticClassifier.ownPipStatus(flag)
        return CapabilityFinding(
            title = "FLOAT activity PiP declaration",
            status = status,
            reportedValue = flag?.toString() ?: "ActivityInfo unavailable",
            source = "PackageManager.getActivityInfo(MainActivity), ActivityInfo.FLAG_SUPPORTS_PICTURE_IN_PICTURE · $PIP_DOC",
            proves = "Whether FLOAT's own MainActivity declares the PiP support flag in installed package metadata.",
            unverified = "Whether Android/device would permit FLOAT to enter PiP at runtime.",
            limitations = "This describes FLOAT only, not other installed applications. FLOAT currently does not declare or invoke PiP.",
        )
    }

    private data class AppPipScan(
        val flags: List<Boolean?>?,
        val pipApps: List<String>,
        val inspectedCount: Int?,
        val querySucceeded: Boolean,
    )

    @Suppress("DEPRECATION")
    private fun inspectLaunchableAppPip(): AppPipScan {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val activities: List<ResolveInfo> = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                packageManager.queryIntentActivities(intent, 0)
            }
        } catch (_: Exception) {
            return AppPipScan(null, emptyList(), null, false)
        }
        val flags = mutableListOf<Boolean?>()
        val supportedLabels = mutableListOf<String>()
        activities.forEach { resolveInfo ->
            try {
                val info = resolveInfo.activityInfo
                if (info == null) {
                    flags += null
                } else if (info.enabled && info.applicationInfo?.enabled != false) {
                    val supportsPip = info.flags and ActivityInfo.FLAG_SUPPORTS_PICTURE_IN_PICTURE != 0
                    flags += supportsPip
                    if (supportsPip) {
                        val label = runCatching { resolveInfo.loadLabel(packageManager)?.toString() }
                            .getOrNull()?.takeIf(String::isNotBlank) ?: info.packageName
                        supportedLabels += label
                    }
                }
            } catch (_: Exception) {
                flags += null
            }
        }
        return AppPipScan(flags, supportedLabels.distinct(), flags.size, true)
    }
}
