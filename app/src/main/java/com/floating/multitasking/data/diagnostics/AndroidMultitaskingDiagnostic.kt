package com.floating.multitasking.data.diagnostics

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.floating.multitasking.domain.diagnostics.CapabilityFinding
import com.floating.multitasking.domain.diagnostics.DiagnosticStatus
import com.floating.multitasking.domain.diagnostics.MultitaskingDiagnosticClassifier

private const val PIP_DOC = "https://developer.android.com/develop/ui/views/picture-in-picture"
private const val MULTI_WINDOW_DOC = "https://developer.android.com/develop/ui/views/layout/support-multi-window-mode"
private const val ACTIVITY_OPTIONS_DOC = "https://developer.android.com/reference/android/app/ActivityOptions#setLaunchBounds(android.graphics.Rect)"
private const val PACKAGE_MANAGER_DOC = "https://developer.android.com/reference/android/content/pm/PackageManager"
private const val ACTIVITY_INFO_DOC = "https://developer.android.com/reference/android/content/pm/ActivityInfo"

/** FLOAT's own manifest does not set android:supportsPictureInPicture="true" on MainActivity. */
private const val FLOAT_MAIN_ACTIVITY_DECLARES_PIP = false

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
            limitations = "PiP requires device support and target-activity cooperation. FLOAT cannot force an app into PiP.",
            documentation = PIP_DOC,
        )
        val ownPip = CapabilityFinding(
            title = "FLOAT activity PiP declaration",
            status = MultitaskingDiagnosticClassifier.ownPipStatus(FLOAT_MAIN_ACTIVITY_DECLARES_PIP),
            reportedValue = FLOAT_MAIN_ACTIVITY_DECLARES_PIP.toString(),
            source = "FLOAT's own AndroidManifest.xml MainActivity declaration (`android:supportsPictureInPicture`) · $PIP_DOC",
            proves = "Whether FLOAT's MainActivity manifest currently declares PiP support (known from FLOAT's own build configuration).",
            unverified = "Whether Android/device would permit FLOAT to enter PiP at runtime.",
            limitations = "This is only FLOAT's declaration; it says nothing about other apps. FLOAT does not enter PiP.",
        )
        val installedAppsPip = CapabilityFinding(
            title = "PiP declarations in installed launchable apps",
            status = DiagnosticStatus.NOT_VERIFIED,
            reportedValue = "Not exposed by the public ActivityInfo API",
            source = "PackageManager can enumerate launcher activities, but public ActivityInfo does not expose the `android:supportsPictureInPicture` manifest attribute · $ACTIVITY_INFO_DOC",
            proves = "Nothing about individual third-party app PiP support; the public API does not provide this declaration for inspection.",
            unverified = "Whether any installed app declares PiP support, can enter PiP at runtime, or cooperates with Android's PiP flow.",
            limitations = "FLOAT deliberately does not read hidden/internal ActivityInfo fields or parse other apps' private APK manifests. A missing public field is NOT VERIFIED, not unsupported.",
        )
        val freeformFeature = featureFinding(
            title = "Device freeform window management",
            featureName = PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT,
            proves = "Whether PackageManager advertises FEATURE_FREEFORM_WINDOW_MANAGEMENT on this firmware.",
            unverified = "Whether a specific app launch will be placed in freeform mode or whether user window controls are enabled.",
            limitations = "OEM/system configuration controls freeform availability. A missing Recent Apps split-screen menu is not used as a capability test.",
            documentation = "$PACKAGE_MANAGER_DOC#FEATURE_FREEFORM_WINDOW_MANAGEMENT",
        )
        val launchBounds = CapabilityFinding(
            title = "Freeform launch bounds request",
            status = DiagnosticStatus.CONDITIONALLY_SUPPORTED,
            reportedValue = "Public bounds request exists; the system decides whether and how it is honored",
            source = "ActivityOptions.setLaunchBounds(Rect) (public since API 24) · $ACTIVITY_OPTIONS_DOC; multi-window guidance · $MULTI_WINDOW_DOC",
            proves = "An app can request preferred activity bounds on supported configurations; the API is not a freeform-mode selector.",
            unverified = "Whether OEM policy honors bounds for a particular launch on this device.",
            limitations = "Android may ignore bounds unless the device/display supports applicable windowing modes. A successful bounds request is not proof that freeform is supported and does not guarantee arbitrary-app freeform.",
        )
        val frameworkMultiWindow = CapabilityFinding(
            title = "General multi-window capability API",
            status = DiagnosticStatus.NOT_VERIFIED,
            reportedValue = "No single public Boolean reports all multi-window modes",
            source = "PackageManager feature flags and Activity.isInMultiWindowMode() · $MULTI_WINDOW_DOC",
            proves = "This diagnostic checks PiP, freeform, and secondary-display feature flags separately; Activity reports only current activity state.",
            unverified = "Other OEM-specific or system UI windowing behavior not represented by those public feature flags.",
            limitations = "An activity currently outside multi-window mode or a missing split-screen menu does not prove that every multi-window mode is unavailable.",
        )
        val secondaryDisplays = featureFinding(
            title = "Activities on secondary displays",
            featureName = PackageManager.FEATURE_ACTIVITIES_ON_SECONDARY_DISPLAYS,
            proves = "Whether Android advertises support for launching activities on secondary displays.",
            unverified = "Whether a secondary display is connected, usable, or accepts a specific activity launch.",
            limitations = "This feature is separate from freeform windows on the built-in display.",
            documentation = "$PACKAGE_MANAGER_DOC#FEATURE_ACTIVITIES_ON_SECONDARY_DISPLAYS",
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
            findings = listOf(pipFeature, ownPip, installedAppsPip, freeformFeature, launchBounds, frameworkMultiWindow, secondaryDisplays),
            activityState = state,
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
}
