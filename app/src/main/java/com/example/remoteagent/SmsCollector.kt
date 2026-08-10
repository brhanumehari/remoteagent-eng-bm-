package com.example.remoteagent

import android.content.Context
import android.provider.Telephony
import android.util.Log
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * SmsCollector: Reads SMS messages via ContentResolver
 * Requires READ_SMS
 * Note: READ_SMS is hard-restricted on Android 13+ unless device is default SMS app
 */
object SmsCollector {

    private const val TAG = "SmsCollector"

    suspend fun collect(context: Context): JsonObject {
        return try {
            val result = JsonObject()
            val messagesArray = JsonArray()

            val inboxUri = Telephony.Sms.Inbox.CONTENT_URI
            val cursor = context.contentResolver.query(
                inboxUri,
                arrayOf(
                    Telephony.Sms._ID,
                    Telephony.Sms.ADDRESS,
                    Telephony.Sms.BODY,
                    Telephony.Sms.DATE,
                    Telephony.Sms.READ,
                    Telephony.Sms.TYPE
                ),
                null,
                null,
                "${Telephony.Sms.DATE} DESC LIMIT 100"
            )

            cursor?.use {
                while (it.moveToNext()) {
                    try {
                        val id = it.getString(0)
                        val address = it.getString(1)
                        val body = it.getString(2)
                        val date = it.getLong(3)
                        val read = it.getInt(4) > 0
                        val type = it.getInt(5)

                        val typeStr = when (type) {
                            1 -> "received"
                            2 -> "sent"
                            3 -> "draft"
                            4 -> "outbox"
                            else -> "unknown"
                        }

                        val msgObj = JsonObject()
                        msgObj.addProperty("id", id)
                        msgObj.addProperty("address", address)
                        msgObj.addProperty("body", body)
                        msgObj.addProperty("timestamp", date)
                        msgObj.addProperty("date_human", formatDate(date))
                        msgObj.addProperty("read", read)
                        msgObj.addProperty("type", typeStr)

                        messagesArray.add(msgObj)
                    } catch (e: Exception) {
                        Log.e(TAG, "Error processing SMS", e)
                    }
                }
            }

            result.addProperty("count", messagesArray.size())
            result.add("messages", messagesArray)
            result
        } catch (e: Exception) {
            Log.e(TAG, "Error collecting SMS (may not be granted on Android 13+)", e)
            JsonObject().apply {
                addProperty("error", e.message)
                addProperty("note", "READ_SMS is hard-restricted on Android 13+. Use 'adb pm grant' to test.")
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
