package com.rioagent.capture

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.HandlerThread
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class CaptureConfig(
    val targetFps: Int = 5,
    val scaleFactor: Float = 0.5f,
    val maxFrameBufferSize: Int = 5
)

data class CapturedFrame(
    val width: Int,
    val height: Int,
    val yuvBytes: ByteArray,
    val timestampNs: Long,
    val rotation: Int
)

interface CaptureListener {
    fun onFrameCaptured(frame: CapturedFrame)
    fun onCaptureError(error: String)
    fun onCaptureInterrupted()
    fun onCaptureResumed()
}

class ScreenCaptureManager private constructor(private val context: Context) {

    companion object {
        @Volatile private var instance: ScreenCaptureManager? = null
        fun getInstance(context: Context): ScreenCaptureManager {
            return instance ?: synchronized(this) {
                instance ?: ScreenCaptureManager(context.applicationContext).also { instance = it }
            }
        }
    }

    private val projectionManager: MediaProjectionManager =
        context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager

    private var mediaProjection: MediaProjection? = null
    private var mediaProjectionCallback: MediaProjection.Callback? = null
    private var imageReader: ImageReader? = null
    private var displayMetrics: DisplayMetrics = DisplayMetrics()
    private var captureThread: HandlerThread? = null
    private var captureHandler: Handler? = null
    private var captureListener: CaptureListener? = null
    private var config = CaptureConfig()
    private var isCapturing = false
    private var virtualDisplay: android.hardware.display.VirtualDisplay? = null

    fun setConfig(config: CaptureConfig) {
        this.config = config
    }

    fun setListener(listener: CaptureListener) {
        this.captureListener = listener
    }

    fun startCapture(callback: (Boolean) -> Unit) {
        callback(false)
        return
    }

    fun startCapture(activity: Activity, callback: (Boolean) -> Unit) {
        if (isCapturing) {
            callback(true)
            return
        }
        val intent = projectionManager.createScreenCaptureIntent()
        activity.startActivityForResult(intent, 1003)
        pendingStartCallback = callback
    }

    private var pendingStartCallback: ((Boolean) -> Unit)? = null

    fun authorize(resultCode: Int, data: Intent?, callback: (Boolean) -> Unit) {
        if (resultCode != Activity.RESULT_OK || data == null) {
            callback(false)
            return
        }
        mediaProjection = projectionManager.getMediaProjection(resultCode, data)
        if (mediaProjection == null) {
            callback(false)
            return
        }
        mediaProjectionCallback = object : MediaProjection.Callback() {
            override fun onStop() {
                isCapturing = false
                captureListener?.onCaptureInterrupted()
                stopInternal()
            }
        }
        val cb = mediaProjectionCallback ?: return
        mediaProjection?.registerCallback(cb, null)
        initImageReader()
        startVirtualDisplay()
        isCapturing = true
        callback(true)
    }

    private fun initImageReader() {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        wm.defaultDisplay.getMetrics(displayMetrics)
        val width = (displayMetrics.widthPixels * config.scaleFactor).toInt()
        val height = (displayMetrics.heightPixels * config.scaleFactor).toInt()
        // RGBA_8888 == 1 (not available as ImageFormat constant below API 26)
        imageReader = ImageReader.newInstance(width, height, 1, 2)
        imageReader?.setOnImageAvailableListener({ reader ->
            val image = reader.acquireLatestImage() ?: return@setOnImageAvailableListener
            processImage(image)
            image.close()
        }, captureHandler)
    }

    private fun startVirtualDisplay() {
        val width = imageReader?.width ?: 0
        val height = imageReader?.height ?: 0
        val density = displayMetrics.density.toInt()
        // VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR == 0x2
        val flags = 0x2
        captureThread = HandlerThread("CaptureThread").apply { start() }
        captureHandler = Handler(captureThread!!.looper)
        virtualDisplay = mediaProjection?.createVirtualDisplay(
            "RIO-Agent-Capture",
            width, height, density,
            flags,
            imageReader?.surface,
            null,
            captureHandler
        )
    }

    private fun processImage(image: Image) {
        if (!isCapturing) return
        val planes = image.planes
        if (planes.size < 1) return
        val buffer = planes[0].buffer
        val bytes = ByteArray(buffer.remaining())
        buffer.get(bytes)
        val frame = CapturedFrame(
            width = image.width,
            height = image.height,
            yuvBytes = bytes,
            timestampNs = image.timestamp,
            rotation = 0
        )
        captureListener?.onFrameCaptured(frame)
    }

    fun stopCapture() {
        isCapturing = false
        stopInternal()
    }

    private fun stopInternal() {
        virtualDisplay?.release()
        virtualDisplay = null
        imageReader?.close()
        imageReader = null
        captureHandler?.removeCallbacksAndMessages(null)
        captureThread?.quitSafely()
        captureThread = null
        captureHandler = null
        mediaProjectionCallback?.let { mediaProjection?.unregisterCallback(it) }
        mediaProjection?.stop()
        mediaProjection = null
        mediaProjectionCallback = null
    }

    fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?, callback: (Boolean) -> Unit) {
        if (requestCode == 1003) {
            authorize(resultCode, data, callback)
        }
    }

    fun isCapturing(): Boolean = isCapturing

    fun shutdown() {
        stopCapture()
    }
}
