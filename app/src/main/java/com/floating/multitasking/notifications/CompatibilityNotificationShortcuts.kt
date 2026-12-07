package com.floating.multitasking.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.floating.multitasking.MainActivity

object CompatibilityNotificationShortcuts {
    fun publish(context: Context): NotificationShortcutResult {
        val appContext = context.applicationContext
        return try {
            val manager = appContext.getSystemService(NotificationManager::class.java)
            if (!manager.areNotificationsEnabled()) return NotificationShortcutResult.PERMISSION_REQUIRED
            createChannel(manager)
            val dashboardIntent = Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            val drawerIntent = Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                putExtra(MainActivity.EXTRA_OPEN_DRAWER, true)
            }
            val dashboardPendingIntent = PendingIntent.getActivity(
                appContext,
                REQUEST_DASHBOARD,
                dashboardIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val drawerPendingIntent = PendingIntent.getActivity(
                appContext,
                REQUEST_DRAWER,
                drawerIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .setContentTitle("FLOAT quick launch")
                .setContentText("Open FLOAT or go straight to the app drawer.")
                .setContentIntent(dashboardPendingIntent)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .addAction(android.R.drawable.ic_menu_view, "Open FLOAT", dashboardPendingIntent)
                .addAction(android.R.drawable.ic_menu_view, "App drawer", drawerPendingIntent)
                .build()
            manager.notify(NOTIFICATION_ID, notification)
            NotificationShortcutResult.PUBLISHED
        } catch (_: SecurityException) {
            NotificationShortcutResult.PERMISSION_REQUIRED
        } catch (_: RuntimeException) {
            NotificationShortcutResult.UNAVAILABLE
        }
    }

    private fun createChannel(manager: NotificationManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "FLOAT quick launch", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Optional shortcuts back to FLOAT and its app drawer."
                    setShowBadge(false)
                },
            )
        }
    }

    private const val CHANNEL_ID = "float_compatibility_shortcuts"
    private const val NOTIFICATION_ID = 2404
    private const val REQUEST_DASHBOARD = 2405
    private const val REQUEST_DRAWER = 2406
}

enum class NotificationShortcutResult {
    PUBLISHED,
    PERMISSION_REQUIRED,
    UNAVAILABLE,
}
