/*
 * Cobalt - A universal capture and personal knowledge archive
 * Copyright (C) 2026 Hanan Bhatti
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.hanan_bhatti.cobalt.web

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.hanan_bhatti.cobalt.MainActivity
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.local.AppDatabase
import com.hanan_bhatti.cobalt.data.repository.CobaltRepository
import com.hanan_bhatti.cobalt.web.auth.WebCompanionSecurityManager
import com.hanan_bhatti.cobalt.web.server.CobaltEmbeddedServer
import com.hanan_bhatti.cobalt.web.server.WebCompanionRouter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.Inet4Address
import java.net.NetworkInterface

/**
 * Lifecycle coordinator and controller for the Cobalt Local Web Companion.
 */
object WebCompanionManager {

    private const val NOTIFICATION_CHANNEL_ID = "cobalt_web_companion"
    private const val NOTIFICATION_ID = 2030

    val securityManager = WebCompanionSecurityManager(onSessionsRevoked = { com.hanan_bhatti.cobalt.web.session.EditorSessionRegistry.clearWebLocks() })

    private var server: CobaltEmbeddedServer? = null
    private var router: WebCompanionRouter? = null

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _serverUrl = MutableStateFlow<String?>(null)
    val serverUrl: StateFlow<String?> = _serverUrl.asStateFlow()

    val activePin: StateFlow<String> = securityManager.pinState

    private val _activePort = MutableStateFlow(8080)
    val activePort: StateFlow<Int> = _activePort.asStateFlow()

    /**
     * Starts the embedded web companion server on the local network.
     */
    @Synchronized
    fun start(
        context: Context,
        scope: CoroutineScope,
        db: AppDatabase,
        repo: CobaltRepository,
        port: Int = 8080
    ): Boolean {
        if (!com.hanan_bhatti.cobalt.util.AppFeatureFlags.webCompanion) return false
        if (_isRunning.value) return true

        val localIp = getLocalIpAddress(context)
        securityManager.rotatePin()

        val activeRouter = WebCompanionRouter(
            securityManager = securityManager,
            repositoryProvider = { repo },
            databaseProvider = { db },
            contextProvider = { context.applicationContext }
        )

        router = activeRouter

        val embeddedServer = CobaltEmbeddedServer(
            requestedPort = port,
            securityManager = securityManager,
            allowedAddressesProvider = {
                val ipList = mutableListOf("localhost", "127.0.0.1")
                val currentIp = getLocalIpAddress(context)
                if (currentIp != "127.0.0.1") ipList.add(currentIp)
                ipList
            },
            handler = { req -> activeRouter.handleRequest(req) }
        )

        val actualPort = try { embeddedServer.start(scope) } catch (_: Exception) {
            securityManager.reset()
            router = null
            return false
        }
        if (actualPort <= 0) return false

        server = embeddedServer
        _activePort.value = actualPort
        val url = "http://$localIp:$actualPort"
        _serverUrl.value = url
        _isRunning.value = true

        showServerNotification(context, url)
        return true
    }

    /**
     * Stops the embedded server and invalidates all session tokens.
     */
    @Synchronized
    fun stop(context: Context) {
        if (!_isRunning.value && server == null) return

        server?.stop()
        server = null
        router = null
        securityManager.reset()

        _isRunning.value = false
        _serverUrl.value = null

        cancelNotification(context)
    }

    /**
     * Rotates the 4-digit PIN on demand and invalidates active sessions.
     */
    @Synchronized
    fun rotatePin(context: Context): String {
        val newPin = securityManager.rotatePin()
        val currentUrl = _serverUrl.value
        if (currentUrl != null && _isRunning.value) {
            showServerNotification(context, currentUrl)
        }
        return newPin
    }

    /**
     * Resolves the device's local IPv4 network address (Wi-Fi, hotspot, Ethernet).
     */
    fun getLocalIpAddress(context: Context): String {
        // 1. Query active network from ConnectivityManager (standard for Wi-Fi / Ethernet on modern Android)
        try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val activeNetwork = cm?.activeNetwork
            val linkProperties = cm?.getLinkProperties(activeNetwork)
            val activeIp = linkProperties?.linkAddresses
                ?.map { it.address }
                ?.filterIsInstance<Inet4Address>()
                ?.firstOrNull { !it.isLoopbackAddress }
                ?.hostAddress

            if (!activeIp.isNullOrBlank() && activeIp != "0.0.0.0") {
                return activeIp
            }
        } catch (_: Exception) {}

        // 2. Fallback / Hotspot / Tethering: enumerate active network interfaces
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return "127.0.0.1"
            val candidates = mutableListOf<String>()
            for (intf in interfaces) {
                if (!intf.isUp || intf.isLoopback) continue
                for (addr in intf.inetAddresses) {
                    if (!addr.isLoopbackAddress && addr is Inet4Address) {
                        val host = addr.hostAddress ?: continue
                        if (host == "0.0.0.0") continue
                        // Prioritize local Wi-Fi, Hotspot, Ethernet, or USB tether interfaces
                        val name = intf.name.lowercase()
                        if (name.startsWith("wlan") || name.startsWith("ap") || name.startsWith("eth") || name.startsWith("rndis")) {
                            return host
                        }
                        candidates.add(host)
                    }
                }
            }
            candidates.firstOrNull()?.let { return it }
        } catch (_: Exception) {}

        return "127.0.0.1"
    }

    private fun showServerNotification(context: Context, url: String) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                context.getString(R.string.web_companion_title),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.notification_web_channel_description)
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }
            manager.createNotificationChannel(channel)
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        )

        val notification = NotificationCompat.Builder(context, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_custom_globe)
            .setColor(android.graphics.Color.parseColor("#38BDF8"))
            .setContentTitle(context.getString(R.string.notification_web_active))
            .setContentText(context.getString(R.string.notification_web_body, url))
            .setOngoing(true)
            .setAutoCancel(false)
            .setSilent(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        try {
            manager.notify(NOTIFICATION_ID, notification)
        } catch (_: Exception) {}
    }

    private fun cancelNotification(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        try {
            manager.cancel(NOTIFICATION_ID)
        } catch (_: Exception) {}
    }
}
