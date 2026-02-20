package com.airgesture

import android.app.*
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.*
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.airgesture.R
import com.airgesture.GestureAccessibilityService
import com.airgesture.GestureDetector
import com.airgesture.ServiceLifecycleOwner
import java.util.concurrent.Executors

class GestureCameraService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var floatingView: View
    private lateinit var previewView: PreviewView

    private val cameraExecutor = Executors.newSingleThreadExecutor()

    private lateinit var handHelper: HandLandMarkerHelper
    private lateinit var gestureDetector: GestureDetector

    private val lifecycleOwner = ServiceLifecycleOwner(
        lifecycle = TODO()
    )

    override fun onCreate() {
        super.onCreate()

        lifecycleOwner.start()

        createNotificationChannel()
        startForeground(1001, createNotification())

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        floatingView = LayoutInflater.from(this)
            .inflate(R.layout.layout_floating_camera, null)

        previewView = floatingView.findViewById(R.id.previewView)

        val params = WindowManager.LayoutParams(
            500,
            700,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )

        params.gravity = Gravity.TOP or Gravity.END
        params.x = 50
        params.y = 200

        windowManager.addView(floatingView, params)

        gestureDetector = GestureDetector { gesture ->
            val service = GestureAccessibilityService.instance
            when (gesture) {
                "LEFT" -> service?.performBack()
                "RIGHT" -> service?.performRecents()
                "UP" -> service?.performHome()
                "DOWN" -> service?.openNotifications()
            }
        }

        handHelper = HandLandmarkerHelper(this) {
            gestureDetector.process(it)
        }

        startCamera()
    }

    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)

        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()

            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }

            val analyzer = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()

            analyzer.setAnalyzer(cameraExecutor) { imageProxy ->
                handHelper.detect(imageProxy)
            }

            val cameraSelector = CameraSelector.Builder()
                .requireLensFacing(CameraSelector.LENS_FACING_FRONT)
                .build()

            cameraProvider.unbindAll()
            cameraProvider.bindToLifecycle(
                lifecycleOwner,
                cameraSelector,
                preview,
                analyzer
            )

        }, ContextCompat.getMainExecutor(this))
    }

    override fun onDestroy() {
        super.onDestroy()
        lifecycleOwner.stop()
        windowManager.removeView(floatingView)
        cameraExecutor.shutdown()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "gesture_channel",
                "Gesture Controller",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        return NotificationCompat.Builder(this, "gesture_channel")
            .setContentTitle("Gesture Control Running")
            .setContentText("Camera active in background")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .build()
    }
}