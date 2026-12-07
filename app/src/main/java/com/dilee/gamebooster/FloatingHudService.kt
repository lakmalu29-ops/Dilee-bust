package com.dilee.gamebooster

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Choreographer
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.concurrent.thread
import kotlin.math.abs

class FloatingHudService : Service() {

    private lateinit var windowManager: WindowManager
    private var rootContainer: FrameLayout? = null
    private var handleView: LinearLayout? = null
    private var sidebarView: LinearLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private var fpsValTv: TextView? = null
    private var pingValTv: TextView? = null
    private var ramValTv: TextView? = null
    private var tempValTv: TextView? = null
    private var statusTv: TextView? = null
    private var dndBtn: Button? = null

    private val handler = Handler(Looper.getMainLooper())
    private var isExpanded = false
    private var smartCleanEnabled = true
    private var lastAutoCleanMs = 0L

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
            if (rootContainer != null) {
                Choreographer.getInstance().postFrameCallback(this)
            }
        }
    }

    private val updateRunnable = object : Runnable {
        override fun run() {
            val stats = SystemMonitor.getStats(this@FloatingHudService, currentPingMs)
            fpsValTv?.text = "$currentFps"
            pingValTv?.text = if (stats.pingMs > 0) "${stats.pingMs}ms" else "--"
            ramValTv?.text = "${stats.ramUsagePercent}%"
            tempValTv?.text = "${String.format("%.1f", stats.batteryTempC)}°C"

            // Smart Auto-Clean: ONLY clean when RAM >= 80% and at least 35s since last clean (keeps CPU cool!)
            val now = System.currentTimeMillis()
            if (smartCleanEnabled && stats.ramUsagePercent >= 80 && (now - lastAutoCleanMs) >= 35_000L) {
                lastAutoCleanMs = now
                thread(isDaemon = true) {
                    val freed = SystemMonitor.safeTrimMemory(this@FloatingHudService)
                    handler.post {
                        statusTv?.text = "Auto-Cleaned +${freed}MB"
                    }
                }
            }

            handler.postDelayed(this, 1000L)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        smartCleanEnabled = intent?.getBooleanExtra("smart_clean", true) ?: true
        return START_STICKY
    }

    override fun onCreate() {
        super.onCreate()
        startForegroundNotification()
        showSidebarOverlay()
        thread(isDaemon = true) {
            while (running) {
                currentPingMs = SystemMonitor.measurePingMs()
                try { Thread.sleep(3000L) } catch (_: InterruptedException) { break }
            }
        }
    }

    private fun startForegroundNotification() {
        val channelId = "dilee_hud"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Dilee Booster Sidebar", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val notification = Notification.Builder(this, channelId)
            .setContentTitle("Dilee Booster Gaming Sidebar")
            .setContentText("Swipe or tap the edge bar in-game")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .build()
        startForeground(101, notification)
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun boxBg(colorHex: String, strokeHex: String? = null, radiusDp: Int = 12): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(colorHex))
            if (strokeHex != null) setStroke(dp(1), Color.parseColor(strokeHex))
            cornerRadius = dp(radiusDp).toFloat()
        }
    }

    private fun showSidebarOverlay() {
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
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            x = 0
            y = -80
        }
        layoutParams = params

        val root = FrameLayout(this)

        // 1. Sleek Edge Handle (pull/tap to open sidebar)
        val handle = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#CC0A0F1E"))
                setStroke(dp(1), Color.parseColor("#FF2A54"))
                cornerRadii = floatArrayOf(0f, 0f, dp(14).toFloat(), dp(14).toFloat(), dp(14).toFloat(), dp(14).toFloat(), 0f, 0f)
            }
            layoutParams = FrameLayout.LayoutParams(dp(24), dp(76))
        }
        val handleIcon = TextView(this).apply {
            text = "⚡\n›"
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#00E5FF"))
            typeface = Typeface.DEFAULT_BOLD
        }
        handle.addView(handleIcon)

        var startY = 0
        var touchStartX = 0f
        var touchStartY = 0f
        var moved = false
        handle.setOnTouchListener { _, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    startY = params.y
                    touchStartX = ev.rawX
                    touchStartY = ev.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = ev.rawY - touchStartY
                    val dx = ev.rawX - touchStartX
                    if (dx > dp(24)) {
                        toggleSidebar(true)
                        true
                    } else {
                        if (abs(dy) > dp(6)) moved = true
                        params.y = startY + dy.toInt()
                        windowManager.updateViewLayout(root, params)
                        true
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) toggleSidebar(true)
                    true
                }
                else -> false
            }
        }

        // 2. Expanded Gaming Sidebar Panel
        val sidebar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = boxBg("#EE080C18", "#FF2A54", 16)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = FrameLayout.LayoutParams(dp(225), FrameLayout.LayoutParams.WRAP_CONTENT)
            visibility = View.GONE
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                .apply { bottomMargin = dp(8) }
        }
        val titleTv = TextView(this).apply {
            text = "⚡ DILEE TURBO"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#FF2A54"))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val closeBtn = Button(this).apply {
            text = "✕"
            textSize = 12f
            setTextColor(Color.WHITE)
            background = boxBg("#1E293B", null, 8)
            setPadding(0, 0, 0, 0)
            minWidth = 0; minimumWidth = 0; minHeight = 0; minimumHeight = 0
            layoutParams = LinearLayout.LayoutParams(dp(28), dp(28))
            setOnClickListener { toggleSidebar(false) }
        }
        header.addView(titleTv)
        header.addView(closeBtn)
        sidebar.addView(header)

        // 2x2 Telemetry Grid
        fun makeStatCard(label: String, colorHex: String): Pair<LinearLayout, TextView> {
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = boxBg("#111827", "#1E293B", 10)
                setPadding(dp(6), dp(6), dp(6), dp(6))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    setMargins(dp(3), dp(3), dp(3), dp(3))
                }
            }
            val lTv = TextView(this).apply {
                text = label
                textSize = 9f
                setTextColor(Color.parseColor("#94A3B8"))
                typeface = Typeface.DEFAULT_BOLD
            }
            val vTv = TextView(this).apply {
                text = "--"
                textSize = 14f
                setTextColor(Color.parseColor(colorHex))
                typeface = Typeface.DEFAULT_BOLD
            }
            box.addView(lTv)
            box.addView(vTv)
            return box to vTv
        }

        val row1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val (fpsBox, fpsTv) = makeStatCard("FPS", "#00E5FF")
        val (pingBox, pingTv) = makeStatCard("PING", "#10B981")
        fpsValTv = fpsTv; pingValTv = pingTv
        row1.addView(fpsBox); row1.addView(pingBox)

        val row2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val (ramBox, ramTv) = makeStatCard("RAM", "#FBBF24")
        val (tempBox, tempTv) = makeStatCard("TEMP", "#FF2A54")
        ramValTv = ramTv; tempValTv = tempTv
        row2.addView(ramBox); row2.addView(tempBox)

        sidebar.addView(row1)
        sidebar.addView(row2)

        statusTv = TextView(this).apply {
            text = if (smartCleanEnabled) "Smart Clean: ON (≥80%)" else "Smart Clean: OFF"
            textSize = 10f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, dp(6), 0, dp(6))
        }
        sidebar.addView(statusTv)

        val boostBtn = Button(this).apply {
            text = "⚡ BOOST RAM NOW"
            textSize = 12f
            isAllCaps = false
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#05070E"))
            background = boxBg("#00E5FF", null, 10)
            minHeight = 0; minimumHeight = 0
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(36)).apply {
                bottomMargin = dp(6)
            }
            setOnClickListener {
                thread(isDaemon = true) {
                    val freed = SystemMonitor.safeTrimMemory(this@FloatingHudService)
                    handler.post {
                        statusTv?.text = "Boosted! +${freed}MB freed"
                        Toast.makeText(this@FloatingHudService, "+${freed} MB RAM freed!", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
        sidebar.addView(boostBtn)

        // Bottom quick controls: DND + Brightness - / + (manual only, never auto-boosted!)
        val quickRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        dndBtn = Button(this).apply {
            val on = BoosterController.isDndEnabled(this@FloatingHudService)
            text = if (on) "🔕 DND ON" else "🔔 DND"
            textSize = 11f
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = boxBg(if (on) "#7F1D1D" else "#1E293B", null, 8)
            minWidth = 0; minimumWidth = 0; minHeight = 0; minimumHeight = 0
            layoutParams = LinearLayout.LayoutParams(0, dp(32), 1.4f).apply { rightMargin = dp(4) }
            setOnClickListener {
                if (!BoosterController.hasDndPermission(this@FloatingHudService)) {
                    BoosterController.requestDndPermission(this@FloatingHudService)
                } else {
                    val next = !BoosterController.isDndEnabled(this@FloatingHudService)
                    BoosterController.setDndEnabled(this@FloatingHudService, next)
                    text = if (next) "🔕 DND ON" else "🔔 DND"
                    background = boxBg(if (next) "#7F1D1D" else "#1E293B", null, 8)
                }
            }
        }

        fun adjustBrightness(delta: Int) {
            if (!BoosterController.hasWriteSettingsPermission(this)) {
                BoosterController.requestWriteSettingsPermission(this)
                return
            }
            val cur = runCatching { Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS) }.getOrDefault(128)
            val curPct = (cur * 100 / 255).coerceIn(10, 100)
            BoosterController.setBrightnessPercent(this, (curPct + delta).coerceIn(10, 100))
        }

        val dimBtn = Button(this).apply {
            text = "☀-"
            textSize = 11f
            setTextColor(Color.WHITE)
            background = boxBg("#1E293B", null, 8)
            minWidth = 0; minimumWidth = 0; minHeight = 0; minimumHeight = 0
            layoutParams = LinearLayout.LayoutParams(0, dp(32), 0.8f).apply { rightMargin = dp(4) }
            setOnClickListener { adjustBrightness(-15) }
        }
        val brightBtn = Button(this).apply {
            text = "☀+"
            textSize = 11f
            setTextColor(Color.WHITE)
            background = boxBg("#1E293B", null, 8)
            minWidth = 0; minimumWidth = 0; minHeight = 0; minimumHeight = 0
            layoutParams = LinearLayout.LayoutParams(0, dp(32), 0.8f)
            setOnClickListener { adjustBrightness(15) }
        }

        quickRow.addView(dndBtn)
        quickRow.addView(dimBtn)
        quickRow.addView(brightBtn)
        sidebar.addView(quickRow)

        root.addView(handle)
        root.addView(sidebar)
        rootContainer = root
        handleView = handle
        sidebarView = sidebar

        windowManager.addView(root, params)
        Choreographer.getInstance().postFrameCallback(frameCallback)
        handler.post(updateRunnable)
    }

    private fun toggleSidebar(expand: Boolean) {
        isExpanded = expand
        handleView?.visibility = if (expand) View.GONE else View.VISIBLE
        sidebarView?.visibility = if (expand) View.VISIBLE else View.GONE
    }

    override fun onDestroy() {
        super.onDestroy()
        running = false
        handler.removeCallbacks(updateRunnable)
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        rootContainer?.let { windowManager.removeView(it) }
        rootContainer = null
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
