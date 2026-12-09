package com.example

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Display
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.TerminalViewModel
import com.example.ui.XautTerminalScreen
import com.example.ui.components.LaunchSplashScreen
import com.example.ui.components.SecurityAlertLockScreen
import com.example.ui.theme.XautSignalTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Enable dark obsidian edge-to-edge system bars by default
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        // STEP 3: Render Splash -> Security Integrity Gate -> Xaut Signal Institutional Terminal
        setContent {
            val viewModel: TerminalViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            var showLaunchSplash by rememberSaveable { mutableStateOf(true) }

            // Pause background market polling & clock timers when app is backgrounded
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_START -> viewModel.setAppForeground(true)
                        Lifecycle.Event.ON_STOP -> viewModel.setAppForeground(false)
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            LaunchedEffect(uiState.isDarkTheme, showLaunchSplash) {
                if (showLaunchSplash || uiState.isDarkTheme) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    )
                }
            }

            // Anti-Screenshot & Anti-Screen-Recording Gate:
            // Apply FLAG_SECURE for normal members on physical Android devices with a hardware-secure
            // display (bypassing virtual/emulator streaming displays so the preview never renders black).
            // Admin (hyakki_admin) always has full screenshot, copy, and share access.
            LaunchedEffect(uiState.currentUser?.username, uiState.isAdmin) {
                val shouldBlockScreenshots =
                    uiState.currentUser != null &&
                        !uiState.isAdmin &&
                        !isRunningOnEmulator() &&
                        hasSecurePhysicalDisplay()

                if (shouldBlockScreenshots) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            XautSignalTheme(darkTheme = uiState.isDarkTheme) {
                Crossfade(
                    targetState = showLaunchSplash,
                    animationSpec = tween(durationMillis = 350),
                    label = "launch_splash_crossfade"
                ) { isSplashing ->
                    if (isSplashing) {
                        LaunchSplashScreen(
                            onFinished = { showLaunchSplash = false }
                        )
                    } else if (uiState.securityReport.isCompromised) {
                        SecurityAlertLockScreen(report = uiState.securityReport)
                    } else {
                        XautTerminalScreen(
                            uiState = uiState,
                            viewModel = viewModel
                        )
                    }
                }
            }
        }
    }

    private fun isRunningOnEmulator(): Boolean {
        val fingerprint = Build.FINGERPRINT.lowercase()
        val model = Build.MODEL.lowercase()
        val hardware = Build.HARDWARE.lowercase()
        val product = Build.PRODUCT.lowercase()
        val device = Build.DEVICE.lowercase()
        val board = Build.BOARD.lowercase()
        val manufacturer = Build.MANUFACTURER.lowercase()
        val brand = Build.BRAND.lowercase()

        return fingerprint.contains("generic") ||
            fingerprint.contains("unknown") ||
            fingerprint.contains("emulator") ||
            fingerprint.contains("vsoc") ||
            fingerprint.contains("cutf") ||
            fingerprint.contains("aosp_cf") ||
            fingerprint.contains("sdk_gphone") ||
            fingerprint.contains("vbox") ||
            model.contains("google_sdk") ||
            model.contains("emulator") ||
            model.contains("android sdk built for") ||
            model.contains("cuttlefish") ||
            model.contains("vsoc") ||
            model.contains("sdk_gphone") ||
            model.contains("aosp on") ||
            hardware.contains("goldfish") ||
            hardware.contains("ranchu") ||
            hardware.contains("cutf") ||
            hardware.contains("qemu") ||
            hardware.contains("vbox") ||
            hardware.contains("nox") ||
            hardware.contains("ttvm") ||
            product.contains("sdk") ||
            product.contains("emulator") ||
            product.contains("simulator") ||
            product.contains("vsoc") ||
            product.contains("cutf") ||
            product.contains("cf_x86") ||
            product.contains("cf_arm64") ||
            product.contains("aosp_cf") ||
            product.startsWith("aosp_") ||
            product.contains("google_sdk") ||
            product.contains("vbox") ||
            device.contains("generic") ||
            device.contains("emulator") ||
            device.contains("vsoc") ||
            device.contains("cutf") ||
            device.contains("emu64") ||
            board.contains("cutf") ||
            board.contains("goldfish") ||
            board.contains("ranchu") ||
            board == "unknown" ||
            manufacturer.contains("genymotion") ||
            manufacturer == "unknown" ||
            (brand.startsWith("generic") && device.startsWith("generic"))
    }

    private fun hasSecurePhysicalDisplay(): Boolean {
        val activeDisplay: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay
        }
        return activeDisplay != null && (activeDisplay.flags and Display.FLAG_SECURE) != 0
    }
}
