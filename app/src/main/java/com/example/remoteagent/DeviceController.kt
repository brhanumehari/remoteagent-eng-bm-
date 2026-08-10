package com.example.remoteagent

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Vibrator
import android.os.VibratorManager
import android.telephony.SmsManager
import android.util.Log
import android.widget.Toast

/**
 * DeviceController: Handles device actions invoked by remote commands
 */
object DeviceController {

    private const val TAG = "DeviceController"

    /**
     * Show a toast message
     */
    fun showToast(context: Context, text: String, duration: Int = Toast.LENGTH_SHORT) {
        Toast.makeText(context, text, duration).show()
    }

    /**
     * Vibrate the device for specified milliseconds
     * Requires VIBRATE permission
     */
    fun vibrate(context: Context, milliseconds: Long) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager =
                    context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vibratorManager.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vibrator.vibrate(
                    android.os.VibrationEffect.createOneShot(
                        milliseconds,
                        android.os.VibrationEffect.DEFAULT_AMPLITUDE
                    )
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(milliseconds)
            }

            Log.d(TAG, "Vibrated for ${milliseconds}ms")
        } catch (e: Exception) {
            Log.e(TAG, "Error vibrating", e)
        }
    }

    /**
     * Open a URL in the default browser
     * Requires INTERNET permission
     */
    fun openUrl(context: Context, url: String) {
        try {
            val normalizedUrl = if (!url.startsWith("http://") && !url.startsWith("https://")) {
                "https://$url"
            } else {
                url
            }

            val intent = Intent(Intent.ACTION_VIEW).apply {
                data = Uri.parse(normalizedUrl)
            }

            context.startActivity(intent)
            Log.d(TAG, "Opened URL: $normalizedUrl")
        } catch (e: Exception) {
            Log.e(TAG, "Error opening URL", e)
        }
    }

    /**
     * Send an SMS message
     * Requires SEND_SMS permission
     */
    fun sendSms(context: Context, phoneNumber: String, message: String) {
        try {
            val smsManager = context.getSystemService(Context.SMS_SERVICE) as SmsManager

            // Split message if longer than 160 characters
            val parts = smsManager.divideMessage(message)

            smsManager.sendTextMessage(
                phoneNumber,
                null,
                message,
                null,
                null
            )

            Log.d(TAG, "SMS sent to $phoneNumber")
        } catch (e: Exception) {
            Log.e(TAG, "Error sending SMS", e)
        }
    }

    /**
     * Initiate a phone call
     * Requires CALL_PHONE permission
     */
    fun makeCall(context: Context, phoneNumber: String) {
        try {
            val intent = Intent(Intent.ACTION_CALL).apply {
                data = Uri.parse("tel:$phoneNumber")
            }

            context.startActivity(intent)
            Log.d(TAG, "Call initiated to $phoneNumber")
        } catch (e: Exception) {
            Log.e(TAG, "Error making call", e)
        }
    }
}
