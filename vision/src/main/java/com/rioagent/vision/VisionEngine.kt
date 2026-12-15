package com.rioagent.vision

import android.graphics.Bitmap
import com.rioagent.capture.CapturedFrame
import com.rioagent.capture.CaptureListener
import com.rioagent.capture.ScreenCaptureManager
import java.util.concurrent.atomic.AtomicReference

data class Detection(
    val id: String,
    val type: String,
    val rect: android.graphics.Rect,
    val centerX: Float,
    val centerY: Float,
    val confidence: Float,
    val timestampNs: Long,
    val source: String
)

data class FrameObservation(
    val frame: CapturedFrame,
    val detections: List<Detection> = emptyList(),
    val timestampNs: Long = 0
)

class VisionEngine private constructor(
    private val captureManager: ScreenCaptureManager
) {

    companion object {
        @Volatile private var instance: VisionEngine? = null
        fun getInstance(captureManager: ScreenCaptureManager): VisionEngine {
            return instance ?: synchronized(this) {
                instance ?: VisionEngine(captureManager).also { instance = it }
            }
        }
    }

    private val latestFrame = AtomicReference<CapturedFrame?>()
    private var isRunning = false
    private val captureListener: CaptureListener = object : CaptureListener {
        override fun onFrameCaptured(frame: CapturedFrame) {
            latestFrame.set(frame)
        }
        override fun onCaptureError(error: String) {}
        override fun onCaptureInterrupted() { isRunning = false }
        override fun onCaptureResumed() {}
    }

    init {
        captureManager.setListener(captureListener)
    }

    fun init(): Boolean { return true }

    fun start() { isRunning = true }

    fun stop() { isRunning = false }

    fun captureFrame(): FrameObservation {
        val frame = latestFrame.get()
        if (frame == null) return FrameObservation(CapturedFrame(0, 0, ByteArray(0), 0, 0))
        val detections = detectAll(frame)
        return FrameObservation(frame, detections, frame.timestampNs)
    }

    fun setFrame(frame: CapturedFrame) {
        latestFrame.set(frame)
    }

    private fun detectAll(frame: CapturedFrame): List<Detection> {
        if (!isRunning) return emptyList()
        return try {
            val bitmap = frameToBitmap(frame) ?: return emptyList()
            val detections = mutableListOf<Detection>()
            detections.addAll(FieldDetector.detect(bitmap, frame.timestampNs))
            detections.addAll(CropDetector.detect(bitmap, frame.timestampNs))
            detections.addAll(EquipmentDetector.detect(bitmap, frame.timestampNs))
            detections.addAll(InterfaceDetector.detect(bitmap, frame.timestampNs))
            detections
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun frameToBitmap(frame: CapturedFrame): Bitmap? {
        return try {
            val width = frame.width
            val height = frame.height
            if (width <= 0 || height <= 0) return null
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val pixels = IntArray(width * height)
            var idx = 0
            for (y in 0 until height) {
                for (x in 0 until width) {
                    val b = frame.yuvBytes[idx].toInt() and 0xFF
                    val g = frame.yuvBytes[idx + 1].toInt() and 0xFF
                    val r = frame.yuvBytes[idx + 2].toInt() and 0xFF
                    val a = frame.yuvBytes[idx + 3].toInt() and 0xFF
                    pixels[y * width + x] = (a shl 24) or (r shl 16) or (g shl 8) or b
                    idx += 4
                }
            }
            bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
            bitmap
        } catch (_: Exception) {
            null
        }
    }
}
