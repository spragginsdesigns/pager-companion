package dev.pager.companion

import android.content.Intent
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.WindowManager
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class Phase { Idle, Checking, Offline, Live }

class MainActivity : ComponentActivity() {
    private val networks by lazy { getSystemService(ConnectivityManager::class.java) }
    private var phase by mutableStateOf(Phase.Idle)
    private var route by mutableStateOf<PagerEndpoint?>(null)
    private var pendingRoute by mutableStateOf<PagerEndpoint?>(null)
    private var approvedRoute: PagerEndpoint? = null
    private var wantsConnection = false
    private var dashboard: WebView? = null
    private var probe: Job? = null
    private var routeChange: Job? = null
    private var foreground = false

    private val links = mutableMapOf<Network, LinkProperties>()
    private val monitor = object : ConnectivityManager.NetworkCallback() {
        override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
            val previous = links.put(network, linkProperties)
            if (previous != linkProperties && (phase != Phase.Live || network == route?.network && previous != null)) {
                scheduleRouteCheck()
            }
        }

        override fun onLost(network: Network) {
            links.remove(network)
            if (approvedRoute?.network == network) approvedRoute = null
            if (network == route?.network || network == pendingRoute?.network) {
                offline()
                scheduleRouteCheck()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        wantsConnection = savedInstanceState?.getBoolean("requested") ?: false
        setContent {
            pendingRoute?.let { candidate ->
                PagerMaterialTheme(fieldKit) {
                    AlertDialog(
                        onDismissRequest = ::disconnect,
                        title = { Text("Confirm your Pager") },
                        text = { Text("A page answered at ${candidate.url} without a recognizable Pager name. Open it only if you recognize your Pager’s management network or private route.") },
                        confirmButton = { TextButton(onClick = {
                            approvedRoute = candidate
                            openRoute(candidate)
                        }) { Text("Open device page") } },
                        dismissButton = { TextButton(onClick = ::disconnect) { Text("Cancel") } }
                    )
                }
            }
            BackHandler(enabled = wantsConnection && phase != Phase.Idle) { navigateBack() }
            PagerScreen(phase, ::connect, ::wifiSettings, ::disconnect) {
                val endpoint = route ?: return@PagerScreen
                key(endpoint.network, endpoint.url) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { context ->
                            createDashboard(context, endpoint.url) { failed ->
                                if (dashboard === failed) offline()
                            }.also {
                                dashboard = it
                                it.loadUrl(endpoint.url)
                            }
                        },
                        onRelease = { view ->
                            if (dashboard === view) dashboard = null
                            view.destroy()
                        },
                        update = {}
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        foreground = true
        val request = NetworkRequest.Builder()
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
            .addTransportType(NetworkCapabilities.TRANSPORT_VPN)
            .build()
        networks.registerNetworkCallback(request, monitor, Handler(Looper.getMainLooper()))
        dashboard?.onResume()
        if (wantsConnection) checkRoute()
    }

    override fun onPause() {
        foreground = false
        networks.unregisterNetworkCallback(monitor)
        links.clear()
        cancelChecks()
        dashboard?.onPause()
        super.onPause()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("requested", wantsConnection)
        super.onSaveInstanceState(outState)
    }

    private fun scheduleRouteCheck() {
        if (!foreground || !wantsConnection) return
        routeChange?.cancel()
        routeChange = lifecycleScope.launch {
            delay(350)
            // A new route may have appeared during a probe. Check the latest snapshot.
            probe?.join()
            if (foreground && wantsConnection) checkRoute()
        }
    }

    private fun connect() {
        wantsConnection = true
        checkRoute()
    }

    private fun checkRoute() {
        probe?.cancel()
        if (phase != Phase.Live) phase = Phase.Checking
        probe = lifecycleScope.launch {
            val found = findPagerNetwork(this@MainActivity)
            when {
                found == null -> offline()
                found.recognized || found == approvedRoute -> openRoute(found)
                else -> {
                    offline()
                    pendingRoute = found
                }
            }
        }
    }

    private fun openRoute(endpoint: PagerEndpoint) {
        pendingRoute = null
        if (!networks.bindProcessToNetwork(endpoint.network)) {
            offline()
            return
        }
        route = endpoint
        phase = Phase.Live
    }

    private fun wifiSettings() {
        wantsConnection = true
        startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
    }

    private fun cancelChecks() {
        routeChange?.cancel()
        probe?.cancel()
    }

    private fun offline() {
        approvedRoute = null
        pendingRoute = null
        route = null
        networks.bindProcessToNetwork(null)
        phase = Phase.Offline
    }

    private fun navigateBack() {
        val view = dashboard
        if (phase != Phase.Live || view == null) {
            disconnect()
            return
        }
        view.dismissPagerOverlay { dismissed ->
            if (!dismissed && view === dashboard && phase == Phase.Live) {
                if (view.canGoBack()) view.goBack() else disconnect()
            }
        }
    }

    private fun disconnect() {
        wantsConnection = false
        approvedRoute = null
        pendingRoute = null
        cancelChecks()
        route = null
        networks.bindProcessToNetwork(null)
        phase = Phase.Idle
    }

    override fun onDestroy() {
        networks.bindProcessToNetwork(null)
        super.onDestroy()
    }
}
