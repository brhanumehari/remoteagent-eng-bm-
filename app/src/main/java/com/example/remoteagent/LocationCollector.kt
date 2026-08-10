package com.example.remoteagent

import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.util.Log
import com.google.gson.JsonObject
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * LocationCollector: Gets current location via LocationManager
 * Requires ACCESS_FINE_LOCATION (or ACCESS_COARSE_LOCATION)
 * Uses best available provider (GPS > Network > Passive)
 */
object LocationCollector {

    private const val TAG = "LocationCollector"
    private const val TIMEOUT_MS = 5000L

    suspend fun collect(context: Context): JsonObject {
        return try {
            val location = getCurrentLocation(context)
            if (location != null) {
                JsonObject().apply {
                    addProperty("latitude", location.latitude)
                    addProperty("longitude", location.longitude)
                    addProperty("altitude", location.altitude)
                    addProperty("accuracy", location.accuracy)
                    addProperty("bearing", location.bearing)
                    addProperty("speed", location.speed)
                    addProperty("provider", location.provider)
                    addProperty("timestamp", location.time)
                    addProperty("elapsed_realtime_nanos", location.elapsedRealtimeNanos)
                }
            } else {
                JsonObject().apply {
                    addProperty("error", "Location not available")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error collecting location", e)
            JsonObject().apply {
                addProperty("error", e.message)
            }
        }
    }

    private suspend fun getCurrentLocation(context: Context): Location? {
        val locationManager =
            context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

        // Try GPS first, then network, then passive
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )

        for (provider in providers) {
            try {
                if (!locationManager.isProviderEnabled(provider)) {
                    Log.d(TAG, "Provider $provider is disabled")
                    continue
                }

                Log.d(TAG, "Requesting location from $provider")

                val location = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    // Use getCurrentLocation for API 30+
                    suspendCancellableCoroutine { continuation ->
                        val callback = object : LocationManager.LocationListener {
                            override fun onLocationChanged(loc: Location) {
                                Log.d(TAG, "Got location from $provider")
                                continuation.resume(loc)
                            }

                            override fun onProviderEnabled(provider: String) {}
                            override fun onProviderDisabled(provider: String) {}
                        }

                        try {
                            locationManager.requestLocationUpdates(
                                provider,
                                0L,
                                0f,
                                callback
                            )

                            continuation.invokeOnCancellation {
                                locationManager.removeUpdates(callback)
                            }

                            // Timeout after 5 seconds
                            val timeoutThread = Thread {
                                Thread.sleep(TIMEOUT_MS)
                                if (continuation.context.isActive) {
                                    continuation.resume(null)
                                    locationManager.removeUpdates(callback)
                                }
                            }
                            timeoutThread.start()
                        } catch (e: SecurityException) {
                            Log.e(TAG, "Security exception", e)
                            continuation.resume(null)
                        }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    locationManager.getLastKnownLocation(provider)
                }

                if (location != null) {
                    return location
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error getting location from $provider", e)
            }
        }

        return null
    }
}
