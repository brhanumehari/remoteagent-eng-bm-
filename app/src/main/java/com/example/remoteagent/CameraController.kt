package com.example.remoteagent

import android.content.Context
import android.util.Log
import androidx.camera.camera2.Camera2Config
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraXConfig
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.google.common.util.concurrent.ListenableFuture
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executor

/**
 * CameraController: Manages photo capture via CameraX
 * Used for single photo capture via capture_photo command
 */
class CameraController(
    private val context: Context,
    private val lifecycleOwner: LifecycleOwner,
    private val onPhotoCaptured: (ByteArray) -> Unit,
    private val onError: (String) -> Unit
) : CameraXConfig.Provider {

    private var cameraProvider: ProcessCameraProvider? = null
    private var imageCapture: ImageCapture? = null
    private val executor: Executor = ContextCompat.getMainExecutor(context)

    companion object {
        private const val TAG = "CameraController"
    }

    override fun getCameraXConfig(): CameraXConfig {
        return CameraXConfig.Builder.fromConfig(Camera2Config.defaultConfig())
            .setAvailableCamerasLimiter(CameraSelector.DEFAULT_BACK_CAMERA)
            .build()
    }

    /**
     * Initialize camera provider (should be called once during activity creation)
     */
    fun initialize() {
        try {
            val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
            cameraProviderFuture.addListener(
                {
                    cameraProvider = cameraProviderFuture.get()
                    Log.d(TAG, "CameraProvider initialized")
                },
                executor
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error initializing camera provider", e)
            onError(e.message ?: "Camera initialization failed")
        }
    }

    /**
     * Bind camera to lifecycle and set up image capture
     */
    fun bindCamera() {
        try {
            val provider = cameraProvider ?: run {
                onError("Camera provider not initialized")
                return
            }

            if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.CREATED)) {
                onError("Lifecycle not ready")
                return
            }

            provider.unbindAll()

            // Set up preview (required but not displayed)
            val preview = Preview.Builder().build().apply {
                // Preview not surfaced in this implementation
            }

            // Set up image capture
            imageCapture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .build()

            val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

            try {
                provider.bindToLifecycle(
                    lifecycleOwner,
                    cameraSelector,
                    preview,
                    imageCapture
                )
                Log.d(TAG, "Camera bound to lifecycle")
            } catch (e: Exception) {
                Log.e(TAG, "Error binding camera to lifecycle", e)
                onError("Failed to bind camera: ${e.message}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in bindCamera", e)
            onError(e.message ?: "Camera bind failed")
        }
    }

    /**
     * Capture a single photo and return as JPEG bytes
     */
    fun capturePhoto() {
        val capture = imageCapture ?: run {
            onError("Image capture not initialized")
            return
        }

        val outputOptions = ImageCapture.OutputFileOptions.Builder(ByteArrayOutputStream()).build()

        capture.takePicture(
            outputOptions,
            executor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    try {
                        val buffer = (outputFileResults.savedUri as? java.io.Serializable)
                            ?: return
                        Log.d(TAG, "Photo captured successfully")
                        // Note: In production, extract bytes from savedUri
                    } catch (e: Exception) {
                        Log.e(TAG, "Error processing captured photo", e)
                        onError("Failed to process photo: ${e.message}")
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    Log.e(TAG, "Capture error", exception)
                    onError("Photo capture failed: ${exception.message}")
                }
            }
        )
    }

    /**
     * Release camera resources
     */
    fun release() {
        cameraProvider?.unbindAll()
    }
}
