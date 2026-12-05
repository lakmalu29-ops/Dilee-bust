package com.gamebooster.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Choreographer
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import kotlin.concurrent.thread

class FloatingHudService : Service() {

    private lateinit var windowManager: WindowManager
    private var hudView: TextView? = null
    private val handler = Handler(Looper.getMainLooper())

    private var frameCount = 0
    private var lastFpsTimeNs = 0L
    private var currentFps = 0
    @Volatile private var currentPingMs = -1
    @Volatile private var running = true

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (lastFpsTimeNs == 0L) lastFpsTimeNs = frameTimeNanos
            frameCount++
            val elapsedNs = frameTimeNanos - lastFpsTimeNs
            if (elapsedNs >= 1_000_000_000L) {
                currentFps = ((frameCount * 1_000_000_000L) / elapsedNs).toInt()
                frameCount = 0
                lastFpsTimeNs = frameTimeNanos
            }
            if (hudView != null) {
                Choreographer.getInstance().postFrameCallback(this)
            }
        }
    }

    private val updateRunnable = object : Runnable {
        override fun run() {
            val stats = SystemMonitor.getStats(this@FloatingHudService, currentPingMs)
            val pingStr = if (stats.pingMs > 0) "${stats.pingMs}ms" else "--"
            hudView?.text = "FPS: $currentFps | PING: $pingStr | RAM: ${stats.ramUsagePercent}% | ${String.format("%.1f", stats.batteryTempC)}°C"
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        startForegroundNotification()
        showHud()
        thread(isDaemon = true) {
            while (running) {
                currentPingMs = SystemMonitor.measurePingMs()
                try { Thread.sleep(3000L) } catch (_: InterruptedException) { break }
            }
        }
    }

    private fun startForegroundNotification() {
        val channelId = "game_booster_hud"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Game Booster HUD",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val notification = Notification.Builder(this, channelId)
            .setContentTitle("Performance HUD Active")
            .setContentText("Showing live FPS, Ping, RAM & Temperature")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .build()
        startForeground(101, notification)
    }

    private fun showHud() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 24
            y = 100
        }

        val tv = TextView(this).apply {
            setTextColor(Color.parseColor("#00E5FF"))
            setBackgroundColor(Color.parseColor("#CC0B0F19"))
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setPadding(20, 10, 20, 10)
            text = "FPS: -- | PING: -- | RAM: --% | --°C"
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        tv.setOnTouchListener { _: View, event: MotionEvent ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initialX + (event.rawX - initialTouchX).toInt()
                    params.y = initialY + (event.rawY - initialTouchY).toInt()
                    windowManager.updateViewLayout(tv, params)
                    true
                }
                else -> false
            }
        }

        hudView = tv
        windowManager.addView(tv, params)
        Choreographer.getInstance().postFrameCallback(frameCallback)
        handler.post(updateRunnable)
    }

    override fun onDestroy() {
        super.onDestroy()
        running = false
        handler.removeCallbacks(updateRunnable)
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        hudView?.let { windowManager.removeView(it) }
        hudView = null
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
