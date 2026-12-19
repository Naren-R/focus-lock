package com.example.focuslock

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.graphics.toColorInt
import java.util.Locale

class FocusLockService : Service() {

    companion object {
        const val EXTRA_MINUTES = "extra_minutes"
        const val EXTRA_END_TIME_MS = "extra_end_time_ms"
        const val CHANNEL_ID = "focus_lock_channel"
        const val NOTIFICATION_ID = 1001
        private const val POLL_INTERVAL_MS = 350L
    }

    private val handler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var countdownTextView: TextView? = null
    private var isOverlayShowing = false

    private var lockEndTimeMs: Long = 0L
    private var lastDetectedPackage: String = ""
    private var allowedPackages: Set<String> = emptySet()

    private val monitorRunnable = object : Runnable {
        override fun run() {
            val remainingMs = lockEndTimeMs - System.currentTimeMillis()
            if (remainingMs <= 0) {
                LockPreferences.clearLock(this@FocusLockService)
                stopSelf()
                return
            }

            // 1. Update notification & overlay countdown text
            val timeText = formatTime(remainingMs)
            updateNotification(timeText)
            countdownTextView?.text = timeText

            // 2. Check which app is currently in the foreground
            val currentPkg = getForegroundPackage()
            if (currentPkg != null) {
                lastDetectedPackage = currentPkg
                //android.util.Log.d("FocusLock", "Foreground app: $lastDetectedPackage")
            }

            val shouldBlock = lastDetectedPackage.isNotEmpty() &&
                    !allowedPackages.contains(lastDetectedPackage)

            if (shouldBlock && !isOverlayShowing) {
                showOverlay(timeText)
            } else if (!shouldBlock && isOverlayShowing) {
                hideOverlay()
            }

            handler.postDelayed(this, POLL_INTERVAL_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
        allowedPackages = buildAllowlist()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val now = System.currentTimeMillis()
        val passedEndTime = intent?.getLongExtra(EXTRA_END_TIME_MS, 0L) ?: 0L
        val savedEndTime = LockPreferences.getLockEndTime(this)

        lockEndTimeMs = when {
            passedEndTime > now -> passedEndTime
            (intent == null) && (savedEndTime > now) -> savedEndTime
            intent != null -> {
                val minutes = intent.getIntExtra(EXTRA_MINUTES, 10)
                now + (minutes * 60_000L)
            }
            else -> {
                LockPreferences.clearLock(this)
                stopSelf()
                return START_NOT_STICKY
            }
        }

        // Persist to disk so a reboot or process kill can't bypass it
        LockPreferences.saveLockEndTime(this, lockEndTimeMs)

        val remainingMs = (lockEndTimeMs - now).coerceAtLeast(0L)
        val notification = buildNotification(formatTime(remainingMs))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        handler.removeCallbacks(monitorRunnable)
        handler.post(monitorRunnable)

        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(monitorRunnable)
        hideOverlay()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    /**
     * Allowlist: ONLY this app, the home launcher, default Phone/Dialer, and default SMS app.
     * Everything else (social media, browsers, Play Store, Settings) is blocked.
     */
    private fun buildAllowlist(): Set<String> {
        val allowed = mutableSetOf(packageName)

        // Default Phone / Dialer app
        val telecomManager = getSystemService(TELECOM_SERVICE) as? TelecomManager
        telecomManager?.defaultDialerPackage?.let { allowed.add(it) }

        // Default SMS / Messages app
        Telephony.Sms.getDefaultSmsPackage(this)?.let { allowed.add(it) }

        // System UI (status bar, incoming call screen) & Home Launcher
        allowed.add("com.android.systemui")
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        packageManager.resolveActivity(homeIntent, 0)?.activityInfo?.packageName?.let {
            allowed.add(it)
        }

        // Common Google/Samsung dialer fallbacks just in case
        allowed.add("com.google.android.dialer")
        allowed.add("com.samsung.android.dialer")
        allowed.add("com.samsung.android.incallui")
        allowed.add("com.android.incallui")

        // Google Messages & Samsung Messages fallbacks
        allowed.add("com.google.android.apps.messaging")
        allowed.add("com.samsung.android.messaging")

        // Gemini app
        allowed.add("com.google.android.googlequicksearchbox")
        allowed.add("com.whatsapp")

        return allowed
    }

    private fun getForegroundPackage(): String? {
        val usm = getSystemService(USAGE_STATS_SERVICE) as UsageStatsManager
        val endTime = System.currentTimeMillis()
        val startTime = endTime - 10_000L // look back 10 seconds

        val events = usm.queryEvents(startTime, endTime)
        val event = UsageEvents.Event()
        var latestPkg: String? = null

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                latestPkg = event.packageName
            }
        }
        return latestPkg
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun showOverlay(timeText: String) {
        if (!Settings.canDrawOverlays(this)) return

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor("#F507090C".toColorInt())
            setPadding(dp(24), dp(32), dp(24), dp(32))
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable().apply {
                setColor("#11151B".toColorInt())
                cornerRadius = dp(28).toFloat()
                setStroke(dp(1), "#232B36".toColorInt())
            }
            setPadding(dp(28), dp(36), dp(28), dp(32))
        }

        val badge = TextView(this).apply {
            text = getString(R.string.overlay_badge)
            setTextColor("#6EE7B7".toColorInt())
            textSize = 11f
            letterSpacing = 0.14f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor("#0E2A22".toColorInt())
                cornerRadius = dp(50).toFloat()
                setStroke(dp(1), "#5534D399".toColorInt())
            }
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }

        val title = TextView(this).apply {
            text = getString(R.string.overlay_title)
            setTextColor("#F8FAFC".toColorInt())
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(0, dp(24), 0, dp(4))
        }

        val remainingLabel = TextView(this).apply {
            text = getString(R.string.overlay_remaining_label)
            setTextColor("#64748B".toColorInt())
            textSize = 11f
            letterSpacing = 0.16f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(0, dp(20), 0, dp(4))
        }

        val timer = TextView(this).apply {
            text = timeText
            setTextColor("#6EE7B7".toColorInt())
            textSize = 62f
            typeface = Typeface.DEFAULT_BOLD
            fontFeatureSettings = "tnum"
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(16))
        }
        countdownTextView = timer

        val divider = View(this).apply {
            setBackgroundColor("#232B36".toColorInt())
        }

        val subtitle = TextView(this).apply {
            text = getString(R.string.overlay_subtitle)
            setTextColor("#94A3B8".toColorInt())
            textSize = 14f
            gravity = Gravity.CENTER
            setLineSpacing(dp(4).toFloat(), 1f)
            setPadding(0, dp(20), 0, dp(28))
        }

        val homeBtn = Button(this).apply {
            text = getString(R.string.overlay_go_home)
            isAllCaps = false
            setTextColor("#042F2E".toColorInt())
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                setColor("#34D399".toColorInt())
                cornerRadius = dp(18).toFloat()
            }
            setPadding(dp(24), dp(16), dp(24), dp(16))
            setOnClickListener {
                hideOverlay()
                val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_HOME)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                startActivity(homeIntent)
            }
        }

        card.addView(
            badge,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
        card.addView(title)
        card.addView(remainingLabel)
        card.addView(timer)
        card.addView(
            divider,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)),
        )
        card.addView(subtitle)
        card.addView(
            homeBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )

        root.addView(
            card,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        )

        overlayView = root
        try {
            windowManager?.addView(overlayView, params)
            isOverlayShowing = true
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun hideOverlay() {
        if (!isOverlayShowing) return
        try {
            overlayView?.let { windowManager?.removeView(it) }
        } catch (_: Exception) {
        } finally {
            overlayView = null
            countdownTextView = null
            isOverlayShowing = false
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Focus Lock Timer",
            NotificationManager.IMPORTANCE_LOW,
        )
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(timeText: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Focus Lock Active")
            .setContentText("Remaining: $timeText")
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(timeText: String) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(timeText))
    }

    private fun formatTime(ms: Long): String {
        val totalSeconds = (ms / 1000).coerceAtLeast(0)
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
    }
}