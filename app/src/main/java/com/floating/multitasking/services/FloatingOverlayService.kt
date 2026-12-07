package com.floating.multitasking.services

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.floating.multitasking.MainActivity
import com.floating.multitasking.data.apps.AndroidInstalledAppsRepository
import com.floating.multitasking.data.preferences.DataStoreFavoritesRepository
import com.floating.multitasking.data.preferences.DataStoreRecentAppsRepository
import com.floating.multitasking.data.preferences.FloatDataStore
import com.floating.multitasking.data.preferences.FloatingPreferencesRepository
import com.floating.multitasking.permissions.OverlayPermissionChecker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.core.app.NotificationCompat

class FloatingOverlayService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var preferencesRepository: FloatingPreferencesRepository
    private lateinit var favoritesRepository: DataStoreFavoritesRepository
    private lateinit var recentAppsRepository: DataStoreRecentAppsRepository
    private lateinit var installedAppsRepository: AndroidInstalledAppsRepository
    private lateinit var windowManager: FloatingWindowManager
    private var receiverRegistered = false
    private var foregroundStarted = false

    private val displayReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (!OverlayPermissionChecker.isGranted(this@FloatingOverlayService)) {
                stopSelf()
                return
            }
            if (intent.action == Intent.ACTION_CONFIGURATION_CHANGED) {
                windowManager.onDisplayChanged()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        FloatingServiceController.markStarting()
        createNotificationChannel()
        val store = FloatDataStore.get(applicationContext)
        preferencesRepository = FloatingPreferencesRepository(store)
        favoritesRepository = DataStoreFavoritesRepository(store)
        recentAppsRepository = DataStoreRecentAppsRepository(store)
        installedAppsRepository = AndroidInstalledAppsRepository(applicationContext)
        windowManager = FloatingWindowManager(
            context = this,
            preferencesRepository = preferencesRepository,
            installedAppsRepository = installedAppsRepository,
            favoritesRepository = favoritesRepository,
            recentAppsRepository = recentAppsRepository,
            serviceScope = serviceScope,
            onOverlayPermissionLost = { stopSelf() },
            onStopService = { stopSelf() },
            onReturnToFloat = { openFloatDashboard() },
        )
        registerDisplayReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_START
        if (action != ACTION_STOP && !OverlayPermissionChecker.isGranted(this)) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        when (action) {
            ACTION_STOP -> {
                FloatingServiceController.markStopping()
                stopSelf(startId)
                return START_NOT_STICKY
            }
            ACTION_HIDE_BUBBLE -> {
                serviceScope.launch { preferencesRepository.setBubbleVisible(false) }
                windowManager.hideBubble()
                return START_NOT_STICKY
            }
            ACTION_SHOW_BUBBLE -> {
                serviceScope.launch { preferencesRepository.setBubbleVisible(true) }
                windowManager.showBubble()
                return START_NOT_STICKY
            }
            ACTION_OPEN_PANEL -> {
                windowManager.showPanel()
                return START_NOT_STICKY
            }
            ACTION_START -> startFloating(startId)
        }
        return START_NOT_STICKY
    }

    private fun startFloating(startId: Int) {
        if (!OverlayPermissionChecker.isGranted(this)) {
            FloatingServiceController.markStopped()
            stopSelf(startId)
            return
        }
        try {
            startInForeground()
        } catch (_: SecurityException) {
            FloatingServiceController.markStopped()
            stopSelf(startId)
            return
        } catch (_: IllegalStateException) {
            FloatingServiceController.markStopped()
            stopSelf(startId)
            return
        }

        FloatingServiceController.markStarting()
        serviceScope.launch {
            try {
                val overlayReady = windowManager.start(preferencesRepository.preferences.first())
                if (overlayReady && OverlayPermissionChecker.isGranted(this@FloatingOverlayService)) {
                    FloatingServiceController.markRunning()
                } else {
                    FloatingServiceController.markStopped()
                    stopSelf(startId)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: SecurityException) {
                FloatingServiceController.markStopped()
                stopSelf(startId)
            } catch (_: WindowManagerOverlayException) {
                FloatingServiceController.markStopped()
                stopSelf(startId)
            } catch (_: RuntimeException) {
                FloatingServiceController.markStopped()
                stopSelf(startId)
            }
        }
    }

    private fun startInForeground() {
        if (foregroundStarted) return
        val stopIntent = Intent(this, FloatingOverlayService::class.java).setAction(ACTION_STOP)
        val stopPendingIntent = PendingIntent.getService(
            this,
            REQUEST_STOP,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val dashboardIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val dashboardPendingIntent = PendingIntent.getActivity(
            this,
            REQUEST_DASHBOARD,
            dashboardIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("FLOAT controls are active")
            .setContentText("Tap the bubble to open favorites, recents, or the app drawer.")
            .setContentIntent(dashboardPendingIntent)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop FLOAT", stopPendingIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        foregroundStarted = true
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                "FLOAT controls",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Persistent status and stop action while the FLOAT overlay is active."
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun registerDisplayReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_CONFIGURATION_CHANGED)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(displayReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(displayReceiver, filter)
        }
        receiverRegistered = true
    }

    private fun openFloatDashboard() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        startActivity(intent)
        windowManager.closePanel()
    }

    override fun onDestroy() {
        FloatingServiceController.markStopping()
        if (receiverRegistered) {
            runCatching { unregisterReceiver(displayReceiver) }
            receiverRegistered = false
        }
        if (::windowManager.isInitialized) windowManager.closeAll()
        if (foregroundStarted) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            foregroundStarted = false
        }
        serviceScope.cancel()
        FloatingServiceController.markStopped()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.float.multitasking.action.START_FLOATING"
        const val ACTION_STOP = "com.float.multitasking.action.STOP_FLOATING"
        const val ACTION_HIDE_BUBBLE = "com.float.multitasking.action.HIDE_BUBBLE"
        const val ACTION_SHOW_BUBBLE = "com.float.multitasking.action.SHOW_BUBBLE"
        const val ACTION_OPEN_PANEL = "com.float.multitasking.action.OPEN_PANEL"

        private const val CHANNEL_ID = "float_overlay_controls"
        private const val NOTIFICATION_ID = 2401
        private const val REQUEST_STOP = 2402
        private const val REQUEST_DASHBOARD = 2403
    }
}

/** A narrow internal signal used to funnel WindowManager failures into service cleanup. */
internal class WindowManagerOverlayException(cause: Throwable? = null) : RuntimeException(cause)
