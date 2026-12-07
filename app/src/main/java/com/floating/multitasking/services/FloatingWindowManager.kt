package com.floating.multitasking.services

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowManager as AndroidWindowManager
import android.widget.TextView
import com.floating.multitasking.data.preferences.DataStoreFavoritesRepository
import com.floating.multitasking.data.preferences.DataStoreRecentAppsRepository
import com.floating.multitasking.data.preferences.FloatingPreferencesRepository
import com.floating.multitasking.domain.model.FloatingPreferences
import com.floating.multitasking.domain.overlay.FloatingPositioner
import com.floating.multitasking.domain.overlay.OverlayBounds
import com.floating.multitasking.domain.overlay.OverlayPosition
import com.floating.multitasking.permissions.OverlayPermissionChecker
import com.floating.multitasking.data.apps.AndroidInstalledAppsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

class FloatingWindowManager(
    context: Context,
    private val preferencesRepository: FloatingPreferencesRepository,
    private val installedAppsRepository: AndroidInstalledAppsRepository,
    private val favoritesRepository: DataStoreFavoritesRepository,
    private val recentAppsRepository: DataStoreRecentAppsRepository,
    private val serviceScope: CoroutineScope,
    private val onOverlayPermissionLost: () -> Unit,
    private val onStopService: () -> Unit,
    private val onReturnToFloat: () -> Unit,
) {
    private val appContext = context.applicationContext
    private val windowManager = appContext.getSystemService(AndroidWindowManager::class.java)
    private val touchSlop = ViewConfiguration.get(appContext).scaledTouchSlop
    private var preferences = FloatingPreferences()
    private var bubbleView: TextView? = null
    private var bubbleParams: AndroidWindowManager.LayoutParams? = null
    private var panel: FloatingPanelView? = null
    private var panelParams: AndroidWindowManager.LayoutParams? = null
    private var preferenceJob: Job? = null

    fun start(initialPreferences: FloatingPreferences): Boolean {
        if (!OverlayPermissionChecker.isGranted(appContext)) {
            onOverlayPermissionLost()
            return false
        }
        preferences = initialPreferences
        preferenceJob?.cancel()
        preferenceJob = serviceScope.launch {
            preferencesRepository.preferences.collect(::onPreferencesChanged)
        }
        if (preferences.bubbleVisible) addBubbleIfNeeded()
        return !preferences.bubbleVisible || bubbleView != null
    }

    fun showBubble() {
        preferences = preferences.copy(bubbleVisible = true)
        addBubbleIfNeeded()
    }

    fun hideBubble() {
        preferences = preferences.copy(bubbleVisible = false)
        closePanel()
        removeBubble()
    }

    fun showPanel() {
        if (!OverlayPermissionChecker.isGranted(appContext)) {
            onOverlayPermissionLost()
            return
        }
        val bubble = bubbleView ?: return
        closePanel()
        try {
            val bounds = screenBounds()
            val widthPx = dp(preferences.panelWidthDp).coerceAtMost((bounds.widthPx - 24.dpPx()).coerceAtLeast(1))
            val heightPx = dp(480).coerceAtMost((bounds.heightPx - 48.dpPx()).coerceAtLeast(1))
            val root = FloatingPanelView(
                context = appContext,
                serviceScope = serviceScope,
                installedAppsRepository = installedAppsRepository,
                favoritesRepository = favoritesRepository,
                recentAppsRepository = recentAppsRepository,
                onClose = ::closePanel,
                onHideBubble = ::hideBubble,
                onStopService = onStopService,
                onReturnToFloat = onReturnToFloat,
            )
            val bubblePosition = currentBubblePosition()
            val preferredX = if (bubblePosition.x > bounds.widthPx / 2) {
                bubblePosition.x + dp(preferences.bubbleSizeDp) - widthPx
            } else {
                bubblePosition.x
            }
            val preferredY = bubblePosition.y - heightPx / 2
            val panelPosition = FloatingPositioner.clamp(
                OverlayPosition(preferredX, preferredY),
                bounds,
                bubbleSizePx = 0,
            )
            val layoutParams = AndroidWindowManager.LayoutParams(
                widthPx,
                heightPx,
                AndroidWindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                AndroidWindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    AndroidWindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = panelPosition.x
                y = panelPosition.y
                softInputMode = AndroidWindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                title = "FLOAT control panel"
            }
            windowManager.addView(root.view, layoutParams)
            panel = root
            panelParams = layoutParams
        } catch (_: SecurityException) {
            onOverlayPermissionLost()
        } catch (_: AndroidWindowManager.BadTokenException) {
            onOverlayPermissionLost()
        } catch (error: RuntimeException) {
            throw WindowManagerOverlayException(error)
        }
    }

    fun closePanel() {
        panel?.dispose()
        panel?.let { root -> runCatching { windowManager.removeView(root.view) } }
        panel = null
        panelParams = null
    }

    fun onDisplayChanged() {
        if (!OverlayPermissionChecker.isGranted(appContext)) {
            onOverlayPermissionLost()
            return
        }
        val bubble = bubbleView ?: return
        val params = bubbleParams ?: return
        val bounds = screenBounds()
        params.width = dp(preferences.bubbleSizeDp)
        params.height = params.width
        val position = if (preferences.bubbleXRatio < 0f || preferences.bubbleYRatio < 0f) {
            FloatingPositioner.defaultPosition(bounds, params.width)
        } else {
            FloatingPositioner.fromRatios(preferences.bubbleXRatio, preferences.bubbleYRatio, bounds, params.width)
        }
        params.x = position.x
        params.y = position.y
        try {
            windowManager.updateViewLayout(bubble, params)
        } catch (_: SecurityException) {
            onOverlayPermissionLost()
            return
        } catch (error: RuntimeException) {
            throw WindowManagerOverlayException(error)
        }
        if (panel != null) showPanel()
    }

    fun closeAll() {
        preferenceJob?.cancel()
        preferenceJob = null
        closePanel()
        removeBubble()
    }

    private fun onPreferencesChanged(updated: FloatingPreferences) {
        val sizeChanged = updated.bubbleSizeDp != preferences.bubbleSizeDp
        preferences = updated
        if (!updated.bubbleVisible) {
            closePanel()
            removeBubble()
            return
        }
        if (bubbleView == null) {
            addBubbleIfNeeded()
            return
        }
        val view = bubbleView ?: return
        val params = bubbleParams ?: return
        view.alpha = updated.bubbleOpacity
        if (sizeChanged) {
            params.width = dp(updated.bubbleSizeDp)
            params.height = params.width
            val valid = FloatingPositioner.clamp(currentBubblePosition(), screenBounds(), params.width)
            params.x = valid.x
            params.y = valid.y
        }
        try {
            windowManager.updateViewLayout(view, params)
        } catch (_: SecurityException) {
            onOverlayPermissionLost()
        } catch (error: RuntimeException) {
            throw WindowManagerOverlayException(error)
        }
    }

    private fun addBubbleIfNeeded() {
        if (bubbleView != null || !preferences.bubbleVisible) return
        if (!OverlayPermissionChecker.isGranted(appContext)) {
            onOverlayPermissionLost()
            return
        }
        val sizePx = dp(preferences.bubbleSizeDp)
        val bounds = screenBounds()
        val position = if (preferences.bubbleXRatio < 0f || preferences.bubbleYRatio < 0f) {
            FloatingPositioner.defaultPosition(bounds, sizePx)
        } else {
            FloatingPositioner.fromRatios(preferences.bubbleXRatio, preferences.bubbleYRatio, bounds, sizePx)
        }
        val bubble = TextView(appContext).apply {
            text = "F"
            textSize = 20f
            setTextColor(0xFFF0F0F2.toInt())
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            contentDescription = "FLOAT floating controls"
            alpha = preferences.bubbleOpacity
            elevation = dp(8).toFloat()
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFFA99AE8.toInt())
            }
            setOnTouchListener(BubbleTouchListener())
        }
        val params = AndroidWindowManager.LayoutParams(
            sizePx,
            sizePx,
            AndroidWindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            AndroidWindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                AndroidWindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = position.x
            y = position.y
            title = "FLOAT bubble"
        }
        try {
            windowManager.addView(bubble, params)
            bubbleView = bubble
            bubbleParams = params
        } catch (_: SecurityException) {
            onOverlayPermissionLost()
        } catch (_: AndroidWindowManager.BadTokenException) {
            onOverlayPermissionLost()
        } catch (error: RuntimeException) {
            throw WindowManagerOverlayException(error)
        }
    }

    private fun removeBubble() {
        bubbleView?.let { view -> runCatching { windowManager.removeView(view) } }
        bubbleView = null
        bubbleParams = null
    }

    private fun currentBubblePosition(): OverlayPosition {
        val params = bubbleParams
        return if (params == null) FloatingPositioner.defaultPosition(screenBounds(), dp(preferences.bubbleSizeDp))
        else OverlayPosition(params.x, params.y)
    }

    private fun saveBubblePosition(position: OverlayPosition) {
        val params = bubbleParams ?: return
        val ratios = FloatingPositioner.toRatios(position, screenBounds(), params.width)
        preferences = preferences.copy(bubbleXRatio = ratios.first, bubbleYRatio = ratios.second)
        serviceScope.launch { preferencesRepository.setBubblePosition(ratios.first, ratios.second) }
    }

    private fun screenBounds(): OverlayBounds {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = windowManager.currentWindowMetrics
            val rect = metrics.bounds
            val insets = metrics.windowInsets.getInsets(WindowInsets.Type.systemBars())
            return OverlayBounds(
                widthPx = rect.width(),
                heightPx = rect.height(),
                leftInsetPx = insets.left,
                topInsetPx = insets.top,
                rightInsetPx = insets.right,
                bottomInsetPx = insets.bottom,
            )
        }
        @Suppress("DEPRECATION")
        val display = windowManager.defaultDisplay
        val metrics = android.util.DisplayMetrics()
        @Suppress("DEPRECATION")
        display.getRealMetrics(metrics)
        val status = systemDimension("status_bar_height")
        val navigation = systemDimension("navigation_bar_height")
        return OverlayBounds(metrics.widthPixels, metrics.heightPixels, topInsetPx = status, bottomInsetPx = navigation)
    }

    private fun systemDimension(name: String): Int {
        val resourceId = appContext.resources.getIdentifier(name, "dimen", "android")
        return if (resourceId == 0) 0 else appContext.resources.getDimensionPixelSize(resourceId)
    }

    private fun dp(value: Int): Int = (value * appContext.resources.displayMetrics.density).toInt()

    private fun Int.dpPx(): Int = dp(this)

    private inner class BubbleTouchListener : View.OnTouchListener {
        private var downRawX = 0f
        private var downRawY = 0f
        private var downX = 0
        private var downY = 0
        private var moved = false
        private var downAt = 0L

        override fun onTouch(view: View, event: MotionEvent): Boolean {
            val params = bubbleParams ?: return false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    downX = params.x
                    downY = params.y
                    moved = false
                    downAt = event.eventTime
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val deltaX = (event.rawX - downRawX).toInt()
                    val deltaY = (event.rawY - downRawY).toInt()
                    if (!moved && (kotlin.math.abs(deltaX) > touchSlop || kotlin.math.abs(deltaY) > touchSlop)) moved = true
                    if (moved) {
                        val valid = FloatingPositioner.clamp(
                            OverlayPosition(downX + deltaX, downY + deltaY),
                            screenBounds(),
                            params.width,
                        )
                        params.x = valid.x
                        params.y = valid.y
                        updateBubbleLayout(view, params)
                    }
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (moved && event.actionMasked == MotionEvent.ACTION_UP) {
                        val current = currentBubblePosition()
                        val settled = if (preferences.edgeSnappingEnabled) {
                            FloatingPositioner.snapToNearestEdge(current, screenBounds(), params.width)
                        } else {
                            FloatingPositioner.clamp(current, screenBounds(), params.width)
                        }
                        params.x = settled.x
                        params.y = settled.y
                        updateBubbleLayout(view, params)
                        saveBubblePosition(settled)
                    } else if (!moved && event.actionMasked == MotionEvent.ACTION_UP && event.eventTime - downAt < TAP_TIMEOUT_MS) {
                        showPanel()
                    }
                    return true
                }
            }
            return true
        }
    }

    private fun updateBubbleLayout(view: View, params: AndroidWindowManager.LayoutParams) {
        try {
            windowManager.updateViewLayout(view, params)
        } catch (_: SecurityException) {
            onOverlayPermissionLost()
        } catch (error: RuntimeException) {
            throw WindowManagerOverlayException(error)
        }
    }

    companion object {
        private const val TAP_TIMEOUT_MS = 450L
    }
}
