package com.example.remoteagent

import android.content.Context
import android.provider.CallLog
import android.util.Log
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * CallLogCollector: Reads call logs via ContentResolver
 * Requires READ_CALL_LOG
 * Note: READ_CALL_LOG is hard-restricted on Android 13+ unless device is default dialer
 */
object CallLogCollector {

    private const val TAG = "CallLogCollector"

    suspend fun collect(context: Context): JsonObject {
        return try {
            val result = JsonObject()
            val callsArray = JsonArray()

            val callsUri = CallLog.Calls.CONTENT_URI
            val cursor = context.contentResolver.query(
                callsUri,
                arrayOf(
                    CallLog.Calls.NUMBER,
                    CallLog.Calls.TYPE,
                    CallLog.Calls.DATE,
                    CallLog.Calls.DURATION,
                    CallLog.Calls.CACHED_NAME
                ),
                null,
                null,
                "${CallLog.Calls.DATE} DESC LIMIT 100"
            )

            cursor?.use {
                while (it.moveToNext()) {
                    try {
                        val number = it.getString(0)
                        val type = it.getInt(1)
                        val date = it.getLong(2)
                        val duration = it.getInt(3)
                        val name = it.getString(4)

                        val typeStr = when (type) {
                            CallLog.Calls.INCOMING_TYPE -> "incoming"
                            CallLog.Calls.OUTGOING_TYPE -> "outgoing"
                            CallLog.Calls.MISSED_TYPE -> "missed"
                            else -> "unknown"
                        }

                        val callObj = JsonObject()
                        callObj.addProperty("number", number)
                        callObj.addProperty("type", typeStr)
                        callObj.addProperty("timestamp", date)
                        callObj.addProperty("date_human", formatDate(date))
                        callObj.addProperty("duration_seconds", duration)
                        if (name != null) {
                            callObj.addProperty("name", name)
                        }

                        callsArray.add(callObj)
                    } catch (e: Exception) {
                        Log.e(TAG, "Error processing call log entry", e)
                    }
                }
            }

            result.addProperty("count", callsArray.size())
            result.add("calls", callsArray)
            result
        } catch (e: Exception) {
            Log.e(TAG, "Error collecting call log (may not be granted on Android 13+)", e)
            JsonObject().apply {
                addProperty("error", e.message)
                addProperty("note", "READ_CALL_LOG is hard-restricted on Android 13+. Use 'adb pm grant' to test.")
            }
        }
    }

    private fun formatDate(timestamp: Long): String {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
            sdf.format(Date(timestamp))
        } catch (e: Exception) {
            "unknown"
        }
    }
}
