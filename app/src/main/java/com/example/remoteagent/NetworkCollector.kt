package com.example.remoteagent

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.util.Log
import com.google.gson.JsonObject
import java.net.InetAddress
import java.net.NetworkInterface

/**
 * NetworkCollector: Gathers network type, connectivity, and IP address
 * Requires ACCESS_NETWORK_STATE, ACCESS_WIFI_STATE
 */
object NetworkCollector {

    private const val TAG = "NetworkCollector"

    suspend fun collect(context: Context): JsonObject {
        return try {
            val connectivityManager =
                context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

            val result = JsonObject()

            // Get network type
            val networkType = getNetworkType(connectivityManager)
            result.addProperty("network_type", networkType)

            // Get connection status
            val isConnected = isConnected(connectivityManager)
            result.addProperty("connected", isConnected)

            // Get local IP addresses
            val ipv4 = getLocalIpv4()
            val ipv6 = getLocalIpv6()

            result.addProperty("ipv4", ipv4 ?: "unknown")
            result.addProperty("ipv6", ipv6 ?: "unknown")

            // Get metered/unmetered status (if available)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                val isMetered = isMeteredConnection(connectivityManager)
                result.addProperty("metered", isMetered)
            }

            result
        } catch (e: Exception) {
            Log.e(TAG, "Error collecting network info", e)
            JsonObject().apply {
                addProperty("error", e.message)
            }
        }
    }

    private fun getNetworkType(connectivityManager: ConnectivityManager): String {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val network = connectivityManager.activeNetwork
                val caps = connectivityManager.getNetworkCapabilities(network)

                when {
                    caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true -> "wifi"
                    caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true -> "cellular"
                    caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true -> "ethernet"
                    caps?.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH) == true -> "bluetooth"
                    caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true -> "vpn"
                    else -> "unknown"
                }
            } else {
                @Suppress("DEPRECATION")
                val info = connectivityManager.activeNetworkInfo
                when (info?.type) {
                    ConnectivityManager.TYPE_WIFI -> "wifi"
                    ConnectivityManager.TYPE_MOBILE -> "cellular"
                    ConnectivityManager.TYPE_ETHERNET -> "ethernet"
                    else -> "unknown"
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting network type", e)
            "unknown"
        }
    }

    private fun isConnected(connectivityManager: ConnectivityManager): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val network = connectivityManager.activeNetwork
                val caps = connectivityManager.getNetworkCapabilities(network)
                caps != null && (
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) ||
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                )
            } else {
                @Suppress("DEPRECATION")
                connectivityManager.activeNetworkInfo?.isConnectedOrConnecting ?: false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error checking connection", e)
            false
        }
    }

    private fun isMeteredConnection(connectivityManager: ConnectivityManager): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                connectivityManager.isActiveNetworkMetered
            } else {
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error checking metered status", e)
            false
        }
    }

    private fun getLocalIpv4(): String? {
        return try {
            NetworkInterface.getNetworkInterfaces().toList().forEach { iface ->
                iface.inetAddresses.toList().forEach { addr ->
                    if (!addr.isLoopbackAddress && addr is java.net.Inet4Address) {
                        return addr.hostAddress
                    }
                }
            }
            null
        } catch (e: Exception) {
            Log.e(TAG, "Error getting IPv4", e)
            null
        }
    }

    private fun getLocalIpv6(): String? {
        return try {
            NetworkInterface.getNetworkInterfaces().toList().forEach { iface ->
                iface.inetAddresses.toList().forEach { addr ->
                    if (!addr.isLoopbackAddress && addr is java.net.Inet6Address) {
                        return addr.hostAddress?.split("%")?.get(0) // Remove scope
                    }
                }
            }
            null
        } catch (e: Exception) {
            Log.e(TAG, "Error getting IPv6", e)
            null
        }
    }
}
