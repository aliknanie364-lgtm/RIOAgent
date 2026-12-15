package com.rioagent.ocr

import android.graphics.Bitmap
import com.rioagent.vision.Detection

data class OcrResult(
    val text: String,
    val confidence: Float,
    val boundingBox: android.graphics.Rect,
    val timestampNs: Long
)

class OcrEngine {

    fun recognize(bitmap: Bitmap, timestampNs: Long): List<OcrResult> {
        // OCR integration point. A real OCR engine (e.g. Tesseract / ML Kit)
        // must be wired here. Without a native OCR dependency the engine
        // returns an empty list and logs that calibration is required.
        return emptyList()
    }

    fun recognize(detection: Detection, timestampNs: Long): List<OcrResult> {
        return emptyList()
    }
}
