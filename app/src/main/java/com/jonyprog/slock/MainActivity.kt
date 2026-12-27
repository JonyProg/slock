package com.jonyprog.slock

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.jonyprog.slock.domain.SlockConfig
import com.jonyprog.slock.domain.SlockPreferencesRepository
import com.jonyprog.slock.integration.YouTubeAdSkipService
import com.jonyprog.slock.overlay.OverlayService
import com.jonyprog.slock.ui.SlockSetupScreen
import com.jonyprog.slock.ui.SlockTheme

class MainActivity : ComponentActivity() {

    private lateinit var prefsRepo: SlockPreferencesRepository
    private var configState by mutableStateOf(SlockConfig())
    private var hasOverlayPermission by mutableStateOf(false)
    private var hasNotificationListenerAccess by mutableStateOf(false)
    private var hasYouTubeSkipAccess by mutableStateOf(false)
    private var showPracticeModal by mutableStateOf(false)
    private var waitingForOverlayPermissionResult = false

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        // Notification permission is optional; overlay works regardless.
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        prefsRepo = SlockPreferencesRepository(this)
        configState = prefsRepo.load()
        refreshPermissions()

        val openedSettingsExplicitly = intent?.getBooleanExtra(OverlayService.EXTRA_OPEN_SETTINGS, false) == true

        if (!openedSettingsExplicitly && hasOverlayPermission && configState.hasCompletedOnboarding) {
            OverlayService.startBubble(this)
            finish()
            return
        }

        requestNotificationPermissionIfNeeded()

        setContent {
            val overlayState by OverlayService.serviceState.collectAsState()
            SlockTheme {
                SlockSetupScreen(
                    config = configState,
                    hasOverlayPermission = hasOverlayPermission,
                    hasNotificationListenerAccess = hasNotificationListenerAccess,
                    hasYouTubeSkipAccess = hasYouTubeSkipAccess,
                    overlayState = overlayState,
                    showPracticeModal = showPracticeModal,
                    onRequestOverlayPermission = ::openOverlayPermissionSettings,
                    onRequestNotificationListenerAccess = ::openNotificationListenerSettings,
                    onRequestYouTubeSkipAccess = ::openAccessibilitySettings,
                    onStartBubble = ::startFloatingBubbleAndExit,
                    onStopOverlay = { OverlayService.stopOverlay(this) },
                    onSelectLockTriggerMode = { mode ->
                        updateConfig(configState.copy(lockTriggerMode = mode))
                    },
                    onSelectUnlockMode = { mode ->
                        updateConfig(configState.copy(unlockMode = mode))
                    },
                    onToggleDimOled = { enabled ->
                        updateConfig(configState.copy(dimOledScreen = enabled))
                    },
                    onToggleShowClock = { enabled ->
                        updateConfig(configState.copy(showClock = enabled))
                    },
                    onToggleHaptics = { enabled ->
                        updateConfig(configState.copy(hapticFeedback = enabled))
                    },
                    onToggleElRhinoTimer = { enabled ->
                        updateConfig(configState.copy(enableElRhinoTimer = enabled))
                    },
                    onToggleYouTubeAdSkip = { enabled ->
                        updateConfig(configState.copy(enableYouTubeAdSkip = enabled))
                    },
                    onOpenPractice = { showPracticeModal = true },
                    onClosePractice = { showPracticeModal = false }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        refreshPermissions()
    }

    override fun onResume() {
        super.onResume()
        val previouslyGranted = hasOverlayPermission
        refreshPermissions()
        if (waitingForOverlayPermissionResult && hasOverlayPermission && !previouslyGranted) {
            waitingForOverlayPermissionResult = false
            updateConfig(configState.copy(hasCompletedOnboarding = true))
        }
    }

    private fun refreshPermissions() {
        hasOverlayPermission = Settings.canDrawOverlays(this)
        hasNotificationListenerAccess =
            NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)
        hasYouTubeSkipAccess = isYouTubeAdSkipServiceEnabled()
    }

    private fun isYouTubeAdSkipServiceEnabled(): Boolean {
        val expected = ComponentName(this, YouTubeAdSkipService::class.java).flattenToString()
        val enabled = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
    }

    private fun updateConfig(updated: SlockConfig) {
        configState = updated
        prefsRepo.save(updated)
        OverlayService.reloadConfig(this)
    }

    private fun startFloatingBubbleAndExit() {
        if (!Settings.canDrawOverlays(this)) {
            openOverlayPermissionSettings()
            return
        }
        updateConfig(configState.copy(hasCompletedOnboarding = true))
        OverlayService.startBubble(this)
        finish()
    }

    private fun openOverlayPermissionSettings() {
        waitingForOverlayPermissionResult = true
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        runCatching { startActivity(intent) }
    }

    private fun openNotificationListenerSettings() {
        runCatching { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
    }

    private fun openAccessibilitySettings() {
        runCatching { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
