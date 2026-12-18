package com.nothing.quickswipe

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import kotlin.math.abs

class OverlayHandleService : Service() {

    private var windowManager: WindowManager? = null
    private var primaryHandle: Pair<FrameLayout, View>? = null
    private var secondaryHandle: Pair<FrameLayout, View>? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        startForegroundNotification()
        attachOrUpdateOverlay()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                Prefs.setServiceWanted(this, false)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_UPDATE_OVERLAY -> {
                attachOrUpdateOverlay()
            }
            else -> {
                Prefs.setServiceWanted(this, true)
                attachOrUpdateOverlay()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        removeAllOverlays()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundNotification() {
        val channelId = "quickswipe_overlay"
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            channelId,
            "QuickSwipe Overlay",
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            description = "Keeps the transparent swipe handle active"
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)

        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this, 0, openIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = Intent(this, OverlayHandleService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this, 1, stopIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = Notification.Builder(this, channelId)
            .setContentTitle("QuickSwipe active")
            .setContentText("Swipe down for Quick Settings • Sideways for Notifications")
            .setSmallIcon(R.drawable.ic_qs_notif)
            .setContentIntent(openPending)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "Stop", stopPending).build())
            .build()

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun getTopCutoutClearance(): Int {
        val resId = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resId > 0) resources.getDimensionPixelSize(resId) else dp(32)
    }

    private fun getTwoThirdsScreenHeightPx(): Int {
        return (resources.displayMetrics.heightPixels * 0.66f).toInt().coerceAtLeast(dp(200))
    }

    private fun buildLayoutParams(gravity: Int, widthPx: Int, heightPx: Int, yPos: Int): WindowManager.LayoutParams {
        return WindowManager.LayoutParams(
            widthPx,
            heightPx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            this.gravity = gravity
            this.x = 0
            this.y = yPos
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun applyHandleVisual(container: FrameLayout, pill: View, isHorizontal: Boolean) {
        val opacity = Prefs.getOpacity(this)

        val fillAlpha = ((opacity / 100f) * 140f).toInt().coerceIn(0, 255)
        val strokeAlpha = ((opacity / 100f) * 230f).toInt().coerceIn(0, 255)

        val bg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(10).toFloat()
            setColor(Color.argb(fillAlpha, 215, 25, 33))
            if (opacity > 0) {
                setStroke(dp(1).coerceAtLeast(1), Color.argb(strokeAlpha, 255, 255, 255))
            }
        }
        container.background = bg

        val barAlpha = ((opacity / 100f) * 255f).toInt().coerceIn(0, 255)
        pill.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(4).toFloat()
            setColor(Color.argb(barAlpha, 255, 255, 255))
        }

        val barLp = if (isHorizontal) {
            FrameLayout.LayoutParams(dp(56), dp(4), Gravity.CENTER)
        } else {
            FrameLayout.LayoutParams(dp(4), dp(56), Gravity.CENTER)
        }
        pill.layoutParams = barLp
    }

    private fun createHandleView(isHorizontal: Boolean): Pair<FrameLayout, View> {
        val container = FrameLayout(this)
        val pill = View(this)
        container.addView(pill)
        applyHandleVisual(container, pill, isHorizontal)

        val swipeThresholdPx = dp(32).toFloat()
        var downX = 0f
        var downY = 0f
        var triggered = false

        container.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    triggered = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!triggered) {
                        val dx = event.rawX - downX
                        val dy = event.rawY - downY
                        if (abs(dy) >= abs(dx) && dy > swipeThresholdPx) {
                            triggered = true
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            QuickSwipeAccessibilityService.openQuickSettings()
                        } else if (abs(dx) > abs(dy) && abs(dx) > swipeThresholdPx) {
                            triggered = true
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            QuickSwipeAccessibilityService.openNotifications()
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    triggered = false
                    true
                }
                else -> false
            }
        }
        return container to pill
    }

    private fun upsertHandle(
        current: Pair<FrameLayout, View>?,
        params: WindowManager.LayoutParams,
        isHorizontal: Boolean
    ): Pair<FrameLayout, View>? {
        val wm = windowManager ?: return null
        if (current != null) {
            applyHandleVisual(current.first, current.second, isHorizontal)
            return try {
                wm.updateViewLayout(current.first, params)
                current
            } catch (_: IllegalArgumentException) {
                removeHandle(current)
                addHandle(params, isHorizontal)
            }
        }
        return addHandle(params, isHorizontal)
    }

    private fun addHandle(params: WindowManager.LayoutParams, isHorizontal: Boolean): Pair<FrameLayout, View>? {
        val wm = windowManager ?: return null
        val created = createHandleView(isHorizontal)
        return try {
            wm.addView(created.first, params)
            created
        } catch (_: Exception) {
            null
        }
    }

    private fun removeHandle(pair: Pair<FrameLayout, View>?) {
        val view = pair?.first ?: return
        try {
            windowManager?.removeView(view)
        } catch (_: Exception) {
            // Already removed
        }
    }

    private fun removeAllOverlays() {
        removeHandle(primaryHandle)
        primaryHandle = null
        removeHandle(secondaryHandle)
        secondaryHandle = null
    }

    private fun attachOrUpdateOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        val position = Prefs.getPosition(this)
        val widthPx = dp(Prefs.getWidthDp(this)).coerceAtLeast(16)
        val heightPx = dp(Prefs.getHeightDp(this)).coerceAtLeast(16)
        val offsetPx = dp(Prefs.getOffsetDp(this))
        val topClear = getTopCutoutClearance()

        when (position) {
            HandlePosition.TOP -> {
                val params = buildLayoutParams(Gravity.TOP or Gravity.CENTER_HORIZONTAL, widthPx, heightPx, topClear + offsetPx)
                primaryHandle = upsertHandle(primaryHandle, params, isHorizontal = true)
                removeHandle(secondaryHandle)
                secondaryHandle = null
            }
            HandlePosition.FULL_TOP -> {
                val params = buildLayoutParams(
                    Gravity.TOP or Gravity.CENTER_HORIZONTAL,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    heightPx,
                    topClear + offsetPx
                )
                primaryHandle = upsertHandle(primaryHandle, params, isHorizontal = true)
                removeHandle(secondaryHandle)
                secondaryHandle = null
            }
            HandlePosition.LEFT -> {
                val params = buildLayoutParams(Gravity.TOP or Gravity.START, widthPx, heightPx, topClear + offsetPx)
                primaryHandle = upsertHandle(primaryHandle, params, isHorizontal = false)
                removeHandle(secondaryHandle)
                secondaryHandle = null
            }
            HandlePosition.RIGHT -> {
                val params = buildLayoutParams(Gravity.TOP or Gravity.END, widthPx, heightPx, topClear + offsetPx)
                primaryHandle = upsertHandle(primaryHandle, params, isHorizontal = false)
                removeHandle(secondaryHandle)
                secondaryHandle = null
            }
            HandlePosition.BOTH_EDGES -> {
                val edgeHeight = heightPx.coerceAtMost(getTwoThirdsScreenHeightPx())
                val leftParams = buildLayoutParams(Gravity.TOP or Gravity.START, widthPx, edgeHeight, topClear + offsetPx)
                val rightParams = buildLayoutParams(Gravity.TOP or Gravity.END, widthPx, edgeHeight, topClear + offsetPx)
                primaryHandle = upsertHandle(primaryHandle, leftParams, isHorizontal = false)
                secondaryHandle = upsertHandle(secondaryHandle, rightParams, isHorizontal = false)
            }
        }
    }

    companion object {
        const val ACTION_UPDATE_OVERLAY = "com.nothing.quickswipe.ACTION_UPDATE_OVERLAY"
        const val ACTION_STOP = "com.nothing.quickswipe.ACTION_STOP"
        private const val NOTIFICATION_ID = 1001

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context) {
            val intent = Intent(context, OverlayHandleService::class.java)
            context.startForegroundService(intent)
        }

        fun update(context: Context) {
            if (!isRunning) return
            val intent = Intent(context, OverlayHandleService::class.java).apply {
                action = ACTION_UPDATE_OVERLAY
            }
            context.startService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, OverlayHandleService::class.java).apply {
                action = ACTION_STOP
            }
            if (isRunning) {
                context.startService(intent)
            } else {
                Prefs.setServiceWanted(context, false)
            }
        }
    }
}
