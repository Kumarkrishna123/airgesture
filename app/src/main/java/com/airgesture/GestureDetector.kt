package com.airgesture

import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import kotlin.math.abs

class GestureDetector(
    private val onGestureDetected: (String) -> Unit
) {

    private var lastX: Float? = null
    private var lastY: Float? = null
    private var lastGestureTime: Long = 0L
    private val cooldownMs: Long = 800L

    fun process(result: HandLandmarkerResult) {
        if (result.landmarks().isEmpty()) {
            // Hand lost — reset tracking
            lastX = null
            lastY = null
            return
        }

        val wrist = result.landmarks()[0][0]
        val x = wrist.x()
        val y = wrist.y()

        if (lastY == null || lastX == null) {
            lastX = x
            lastY = y
            return
        }

        val dx = x - lastX!!
        val dy = y - lastY!!

        val threshold = 0.12f
        val now = System.currentTimeMillis()

        if (now - lastGestureTime >= cooldownMs) {
            if (abs(dx) > abs(dy)) {
                if (dx > threshold) {
                    onGestureDetected("RIGHT")
                    lastGestureTime = now
                } else if (dx < -threshold) {
                    onGestureDetected("LEFT")
                    lastGestureTime = now
                }
            } else {
                if (dy > threshold) {
                    onGestureDetected("DOWN")
                    lastGestureTime = now
                } else if (dy < -threshold) {
                    onGestureDetected("UP")
                    lastGestureTime = now
                }
            }
        }

        lastX = x
        lastY = y
    }
}
