package com.rioagent.vision

import android.graphics.Bitmap

object InterfaceDetector {

    fun detect(bitmap: Bitmap, timestampNs: Long): List<Detection> {
        val detections = mutableListOf<Detection>()
        if (bitmap.width == 0 || bitmap.height == 0) return detections

        try {
            val width = bitmap.width
            val height = bitmap.height
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

            // UI buttons: roughly square/wide uniform-color blocks.
            val minWidth = (width * 0.04).toInt().coerceAtLeast(20)
            val minHeight = (height * 0.03).toInt().coerceAtLeast(15)
            val maxArea = (width * height * 0.20).toInt()

            val visited = BooleanArray(width * height)
            for (start in pixels.indices) {
                if (visited[start] || !isUiColor(pixels[start])) continue
                val region = mutableListOf<Int>()
                val stack = ArrayDeque<Int>()
                stack.addLast(start)
                visited[start] = true
                while (stack.isNotEmpty()) {
                    val idx = stack.removeLast()
                    region.add(idx)
                    val x = idx % width
                    val y = idx / width
                    val color = pixels[idx]
                    val neighbors = listOf(
                        Pair(x - 1, y), Pair(x + 1, y), Pair(x, y - 1), Pair(x, y + 1)
                    )
                    for ((nx, ny) in neighbors) {
                        if (nx in 0 until width && ny in 0 until height) {
                            val nIdx = ny * width + nx
                            if (!visited[nIdx] && isUiColor(pixels[nIdx]) && colorSimilar(color, pixels[nIdx], 25)) {
                                visited[nIdx] = true
                                stack.addLast(nIdx)
                            }
                        }
                    }
                }
                if (region.size >= minWidth * minHeight && region.size <= maxArea) {
                    var minX = width; var maxX = 0; var minY = height; var maxY = 0
                    for (idx in region) {
                        val x = idx % width; val y = idx / width
                        minX = minOf(minX, x); maxX = maxOf(maxX, x)
                        minY = minOf(minY, y); maxY = maxOf(maxY, y)
                    }
                    val rect = android.graphics.Rect(minX, minY, maxX + 1, maxY + 1)
                    val aspect = rect.width().toFloat() / rect.height().coerceAtLeast(1)
                    if (aspect >= 0.4f && aspect <= 5.0f) {
                        detections.add(Detection(
                            id = "button_${detections.size}",
                            type = "ui_button",
                            rect = rect,
                            centerX = (rect.centerX()).toFloat(),
                            centerY = (rect.centerY()).toFloat(),
                            confidence = 0.45f,
                            timestampNs = timestampNs,
                            source = "InterfaceDetector"
                        ))
                    }
                }
            }
        } catch (e: Exception) {
            // Interface detection unavailable on this frame
        }
        return detections
    }

    private fun isUiColor(color: Int): Boolean {
        val a = (color shr 24) and 0xFF
        val r = (color shr 16) and 0xFF
        val g = (color shr 8) and 0xFF
        val b = color and 0xFF
        return a > 200 && ((r > 150) || (g > 150) || (b > 150))
    }

    private fun colorSimilar(a: Int, b: Int, tolerance: Int): Boolean {
        return Math.abs(((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)) <= tolerance &&
            Math.abs(((a shr 8) and 0xFF) - ((b shr 8) and 0xFF)) <= tolerance &&
            Math.abs((a and 0xFF) - (b and 0xFF)) <= tolerance
    }
}
