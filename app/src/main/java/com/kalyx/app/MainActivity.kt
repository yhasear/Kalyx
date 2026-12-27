package com.kalyx.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.kalyx.app.data.local.PrivacyPrefs
import com.kalyx.app.data.notifications.KalyxMessagingService
import com.kalyx.app.data.notifications.KalyxNotificationHelper
import com.kalyx.app.data.repository.AuthRepository
import com.kalyx.app.data.repository.LiveModeRepository
import com.kalyx.app.navigation.KalyxNavGraph
import com.kalyx.app.ui.security.AppLockScreen
import com.kalyx.app.ui.theme.KalyxTheme
import com.kalyx.app.util.BiometricHelper

class MainActivity : FragmentActivity() {

    private lateinit var privacyPrefs: PrivacyPrefs
    private val authRepo = AuthRepository()
    private val liveRepo = LiveModeRepository()

    private var isLocked by mutableStateOf(false)
    private var lockError by mutableStateOf<String?>(null)
    private var didLeaveApp = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        privacyPrefs = PrivacyPrefs(this)

        KalyxNotificationHelper.createChannels(this)
        KalyxMessagingService.syncCurrentToken()

        applyScreenshotProtection(privacyPrefs.blockScreenshots)
        isLocked = privacyPrefs.appLockEnabled

        enableEdgeToEdge()
        setContent {
            KalyxTheme {
                val notificationPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { /* User allowed or denied; FCM token sync works either way */ }

                LaunchedEffect(isLocked) {
                    if (!isLocked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val granted = ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!granted) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }

                if (isLocked) {
                    AppLockScreen(
                        errorText = lockError,
                        onUnlockClick = { requestUnlock() }
                    )
                } else {
                    KalyxNavGraph()
                }
            }
        }

        if (isLocked) {
            requestUnlock()
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            authRepo.currentUser?.uid?.let { liveRepo.setOffline(it) }
            if (privacyPrefs.appLockEnabled) {
                didLeaveApp = true
            }
        }
    }

    override fun onStart() {
        super.onStart()
        authRepo.currentUser?.uid?.let {
            liveRepo.setOnline(it)
            KalyxMessagingService.syncCurrentToken()
        }
        if (privacyPrefs.appLockEnabled && didLeaveApp) {
            didLeaveApp = false
            isLocked = true
            lockError = null
            requestUnlock()
        }
    }

    fun applyScreenshotProtection(enabled: Boolean) {
        privacyPrefs.blockScreenshots = enabled
        if (enabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    fun setAppLockEnabled(enabled: Boolean) {
        privacyPrefs.appLockEnabled = enabled
        if (!enabled) {
            isLocked = false
            lockError = null
        }
    }

    private fun requestUnlock() {
        lockError = null
        BiometricHelper.prompt(
            activity = this,
            title = "Unlock Kalyx",
            subtitle = "Verify your identity to continue",
            onSuccess = {
                isLocked = false
                lockError = null
            },
            onError = { message ->
                lockError = message
            }
        )
    }
}
