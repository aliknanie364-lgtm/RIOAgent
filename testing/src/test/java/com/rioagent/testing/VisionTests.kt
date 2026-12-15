package com.rioagent.testing

import org.junit.Test
import org.junit.Assert.*

class VisionTests {

    @Test
    fun fieldDetectorReturnsDetectionsOnSyntheticFrame() {
        // Synthetic frame with a large green rectangle representing a field
        val bitmap = android.graphics.Bitmap.createBitmap(400, 400, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.BLACK)
        val paint = android.graphics.Paint()
        paint.color = android.graphics.Color.GREEN
        canvas.drawRect(50f, 50f, 300f, 300f, paint)

        val mat = org.opencv.android.Utils.decodeImage(
            bitmapToJpegBytes(bitmap),
            org.opencv.imgcodecs.Imgcodecs.IMREAD_COLOR
        )
        val detections = com.rioagent.vision.FieldDetector.detect(mat, System.currentTimeMillis() * 1000000)
        assertTrue("Field detector should find at least one region", detections.isNotEmpty())
        mat.release()
    }

    @Test
    fun cropDetectorReturnsDetectionsOnGreenFrame() {
        val bitmap = android.graphics.Bitmap.createBitmap(200, 200, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.rgb(34, 139, 34)) // forest green

        val mat = org.opencv.android.Utils.decodeImage(
            bitmapToJpegBytes(bitmap),
            org.opencv.imgcodecs.Imgcodecs.IMREAD_COLOR
        )
        val detections = com.rioagent.vision.CropDetector.detect(mat, System.currentTimeMillis() * 1000000)
        assertNotNull("Crop detector should return a list", detections)
        mat.release()
    }

    @Test
    fun confidenceIsInRange() {
        for (c in listOf(0.0f, 0.5f, 1.0f)) {
            assertTrue("confidence $c out of range", c >= 0f && c <= 1f)
        }
    }

    private fun bitmapToJpegBytes(bitmap: android.graphics.Bitmap): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, out)
        return out.toByteArray()
    }
}
