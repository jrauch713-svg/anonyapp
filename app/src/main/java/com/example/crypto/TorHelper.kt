package com.example.crypto

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.Socket
import java.util.concurrent.TimeUnit

object TorHelper {

    const val ORBOT_PACKAGE = "org.torproject.android"
    const val DEFAULT_HTTP_PORT = 8118
    const val DEFAULT_SOCKS_PORT = 9050

    /**
     * Probe a local port to see if Orbot or another Tor client is actively listening.
     * This is a real, live network socket check.
     */
    suspend fun isPortOpen(host: String = "127.0.0.1", port: Int): Boolean = withContext(Dispatchers.IO) {
        var socket: Socket? = null
        try {
            socket = Socket()
            socket.connect(InetSocketAddress(host, port), 600) // 600ms timeout
            true
        } catch (e: Exception) {
            false
        } finally {
            try {
                socket?.close()
            } catch (ignored: Exception) {}
        }
    }

    /**
     * Executes an HTTP request routed through the selected Tor proxy.
     * Uses unresolved socket addresses for SOCKS5 to prevent local DNS leaks.
     */
    suspend fun fetchUrlViaTor(
        urlStr: String,
        proxyType: String, // "HTTP" or "SOCKS" or "DIRECT"
        proxyHost: String = "127.0.0.1",
        proxyPort: Int
    ): TorResponse = withContext(Dispatchers.IO) {
        val startTime = System.currentTimeMillis()
        try {
            val clientBuilder = OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(20, TimeUnit.SECONDS)
                .followRedirects(true)

            if (proxyType != "DIRECT") {
                val type = if (proxyType == "SOCKS") Proxy.Type.SOCKS else Proxy.Type.HTTP
                
                // CRITICAL FOR ANONYMITY: SOCKS proxies can route DNS queries through Tor,
                // preventing local DNS leaks. For HTTP proxies or generic addresses, we resolve.
                // OkHttp handles SOCKS unresolved addresses to delegate DNS resolution to the proxy.
                val socketAddress = if (proxyType == "SOCKS") {
                    InetSocketAddress.createUnresolved(proxyHost, proxyPort)
                } else {
                    InetSocketAddress(proxyHost, proxyPort)
                }
                
                clientBuilder.proxy(Proxy(type, socketAddress))
            }

            val client = clientBuilder.build()
            
            val request = Request.Builder()
                .url(urlStr)
                // Standard Tor Browser User-Agent to prevent fingerprinting
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; rv:109.0) Gecko/20100101 Firefox/115.0")
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8")
                .header("Accept-Language", "en-US,en;q=0.5")
                .build()

            client.newCall(request).execute().use { response ->
                val bodyText = response.body?.string() ?: ""
                val duration = System.currentTimeMillis() - startTime
                
                // Parse Check Tor response if it's check.torproject.org/api/ip
                val isTorConfirmed = urlStr.contains("check.torproject.org") && bodyText.contains("\"IsTor\":true")
                
                TorResponse(
                    success = true,
                    statusCode = response.code,
                    message = "Success",
                    body = bodyText,
                    headers = response.headers.toMultimap().mapValues { it.value.firstOrNull() ?: "" },
                    latencyMs = duration,
                    isTorConfirmed = isTorConfirmed
                )
            }
        } catch (e: Exception) {
            val duration = System.currentTimeMillis() - startTime
            TorResponse(
                success = false,
                statusCode = 0,
                message = e.localizedMessage ?: "Unknown connection error",
                body = "Connection Failed: Could not communicate with Tor node.\n" +
                        "Details: ${e.message}\n\n" +
                        "Ensure Orbot is started on your device, SOCKS5 is on port $proxyPort (or HTTP on port 8118) and 'Local Network' or VPN Mode is toggled.",
                headers = emptyMap(),
                latencyMs = duration,
                isTorConfirmed = false
            )
        }
    }

    /**
     * Get Orbot launch intent. Tries to boot Orbot via start intent or standard launcher intent.
     */
    fun getOrbotStartIntent(): Intent {
        return Intent("org.torproject.android.intent.action.START").apply {
            setPackage(ORBOT_PACKAGE)
        }
    }

    /**
     * Creates an intent to view Orbot in Google Play.
     */
    fun getPlayStoreIntent(): Intent {
        return Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$ORBOT_PACKAGE"))
    }
}

data class TorResponse(
    val success: Boolean,
    val statusCode: Int,
    val message: String,
    val body: String,
    val headers: Map<String, String>,
    val latencyMs: Long,
    val isTorConfirmed: Boolean
)
