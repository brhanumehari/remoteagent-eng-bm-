package com.example.remoteagent

import android.content.Context
import android.telephony.TelephonyManager
import android.util.Log
import com.google.gson.JsonObject

/**
 * SimCollector: Gathers SIM card info - operator, country, state
 * Requires READ_PHONE_STATE
 */
object SimCollector {

    private const val TAG = "SimCollector"

    suspend fun collect(context: Context): JsonObject {
        return try {
            val telephonyManager =
                context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager

            val result = JsonObject()

            // SIM operator name
            val operatorName = telephonyManager.simOperatorName ?: "unknown"
            result.addProperty("operator_name", operatorName)

            // SIM operator code (MCC+MNC)
            val operatorCode = telephonyManager.simOperator ?: "unknown"
            result.addProperty("operator_code", operatorCode)

            // Country
            val country = telephonyManager.simCountryIso ?: "unknown"
            result.addProperty("country_iso", country)

            // Phone state
            val state = getPhoneState(telephonyManager)
            result.addProperty("state", state)

            // SIM state
            val simState = getSimState(telephonyManager)
            result.addProperty("sim_state", simState)

            result
        } catch (e: Exception) {
            Log.e(TAG, "Error collecting SIM info", e)
            JsonObject().apply {
                addProperty("error", e.message)
            }
        }
    }

    private fun getPhoneState(telephonyManager: TelephonyManager): String {
        return try {
            when (telephonyManager.callState) {
                TelephonyManager.CALL_STATE_IDLE -> "idle"
                TelephonyManager.CALL_STATE_RINGING -> "ringing"
                TelephonyManager.CALL_STATE_OFFHOOK -> "offhook"
                else -> "unknown"
            }
        } catch (e: Exception) {
            "unknown"
        }
    }

    private fun getSimState(telephonyManager: TelephonyManager): String {
        return try {
            when (telephonyManager.simState) {
                TelephonyManager.SIM_STATE_ABSENT -> "absent"
                TelephonyManager.SIM_STATE_PINREQUIRED -> "pin_required"
                TelephonyManager.SIM_STATE_PUKREQUIRED -> "puk_required"
                TelephonyManager.SIM_STATE_NETWORK_LOCKED -> "network_locked"
                TelephonyManager.SIM_STATE_UNKNOWN -> "unknown"
                TelephonyManager.SIM_STATE_READY -> "ready"
                else -> "unknown"
            }
        } catch (e: Exception) {
            "unknown"
        }
    }
}
