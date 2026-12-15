package com.rioagent.vision

import android.graphics.Bitmap

object FieldDetector {

    fun detect(bitmap: Bitmap, timestampNs: Long): List<Detection> {
        val detections = mutableListOf<Detection>()
        if (bitmap.width == 0 || bitmap.height == 0) return detections

        try {
            val width = bitmap.width
            val height = bitmap.height
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

            // Field regions: large contiguous areas of similar earthy/vegetative color
            // Scan for pixels that are not near-black and not near-white (background/UI)
            val visited = BooleanArray(width * height)
            val minArea = (width * height * 0.03).toInt()

            for (start in pixels.indices) {
                if (visited[start] || !isFieldColor(pixels[start])) continue
                // Flood fill (iterative stack) to find the region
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
                            if (!visited[nIdx] && isFieldColor(pixels[nIdx]) && colorSimilar(color, pixels[nIdx])) {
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
                        id = "field_${detections.size}",
                        type = "field",
                        rect = rect,
                        centerX = (rect.centerX()).toFloat(),
                        centerY = (rect.centerY()).toFloat(),
                        confidence = 0.6f,
                        timestampNs = timestampNs,
                        source = "FieldDetector"
                    ))
                }
            }
        } catch (e: Exception) {
            // Field detection unavailable on this frame
        }
        return detections
    }

    private fun isFieldColor(color: Int): Boolean {
        val r = (color shr 16) and 0xFF
        val g = (color shr 8) and 0xFF
        val b = color and 0xFF
        val luminance = (0.299 * r + 0.587 * g + 0.114 * b).toInt()
        return luminance in 40..220
    }

    private fun colorSimilar(a: Int, b: Int, tolerance: Int = 40): Boolean {
        return Math.abs(((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)) <= tolerance &&
            Math.abs(((a shr 8) and 0xFF) - ((b shr 8) and 0xFF)) <= tolerance &&
            Math.abs((a and 0xFF) - (b and 0xFF)) <= tolerance
    }
}
