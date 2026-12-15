package com.rioagent.vision

import android.graphics.Bitmap

object EquipmentDetector {

    fun detect(bitmap: Bitmap, timestampNs: Long): List<Detection> {
        val detections = mutableListOf<Detection>()
        if (bitmap.width == 0 || bitmap.height == 0) return detections

        try {
            val width = bitmap.width
            val height = bitmap.height
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

            // Equipment tends to be elongated, darker/gray mechanical regions.
            // Use a simple horizontal run-length scan to find wide rectangular regions.
            val minWidth = (width * 0.15).toInt()
            val minHeight = (height * 0.05).toInt()

            for (y in 0 until height step 2) {
                var x = 0
                while (x < width) {
                    if (isEquipmentColor(pixels[y * width + x])) {
                        var x2 = x
                        while (x2 < width && isEquipmentColor(pixels[y * width + x2])) x2++
                        val runWidth = x2 - x
                        if (runWidth >= minWidth) {
                            // Estimate vertical extent by scanning downward
                            var y2 = y
                            while (y2 < height && isEquipmentColor(pixels[y2 * width + x])) y2++
                            val runHeight = y2 - y
                            if (runHeight >= minHeight) {
                                val rect = android.graphics.Rect(x, y, x2, y2)
                                detections.add(Detection(
                                    id = "equipment_${detections.size}",
                                    type = "equipment",
                                    rect = rect,
                                    centerX = (rect.centerX()).toFloat(),
                                    centerY = (rect.centerY()).toFloat(),
                                    confidence = 0.5f,
                                    timestampNs = timestampNs,
                                    source = "EquipmentDetector"
                                ))
                            }
                        }
                        x = x2
                    } else {
                        x++
                    }
                }
            }
        } catch (e: Exception) {
            // Equipment detection unavailable on this frame
        }
        return detections
    }

    private fun isEquipmentColor(color: Int): Boolean {
        val r = (color shr 16) and 0xFF
        val g = (color shr 8) and 0xFF
        val b = color and 0xFF
        val luminance = (0.299 * r + 0.587 * g + 0.114 * b).toInt()
        return luminance in 30..180 && Math.abs(r - g) < 30 && Math.abs(g - b) < 30
    }
}
