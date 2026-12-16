package com.karursdo.pincode

import android.graphics.Color
import android.net.ConnectivityManager
import android.net.Network
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.karursdo.pincode.data.Repo
import com.karursdo.pincode.ui.PinApp
import com.karursdo.pincode.ui.PinTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        Repo.init(applicationContext)
        // Light icons over the navy brand header; dark icons over the white navigation bar.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.WHITE, Color.WHITE),
        )
        setContent { PinTheme { PinApp() } }
        // When the phone gets a connection back, send any changes saved while offline.
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (Repo.outbox.isEmpty()) return
                lifecycleScope.launch { delay(2000); Repo.flushOutbox() }
            }
        }
        runCatching { getSystemService(ConnectivityManager::class.java)?.registerDefaultNetworkCallback(cb) }
        netCallback = cb
    }

    private var netCallback: ConnectivityManager.NetworkCallback? = null

    override fun onDestroy() {
        netCallback?.let { cb -> runCatching { getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(cb) } }
        super.onDestroy()
    }
}
