package com.rioagent.tracking

import android.graphics.Rect
import com.rioagent.vision.Detection

data class TrackedObject(
    val id: String,
    val type: String,
    var rect: Rect,
    var centerX: Float,
    var centerY: Float,
    var confidence: Float,
    var lastSeenNs: Long,
    var framesMissed: Int = 0
)

class ObjectTracker {

    private val trackedObjects = mutableMapOf<String, TrackedObject>()
    private var nextId = 0

    fun update(detections: List<Detection>, timestampNs: Long): List<TrackedObject> {
        val currentIds = mutableSetOf<String>()
        for (d in detections) {
            val centerX = (d.rect.centerX()).toFloat()
            val centerY = (d.rect.centerY()).toFloat()
            val existing = findMatch(centerX, centerY, d.type, timestampNs)
            if (existing != null) {
                existing.rect = d.rect
                existing.centerX = centerX
                existing.centerY = centerY
                existing.confidence = d.confidence
                existing.lastSeenNs = timestampNs
                existing.framesMissed = 0
                currentIds.add(existing.id)
            } else {
                val id = "track_${nextId}"
                nextId++
                trackedObjects[id] = TrackedObject(
                    id = id,
                    type = d.type,
                    rect = d.rect,
                    centerX = centerX,
                    centerY = centerY,
                    confidence = d.confidence,
                    lastSeenNs = timestampNs
                )
                currentIds.add(id)
            }
        }
        val toRemove = mutableListOf<String>()
        for ((id, obj) in trackedObjects) {
            if (!currentIds.contains(id)) {
                obj.framesMissed++
                if (obj.framesMissed > 10) {
                    toRemove.add(id)
                }
            }
        }
        for (id in toRemove) {
            trackedObjects.remove(id)
        }
        return trackedObjects.values.toList()
    }

    private fun findMatch(centerX: Float, centerY: Float, type: String, timestampNs: Long): TrackedObject? {
        var best: TrackedObject? = null
        var bestDistance = 200.0f
        for (obj in trackedObjects.values) {
            if (obj.type != type) continue
            val dx = obj.centerX - centerX
            val dy = obj.centerY - centerY
            val dist = Math.sqrt(dx.toDouble() * dx.toDouble() + dy.toDouble() * dy.toDouble()).toFloat()
            if (dist < bestDistance) {
                bestDistance = dist
                best = obj
            }
        }
        return best
    }

    fun getTrackedObjects(): List<TrackedObject> = trackedObjects.values.toList()
}
