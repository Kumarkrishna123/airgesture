package com.airgesture

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.YuvImage
import androidx.camera.core.ImageProxy
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import java.io.ByteArrayOutputStream

class HandLandMarkerHelper(
    private val context : Context,
    private val onResult : (HandLandmarkerResult)-> Unit) {
    private var handLandmarker : HandLandmarker? =null

    init {
        setup()
    }

    private fun setup(){
        val baseOptions = BaseOptions.builder()
            .setModelAssetPath("hand_landmarker.task")
            .build()

        val options = HandLandmarker.HandLandmarkerOptions.builder()
            .setBaseOptions(baseOptions)
            .setRunningMode(RunningMode.IMAGE)
            .setNumHands(1)
            .build()

        handLandmarker = HandLandmarker.createFromOptions(context, options)
    }


    fun detect(imageProxy : ImageProxy){
        try {
            val bitmap = imageProxy.toBitmap()
            val mpImage = BitmapImageBuilder(bitmap).build()

            val result = handLandmarker?.detect(mpImage)

            if (result != null) {
                onResult(result)
            }
        }
        catch (e : Exception){
            e.printStackTrace()
        }
        finally {
            imageProxy.close()
        }
    }


    private fun ImageProxy.toBitmap() : Bitmap{

        val yBuffer = planes[0].buffer
        val uBuffer = planes[1].buffer
        val vBuffer = planes[2].buffer

        val ySize  = yBuffer.remaining()
        val uSize  = uBuffer.remaining()
        val vSize =  vBuffer.remaining()


        val nv21= ByteArray(ySize +vSize+ uSize)
         yBuffer.get(nv21 ,0 , ySize)
         vBuffer.get(nv21 , ySize, vSize)
         uBuffer.get(nv21 , ySize+vSize , uSize)


        val yuvImage = YuvImage(nv21 , ImageFormat.NV21 , width , height ,null)
        val out = ByteArrayOutputStream()
        yuvImage.compressToJpeg(android.graphics.Rect(0,0, width, height),100 ,out)


        val  imageBytes  = out.toByteArray()
        var bmp = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)

        val matrix = android.graphics.Matrix()
        matrix.preScale(-1f, 1f)
        bmp = Bitmap.createBitmap(bmp, 0,  0, bmp.width, bmp.height, matrix , true)

        return bmp

    }


}
