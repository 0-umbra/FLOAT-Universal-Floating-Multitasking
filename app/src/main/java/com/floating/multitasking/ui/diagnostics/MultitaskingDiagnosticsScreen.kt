package com.floating.multitasking.ui.diagnostics

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.floating.multitasking.data.diagnostics.AndroidMultitaskingDiagnostic
import com.floating.multitasking.data.diagnostics.MultitaskingDiagnosticReport
import com.floating.multitasking.domain.diagnostics.CapabilityFinding
import com.floating.multitasking.domain.diagnostics.DiagnosticStatus

@Composable
fun MultitaskingDiagnosticsScreen(
    activity: Activity,
    onBack: () -> Unit,
    refreshToken: Int,
    onRefresh: () -> Unit,
) {
    val report = remember(activity, refreshToken) {
        AndroidMultitaskingDiagnostic(activity.applicationContext).inspect(activity)
    }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("MULTITASKING DIAGNOSTICS", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            TextButton(onClick = onBack) { Text("BACK") }
        }
        Text(
            "Read-only checks of public Android feature flags and package metadata. These results do not launch apps, change settings, or enable unsupported window modes.",
            color = muted,
        )
        DeviceCard(report)
        report.findings.forEach { FindingCard(it) }
        ActivityStateCard(report)
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("How to read this", style = MaterialTheme.typography.titleMedium)
                Text("A reported feature flag describes what PackageManager advertises, not a guarantee that every launch will succeed. A PiP manifest declaration is app-specific metadata; the target app must cooperate at runtime. Android's public ActivityInfo API does not expose that declaration for arbitrary third-party apps, so that row is NOT VERIFIED.", color = muted)
                Text("ActivityOptions.setLaunchBounds(Rect) only supplies preferred bounds. It does not select or force freeform mode, and Android may ignore the bounds. There is no public third-party API that guarantees arbitrary apps open in independent freeform windows.", color = muted)
                Text("A missing Split screen menu item is not used as a capability test. Current Activity multi-window state is reported separately from device feature availability.", color = muted)
            }
        }
        Button(onClick = onRefresh, modifier = Modifier.fillMaxWidth()) { Text("REFRESH DEVICE CHECKS") }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun DeviceCard(report: MultitaskingDiagnosticReport) {
    val device = report.device
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text("DEVICE", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            DeviceValue("Manufacturer", device.manufacturer)
            DeviceValue("Model", device.model)
            DeviceValue("Android", "${device.androidVersion} · API ${device.apiLevel}")
            DeviceValue("Low-RAM device", device.lowRam?.let { if (it) "Yes" else "No" } ?: "NOT VERIFIED · ActivityManager unavailable")
            Text("Source: Build.MANUFACTURER / MODEL / VERSION.RELEASE / VERSION.SDK_INT; ActivityManager.isLowRamDevice.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ActivityStateCard(report: MultitaskingDiagnosticReport) {
    val state = report.activityState
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text("CURRENT FLOAT ACTIVITY STATE", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            DeviceValue("In multi-window now", state.isInMultiWindowMode?.let { if (it) "Yes" else "No" } ?: "NOT VERIFIED")
            DeviceValue("In PiP now", state.isInPictureInPictureMode?.let { if (it) "Yes" else "No" } ?: "NOT VERIFIED")
            Text("Source: Activity.isInMultiWindowMode() and Activity.isInPictureInPictureMode(). These report the current MainActivity state only; ‘No’ does not mean the device lacks the capability.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DeviceValue(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun FindingCard(finding: CapabilityFinding) {
    val statusColor = when (finding.status) {
        DiagnosticStatus.SUPPORTED -> Color(0xFF23824A)
        DiagnosticStatus.NOT_SUPPORTED -> MaterialTheme.colorScheme.error
        DiagnosticStatus.CONDITIONALLY_SUPPORTED -> MaterialTheme.colorScheme.tertiary
        DiagnosticStatus.NOT_VERIFIED -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(finding.title, style = MaterialTheme.typography.titleMedium)
            Text(finding.status.label, color = statusColor, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
            Text("Reported · ${finding.reportedValue}", fontWeight = FontWeight.Medium)
            DiagnosticDetail("API / source", finding.source)
            DiagnosticDetail("What this proves", finding.proves)
            DiagnosticDetail("Still unverified", finding.unverified)
            DiagnosticDetail("Limitations", finding.limitations)
        }
    }
}

@Composable
private fun DiagnosticDetail(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
