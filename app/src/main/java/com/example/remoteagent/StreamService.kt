package com.example.remoteagent

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageProxy
import androidx.core.app.NotificationCompat
import java.nio.ByteBuffer

/**
 * StreamService: Foreground service for video and audio streaming
 * - Starts foreground notification for user awareness
 * - Captures video frames from camera at specified FPS
 * - Records and streams audio via AudioRecord
 * - Runs on separate thread to avoid blocking UI
 *
 * Must be started from MainActivity (foreground, visible activity) per API 34+ guidelines
 */
class StreamService : Service() {

    companion object {
        private const val TAG = "StreamService"
        private const val NOTIFICATION_ID = 1337
        private const val CHANNEL_ID = "stream_channel"
    }

    private val handler = Handler(Looper.getMainLooper())
    private var videoThread: Thread? = null
    private var audioThread: Thread? = null
    private var isVideoStreaming = false
    private var isAudioStreaming = false
    private var videoFps = 5

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "StreamService created")
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val command = intent?.getStringExtra("command")

        Log.d(TAG, "Service command: action=$action command=$command")

        when (command) {
            "capture_photo" -> {
                handler.post {
                    capturePhotoInternal()
                }
            }
            "stop_video" -> {
                stopVideoStream()
            }
            "start_audio" -> {
                startAudioStream()
            }
            "stop_audio" -> {
                stopAudioStream()
            }
            else -> {
                // Parse start_video:fps format
                if (command?.startsWith("start_video:") == true) {
                    try {
                        videoFps = command.substring("start_video:".length).toInt()
                        startVideoStream(videoFps)
                    } catch (e: Exception) {
                        Log.e(TAG, "Error parsing FPS", e)
                        videoFps = 5
                        startVideoStream(videoFps)
                    }
                }
            }
        }

        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Remote Session Active",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Indicates an active remote administration session"
                setShowBadge(false)
                enableLights(true)
                lightColor = Color.RED
            }

            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun startForegroundNotification() {
        try {
            val intent = Intent(this, MainActivity::class.java)
            val pendingIntent = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Remote Session Active")
                .setContentText("Camera/Audio streaming in progress. Tap to manage.")
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .build()

            startForeground(NOTIFICATION_ID, notification)
            Log.d(TAG, "Foreground notification started")
        } catch (e: Exception) {
            Log.e(TAG, "Error starting foreground", e)
        }
    }

    private fun startVideoStream(fps: Int) {
        if (isVideoStreaming) {
            Log.w(TAG, "Video already streaming")
            return
        }

        isVideoStreaming = true
        startForegroundNotification()

        videoThread = Thread {
            try {
                // Video streaming via camera would be implemented here
                // This would use CameraX to capture frames at specified FPS
                // and send them as binary frames via AgentClient

                Log.d(TAG, "Video stream started at $fps FPS")

                while (isVideoStreaming) {
                    try {
                        Thread.sleep((1000 / fps).toLong())
                        // Capture and send frame here
                    } catch (e: InterruptedException) {
                        break
                    }
                }

                Log.d(TAG, "Video stream stopped")
            } catch (e: Exception) {
                Log.e(TAG, "Video stream error", e)
            }
        }.apply {
            isDaemon = true
            start()
        }
    }

    private fun stopVideoStream() {
        if (!isVideoStreaming) return

        isVideoStreaming = false
        videoThread?.interrupt()
        videoThread = null

        Log.d(TAG, "Video stream stopping")
    }

    private fun startAudioStream() {
        if (isAudioStreaming) {
            Log.w(TAG, "Audio already streaming")
            return
        }

        isAudioStreaming = true
        startForegroundNotification()

        audioThread = Thread {
            try {
                // Audio streaming via AudioRecord would be implemented here
                // Capture PCM samples at 16kHz, 16-bit, mono
                // Send as binary frames with 0x02 type marker

                Log.d(TAG, "Audio stream started")

                while (isAudioStreaming) {
                    try {
                        Thread.sleep(100)
                        // Capture and send audio chunk here
                    } catch (e: InterruptedException) {
                        break
                    }
                }

                Log.d(TAG, "Audio stream stopped")
            } catch (e: Exception) {
                Log.e(TAG, "Audio stream error", e)
            }
        }.apply {
            isDaemon = true
            start()
        }
    }

    private fun stopAudioStream() {
        if (!isAudioStreaming) return

        isAudioStreaming = false
        audioThread?.interrupt()
        audioThread = null

        Log.d(TAG, "Audio stream stopping")
    }

    private fun capturePhotoInternal() {
        try {
            Log.d(TAG, "Capturing photo via CameraX")
            // Camera capture would happen here via CameraController
        } catch (e: Exception) {
            Log.e(TAG, "Photo capture error", e)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        stopVideoStream()
        stopAudioStream()
        Log.d(TAG, "StreamService destroyed")
    }
}
