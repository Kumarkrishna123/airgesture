package com.airgesture

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.airgesture.ui.theme.AirGestureTheme
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {

    private var hasCameraPermission by mutableStateOf(false)

    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()){permission->
        hasCameraPermission  = permission
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        hasCameraPermission = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)== PackageManager.PERMISSION_GRANTED


        if(!hasCameraPermission){
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }

        Toast.makeText(this, "Enable Accessibility Service for Gesture Control", Toast.LENGTH_LONG).show()
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))

        enableEdgeToEdge()
        setContent {
            AirGestureTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    if(hasCameraPermission){
                        CameraScreen()
                    }
                    else{
                        Box(modifier = Modifier.fillMaxSize() , contentAlignment = Alignment.Center){
                            Text("Camera Permission Required")

                        }
                    }
                }

            }
        }
    }
}


@Composable
fun CameraScreen(){
    val context = LocalContext.current
    val lifecycleOwner = context as androidx.lifecycle.LifecycleOwner

    var gestureText by remember {mutableStateOf("NONE")}
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }

     val gestureDetector = remember {
         GestureDetector{ gesture ->
             gestureText = gesture

             val service = com.airgesture.GestureAccessibilityService.instance

             when(gesture){
                 "LEFT" -> service?.performBack()
                 "RIGHT" -> service?.performRecents()
                 "UP" -> service?.performHome()
                 "DOWN" -> service?.openNotifications()

             }
         }
     }


     val handHelper = remember {
         HandLandMarkerHelper(context){ result->
             gestureDetector.process(result)
         }
     }

    DisposableEffect(Unit) {
        onDispose {
            cameraExecutor.shutdown()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {

        AndroidView(
            modifier = Modifier.fillMaxWidth(),
            factory={ctx->
                val previewView = PreviewView(ctx)
                val cameraProviderFuture  = ProcessCameraProvider.getInstance(ctx)

                cameraProviderFuture.addListener(
                    {
                        val cameraProvider = cameraProviderFuture.get()
                        val preview = Preview.Builder().build().also {
                            it.setSurfaceProvider(previewView.surfaceProvider)
                        }

                        val imageAnalysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                            .also { analysis ->
                                analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                                    handHelper.detect(imageProxy)
                                }
                            }

                        val cameraSelector =  CameraSelector.Builder()
                            .requireLensFacing(CameraSelector.LENS_FACING_FRONT)
                            .build()

                        try {
                            cameraProvider.unbindAll()
                            cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                cameraSelector,
                                preview,
                                imageAnalysis
                            )
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    },
                    ContextCompat.getMainExecutor(ctx)
                )

                previewView
            }
        )

        Text(
            text = "Gesture: $gestureText",
            color = Color.White,
            modifier = Modifier
                .padding(16.dp)
                .background(Color.Black.copy(alpha = 0.6f))
                .padding(12.dp)
                .align(Alignment.TopStart)
        )
    }


}
