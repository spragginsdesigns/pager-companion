package dev.pager.companion

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.RouteInfo
import android.os.Build
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.Proxy
import java.net.URI
import java.net.URL
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.resume
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val PAGER_PORT = 1471
const val PAGER_URL = "http://172.16.52.1:$PAGER_PORT/"

private const val CONNECT_TIMEOUT_MS = 2_500
private const val READ_TIMEOUT_MS = 2_500
private const val PROBE_TIMEOUT_MS = 5_500L
private const val DISCOVERY_TIMEOUT_MS = 12_000L
private const val MAX_PREFIX_BYTES = 8_192

internal data class PagerEndpoint(val network: Network, val url: String, val recognized: Boolean)

private data class PagerCandidate(
    val network: Network,
    val url: URL,
    val route: RouteInfo,
)

private val routePriority = compareByDescending<PagerCandidate> {
    !it.route.isDefaultRoute && it.route.gateway?.isAnyLocalAddress != false
}.thenByDescending { it.route.destination.prefixLength }

internal suspend fun findPagerNetwork(context: Context): PagerEndpoint? = withContext(Dispatchers.IO) {
    val connectivity = context.getSystemService(ConnectivityManager::class.java) ?: return@withContext null
    var unrecognizedEndpoint: PagerEndpoint? = null
    withTimeoutOrNull(DISCOVERY_TIMEOUT_MS) {
        val candidates = try {
            pagerCandidates(connectivity)
        } catch (_: SecurityException) {
            return@withTimeoutOrNull null
        }
        // The first request on a cold local Wi-Fi route can time out while the peer wakes.
        // Give the best on-link route one more attempt within the same Connect action.
        val first = candidates.firstOrNull()
        for (candidate in candidates) {
            var response = candidate.network.probePager(candidate.url)
            if (response == null && candidate == first && !candidate.route.isDefaultRoute) {
                delay(250)
                response = candidate.network.probePager(candidate.url)
            }
            if (response == null) continue
            val endpoint = PagerEndpoint(
                candidate.network,
                candidate.url.toString(),
                recognized = response == PagerResponse.Recognized,
            )
            if (endpoint.recognized) return@withTimeoutOrNull endpoint
            if (unrecognizedEndpoint == null) unrecognizedEndpoint = endpoint
        }
        null
    } ?: unrecognizedEndpoint
}

// This is a one-time snapshot for each check. The activity monitors subsequent changes.
@Suppress("DEPRECATION")
private fun pagerCandidates(connectivity: ConnectivityManager): List<PagerCandidate> {
    val networkRoutes = connectivity.allNetworks.mapNotNull { network ->
        val capabilities = connectivity.getNetworkCapabilities(network) ?: return@mapNotNull null
        if (!capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
            !capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) &&
            !capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        ) {
            return@mapNotNull null
        }

        network to connectivity.getLinkProperties(network)?.routes.orEmpty()
    }

    val lanUrl = BuildConfig.PAGER_LAN_HOST.takeIf { it.isNotEmpty() }?.let { "http://$it:$PAGER_PORT/" }
    val routesByEndpoint = listOfNotNull(PAGER_URL, lanUrl).distinct().map { endpoint ->
        val url = URL(endpoint)
        val address = InetAddress.getByName(url.host)
        networkRoutes.mapNotNull { (network, routes) ->
            val route = routes.filter { it.matches(address) }.maxByOrNull { it.destination.prefixLength }
                ?: return@mapNotNull null
            if (Build.VERSION.SDK_INT >= 33 && route.type != RouteInfo.RTN_UNICAST) return@mapNotNull null
            if (endpoint != PAGER_URL && route.isDefaultRoute) return@mapNotNull null

            PagerCandidate(network, url, route)
        }.sortedWith(routePriority)
    }

    // Try the best route for each address before spending the budget on fallback routes.
    return routesByEndpoint.mapNotNull { it.firstOrNull() }.sortedWith(routePriority) +
        routesByEndpoint.flatMap { it.drop(1) }.sortedWith(routePriority)
}

private suspend fun Network.probePager(url: URL): PagerResponse? = withTimeoutOrNull(PROBE_TIMEOUT_MS) {
    val connection = try {
        openConnection(url, Proxy.NO_PROXY) as HttpURLConnection
    } catch (_: IOException) {
        return@withTimeoutOrNull null
    } catch (_: SecurityException) {
        return@withTimeoutOrNull null
    }

    suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation {
            // The activity can cancel this check from the main thread.
            Dispatchers.IO.dispatch(EmptyCoroutineContext, Runnable { connection.disconnect() })
        }
        val response = try {
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.setRequestProperty("Accept", "text/html")
            connection.setRequestProperty("Connection", "close")
            if (continuation.isActive) classifyPagerResponse(connection) else null
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        } finally {
            connection.disconnect()
        }
        continuation.resume(response)
    }
}

internal enum class PagerResponse { Recognized, Unrecognized }

internal fun classifyPagerResponse(connection: HttpURLConnection): PagerResponse? {
    return when (connection.responseCode) {
        HttpURLConnection.HTTP_OK -> {
            val mimeType = connection.getHeaderField("Content-Type")?.substringBefore(';')?.trim()
            if (mimeType.equals("text/html", ignoreCase = true)) readPagerHtml(connection) else null
        }
        301, 302, 303, 307, 308 -> {
            val origin = connection.url.toString()
            if (isPagerRedirect(origin, connection.getHeaderField("Location"))) PagerResponse.Unrecognized else null
        }
        else -> null
    }
}

private fun readPagerHtml(connection: HttpURLConnection): PagerResponse? = connection.inputStream.use { input ->
    val prefix = ByteArray(MAX_PREFIX_BYTES)
    var bytesRead = 0
    while (bytesRead < prefix.size) {
        val count = input.read(prefix, bytesRead, prefix.size - bytesRead)
        if (count < 0) break
        bytesRead += count
        val html = String(prefix, 0, bytesRead, Charsets.UTF_8)
        if (html.contains("Virtual Pager", ignoreCase = true) ||
            html.contains("WiFi Pineapple Pager", ignoreCase = true) ||
            html.contains("Wi-Fi Pineapple Pager", ignoreCase = true)
        ) {
            return@use PagerResponse.Recognized
        }
    }
    if (bytesRead == 0) null else PagerResponse.Unrecognized
}

private fun isPagerRedirect(origin: String, location: String?): Boolean {
    if (location.isNullOrBlank()) return false
    return try {
        val pagerOrigin = URI.create(origin)
        val destination = pagerOrigin.resolve(location)
        destination != pagerOrigin && isPagerUrl(destination.toString(), origin)
    } catch (_: IllegalArgumentException) {
        false
    }
}
