package com.jonyprog.slock

import android.Manifest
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
import androidx.core.content.ContextCompat
import com.jonyprog.slock.domain.SlockConfig
import com.jonyprog.slock.domain.SlockPreferencesRepository
import com.jonyprog.slock.overlay.OverlayService
import com.jonyprog.slock.ui.SlockSetupScreen
import com.jonyprog.slock.ui.SlockTheme

class MainActivity : ComponentActivity() {

    private lateinit var prefsRepo: SlockPreferencesRepository
    private var configState by mutableStateOf(SlockConfig())
    private var hasOverlayPermission by mutableStateOf(false)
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
        hasOverlayPermission = Settings.canDrawOverlays(this)

        val openedSettingsExplicitly = intent?.getBooleanExtra(OverlayService.EXTRA_OPEN_SETTINGS, false) == true

        // Direct launch behavior: once overlay permission & setup exist, immediately show
        // the draggable floating bubble and close the launcher window seamlessly.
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
                    overlayState = overlayState,
                    showPracticeModal = showPracticeModal,
                    onRequestOverlayPermission = ::openOverlayPermissionSettings,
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
                    onOpenPractice = { showPracticeModal = true },
                    onClosePractice = { showPracticeModal = false }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        hasOverlayPermission = Settings.canDrawOverlays(this)
    }

    override fun onResume() {
        super.onResume()
        val grantedNow = Settings.canDrawOverlays(this)
        hasOverlayPermission = grantedNow
        if (waitingForOverlayPermissionResult && grantedNow) {
            waitingForOverlayPermissionResult = false
            updateConfig(configState.copy(hasCompletedOnboarding = true))
        }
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
