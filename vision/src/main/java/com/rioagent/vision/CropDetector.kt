package com.rioagent.vision

import android.graphics.Bitmap

object CropDetector {

    fun detect(bitmap: Bitmap, timestampNs: Long): List<Detection> {
        val detections = mutableListOf<Detection>()
        if (bitmap.width == 0 || bitmap.height == 0) return detections

        try {
            val width = bitmap.width
            val height = bitmap.height
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

            val visited = BooleanArray(width * height)
            val minArea = (width * height * 0.01).toInt()

            for (start in pixels.indices) {
                if (visited[start] || !isCropColor(pixels[start])) continue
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
                            if (!visited[nIdx] && isCropColor(pixels[nIdx]) && colorSimilar(color, pixels[nIdx], 50)) {
                                visited[nIdx] = true
                                stack.addLast(nIdx)
                            }
                        }
                    }
                }
                if (region.size >= minArea) {
                    var minX = width; var maxX = 0; var minY = height; var maxY = 0
                    for (idx in region) {
                        val x = idx % width; val y = idx / width
                        minX = minOf(minX, x); maxX = maxOf(maxX, x)
                        minY = minOf(minY, y); maxY = maxOf(maxY, y)
                    }
                    val rect = android.graphics.Rect(minX, minY, maxX + 1, maxY + 1)
                    detections.add(Detection(
                        id = "crop_${detections.size}",
                        type = "crop",
                        rect = rect,
                        centerX = (rect.centerX()).toFloat(),
                        centerY = (rect.centerY()).toFloat(),
                        confidence = 0.55f,
                        timestampNs = timestampNs,
                        source = "CropDetector"
                    ))
                }
            }
        } catch (e: Exception) {
            // Crop detection unavailable on this frame
        }
        return detections
    }

    private fun isCropColor(color: Int): Boolean {
        val r = (color shr 16) and 0xFF
        val g = (color shr 8) and 0xFF
        val b = color and 0xFF
        return g > r + 20 && g > b + 20 && g > 60
    }

    private fun colorSimilar(a: Int, b: Int, tolerance: Int): Boolean {
        return Math.abs(((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)) <= tolerance &&
            Math.abs(((a shr 8) and 0xFF) - ((b shr 8) and 0xFF)) <= tolerance &&
            Math.abs((a and 0xFF) - (b and 0xFF)) <= tolerance
    }
}
