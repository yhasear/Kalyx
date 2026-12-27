package com.kalyx.app

import android.Manifest
import android.content.pm.ApplicationInfo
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
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.kalyx.app.data.local.PinResult
import com.kalyx.app.data.local.PrivacyPrefs
import com.kalyx.app.data.notifications.KalyxMessagingService
import com.kalyx.app.data.notifications.KalyxNotificationHelper
import com.kalyx.app.data.repository.AuthRepository
import com.kalyx.app.data.repository.LiveModeRepository
import com.kalyx.app.navigation.KalyxNavGraph
import com.kalyx.app.ui.security.AppLockScreen
import com.kalyx.app.ui.security.DecoyWorkspaceScreen
import com.kalyx.app.ui.theme.KalyxTheme
import com.kalyx.app.util.BiometricHelper

class MainActivity : FragmentActivity() {

    private lateinit var privacyPrefs: PrivacyPrefs
    private val authRepo = AuthRepository()
    private val liveRepo = LiveModeRepository()

    private var isLocked by mutableStateOf(false)
    private var isDecoyMode by mutableStateOf(false)
    private var lockError by mutableStateOf<String?>(null)
    private var didLeaveApp = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        FirebaseApp.initializeApp(this)
        val isDebuggable = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val appCheck = FirebaseAppCheck.getInstance()
        if (isDebuggable) {
            appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
        } else {
            appCheck.installAppCheckProviderFactory(PlayIntegrityAppCheckProviderFactory.getInstance())
        }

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

                LaunchedEffect(isLocked, isDecoyMode) {
                    if (!isLocked && !isDecoyMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val granted = ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!granted) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }

                when {
                    isLocked -> {
                        AppLockScreen(
                            errorText = lockError,
                            hasPinConfigured = privacyPrefs.hasPrimaryPin || privacyPrefs.hasDecoyPin,
                            onUnlockClick = { requestUnlock() },
                            onSubmitPin = { handlePinSubmit(it) }
                        )
                    }
                    isDecoyMode -> {
                        DecoyWorkspaceScreen(
                            onLockAgain = {
                                isDecoyMode = false
                                isLocked = true
                                lockError = null
                            }
                        )
                    }
                    else -> {
                        KalyxNavGraph()
                    }
                }
            }
        }

        if (isLocked && !privacyPrefs.hasPrimaryPin && !privacyPrefs.hasDecoyPin) {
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
            isDecoyMode = false
            isLocked = true
            lockError = null
            if (!privacyPrefs.hasPrimaryPin && !privacyPrefs.hasDecoyPin) {
                requestUnlock()
            }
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
            isDecoyMode = false
            lockError = null
        }
    }

    fun setPrimaryPin(pin: String) {
        privacyPrefs.setPrimaryPin(pin)
    }

    fun setDecoyPin(pin: String) {
        privacyPrefs.setDecoyPin(pin)
    }

    private fun handlePinSubmit(pin: String) {
        when (privacyPrefs.verifyPin(pin)) {
            PinResult.PRIMARY -> {
                isDecoyMode = false
                isLocked = false
                lockError = null
            }
            PinResult.DECOY -> {
                isLocked = false
                isDecoyMode = true
                lockError = null
            }
            PinResult.INVALID -> {
                lockError = "Incorrect PIN"
            }
        }
    }

    private fun requestUnlock() {
        lockError = null
        BiometricHelper.prompt(
            activity = this,
            title = "Unlock Kalyx",
            subtitle = "Verify your identity to continue",
            onSuccess = {
                isDecoyMode = false
                isLocked = false
                lockError = null
            },
            onError = { message ->
                lockError = message
            }
        )
    }
}
