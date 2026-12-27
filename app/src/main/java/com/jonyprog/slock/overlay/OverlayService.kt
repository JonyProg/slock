package com.jonyprog.slock.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.jonyprog.slock.MainActivity
import com.jonyprog.slock.R
import com.jonyprog.slock.domain.OverlayServiceState
import com.jonyprog.slock.domain.SlockConfig
import com.jonyprog.slock.domain.SlockPreferencesRepository
import com.jonyprog.slock.integration.LiveModulesBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Lean ForegroundService hosting either the floating Eclipse Orb
 * or the adaptive pure-black OLED touch-blocking overlay View.
 */
class OverlayService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var liveModulesJob: Job? = null

    private lateinit var windowManager: WindowManager
    private lateinit var prefsRepo: SlockPreferencesRepository
    private var config: SlockConfig = SlockConfig()

    private var bubbleController: FloatingBubbleController? = null
    private var lockView: BlackLockOverlayView? = null
    private var lockLayoutParams: WindowManager.LayoutParams? = null
    private var currentState: OverlayServiceState = OverlayServiceState.STOPPED

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WindowManager::class.java)
        prefsRepo = SlockPreferencesRepository(this)
        config = prefsRepo.load()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            stopCleanly()
            return START_NOT_STICKY
        }

        val action = intent?.action ?: ACTION_SHOW_BUBBLE
        when (action) {
            ACTION_SHOW_BUBBLE -> {
                config = prefsRepo.load()
                promoteToForeground(buildNotification(OverlayServiceState.FLOATING_BUBBLE))
                showFloatingBubble()
            }

            ACTION_LOCK_NOW -> {
                config = prefsRepo.load()
                promoteToForeground(buildNotification(OverlayServiceState.BLACK_LOCK))
                showBlackLockOverlay()
            }

            ACTION_UNLOCK_TO_BUBBLE -> {
                config = prefsRepo.load()
                promoteToForeground(buildNotification(OverlayServiceState.FLOATING_BUBBLE))
                showFloatingBubble()
            }

            ACTION_RELOAD_CONFIG -> {
                config = prefsRepo.load()
                bubbleController?.updateLockTriggerMode(config.lockTriggerMode)
                lockView?.updateConfig(config)
            }

            ACTION_STOP_SERVICE -> {
                stopCleanly()
            }
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        detachLockOverlay()
        detachBubble()
        serviceScope.cancel()
        currentState = OverlayServiceState.STOPPED
        _serviceState.value = OverlayServiceState.STOPPED
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun showFloatingBubble() {
        if (!Settings.canDrawOverlays(this)) {
            stopCleanly()
            return
        }
        detachLockOverlay()

        if (bubbleController == null) {
            bubbleController = FloatingBubbleController(
                context = this,
                windowManager = windowManager,
                initialXFraction = config.bubbleXFraction,
                initialYFraction = config.bubbleYFraction,
                lockTriggerMode = config.lockTriggerMode,
                onLockRequested = {
                    if (Settings.canDrawOverlays(this)) {
                        promoteToForeground(buildNotification(OverlayServiceState.BLACK_LOCK))
                        showBlackLockOverlay()
                    }
                },
                onCloseRequested = { stopCleanly() },
                onSettingsRequested = {
                    val settingsIntent = Intent(this, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        putExtra(EXTRA_OPEN_SETTINGS, true)
                    }
                    startActivity(settingsIntent)
                },
                onPositionChanged = { xFrac, yFrac ->
                    config = config.copy(bubbleXFraction = xFrac, bubbleYFraction = yFrac)
                    prefsRepo.saveBubblePosition(xFrac, yFrac)
                }
            )
        }
        bubbleController?.attach()
        currentState = OverlayServiceState.FLOATING_BUBBLE
        _serviceState.value = OverlayServiceState.FLOATING_BUBBLE
    }

    private fun showBlackLockOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            stopCleanly()
            return
        }
        detachBubble()
        if (lockView != null) return

        val view = BlackLockOverlayView(
            context = this,
            config = config,
            practiceMode = false,
            onAdaptiveBrightnessChanged = { brightness ->
                val activeView = lockView
                val activeParams = lockLayoutParams
                if (activeView != null && activeParams != null) {
                    activeParams.screenBrightness = brightness
                    runCatching { windowManager.updateViewLayout(activeView, activeParams) }
                }
            },
            onUnlocked = {
                promoteToForeground(buildNotification(OverlayServiceState.FLOATING_BUBBLE))
                showFloatingBubble()
            }
        )

        // Full edge-to-edge coverage (including cutout & system bar insets) plus solid black dim
        // behind the overlay so YouTube video frames or subtitles cannot bleed through.
        @Suppress("DEPRECATION")
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_FULLSCREEN or
                WindowManager.LayoutParams.FLAG_DIM_BEHIND,
            PixelFormat.OPAQUE
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            alpha = 1.0f
            dimAmount = 1.0f
            screenBrightness = if (config.dimOledScreen) 0.28f else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                fitInsetsTypes = 0
                fitInsetsSides = 0
                isFitInsetsIgnoringVisibility = true
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        runCatching {
            windowManager.addView(view, params)
            applyImmersiveMode(view)
            lockView = view
            lockLayoutParams = params
            startObservingLiveModules(view)
            currentState = OverlayServiceState.BLACK_LOCK
            _serviceState.value = OverlayServiceState.BLACK_LOCK
        }.onFailure {
            showFloatingBubble()
        }
    }

    private fun startObservingLiveModules(target: BlackLockOverlayView) {
        liveModulesJob?.cancel()
        liveModulesJob = serviceScope.launch {
            LiveModulesBridge.restTimerState.collect { snap ->
                target.updateRestTimer(snap)
            }
        }
    }

    private fun applyImmersiveMode(view: View) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            view.windowInsetsController?.apply {
                hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            view.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                )
        }
    }

    private fun detachBubble() {
        bubbleController?.detach()
        bubbleController = null
    }

    private fun detachLockOverlay() {
        liveModulesJob?.cancel()
        liveModulesJob = null
        val view = lockView
        lockView = null
        lockLayoutParams = null
        if (view != null) {
            runCatching { windowManager.removeView(view) }
        }
    }

    private fun stopCleanly() {
        detachLockOverlay()
        detachBubble()
        currentState = OverlayServiceState.STOPPED
        _serviceState.value = OverlayServiceState.STOPPED
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun promoteToForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "sLock Overlay",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Zeigt den aktiven Status des schwebenden sLock-Overlays an."
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(state: OverlayServiceState): Notification {
        val openSettingsIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(EXTRA_OPEN_SETTINGS, true)
        }
        val contentPending = PendingIntent.getActivity(
            this,
            0,
            openSettingsIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleAction = if (state == OverlayServiceState.BLACK_LOCK) {
            ACTION_UNLOCK_TO_BUBBLE to "Entsperren"
        } else {
            ACTION_LOCK_NOW to "Sperren"
        }
        val togglePending = PendingIntent.getService(
            this,
            1,
            Intent(this, OverlayService::class.java).apply { action = toggleAction.first },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopPending = PendingIntent.getService(
            this,
            2,
            Intent(this, OverlayService::class.java).apply { action = ACTION_STOP_SERVICE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val statusText = if (state == OverlayServiceState.BLACK_LOCK) {
            "Bildschirm ist gesperrt"
        } else {
            "Eclipse Orb bereit"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_eclipse_keyhole)
            .setContentTitle("sLock aktiv")
            .setContentText(statusText)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(contentPending)
            .addAction(0, toggleAction.second, togglePending)
            .addAction(0, "Beenden", stopPending)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "slock_overlay_channel"
        private const val NOTIFICATION_ID = 4101

        const val EXTRA_OPEN_SETTINGS = "extra_open_settings"

        const val ACTION_SHOW_BUBBLE = "com.jonyprog.slock.action.SHOW_BUBBLE"
        const val ACTION_LOCK_NOW = "com.jonyprog.slock.action.LOCK_NOW"
        const val ACTION_UNLOCK_TO_BUBBLE = "com.jonyprog.slock.action.UNLOCK_TO_BUBBLE"
        const val ACTION_RELOAD_CONFIG = "com.jonyprog.slock.action.RELOAD_CONFIG"
        const val ACTION_STOP_SERVICE = "com.jonyprog.slock.action.STOP_SERVICE"

        private val _serviceState = MutableStateFlow(OverlayServiceState.STOPPED)
        val serviceState: StateFlow<OverlayServiceState> = _serviceState.asStateFlow()

        fun startBubble(context: Context) {
            val intent = Intent(context, OverlayService::class.java).apply {
                action = ACTION_SHOW_BUBBLE
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun reloadConfig(context: Context) {
            if (_serviceState.value == OverlayServiceState.STOPPED) return
            val intent = Intent(context, OverlayService::class.java).apply {
                action = ACTION_RELOAD_CONFIG
            }
            context.startService(intent)
        }

        fun stopOverlay(context: Context) {
            if (_serviceState.value == OverlayServiceState.STOPPED) return
            val intent = Intent(context, OverlayService::class.java).apply {
                action = ACTION_STOP_SERVICE
            }
            context.startService(intent)
        }
    }
}
