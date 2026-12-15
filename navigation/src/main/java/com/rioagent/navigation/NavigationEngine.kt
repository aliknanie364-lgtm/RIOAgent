package com.rioagent.navigation

import com.rioagent.worldmodel.FieldModel
import com.rioagent.worldmodel.VehicleModel
import com.rioagent.worldmodel.WorldModel

data class PositionEstimate(
    val x: Float,
    val y: Float,
    val heading: Float,
    val confidence: Float,
    val timestampNs: Long
)

data class CoveragePath(
    val fieldId: String,
    val waypoints: List<android.graphics.Point>,
    val estimatedDurationMs: Long
)

class NavigationEngine(private val worldModel: WorldModel) {

    fun estimatePosition(vehicle: VehicleModel): PositionEstimate {
        return PositionEstimate(
            x = vehicle.position.x.toFloat(),
            y = vehicle.position.y.toFloat(),
            heading = vehicle.heading,
            confidence = vehicle.confidence,
            timestampNs = vehicle.lastObservedNs
        )
    }

    fun planCoverage(field: FieldModel, start: android.graphics.Point): CoveragePath {
        val bounds = field.bounds
        val waypoints = mutableListOf<android.graphics.Point>()
        val step = 40
        var y = bounds.top
        var leftToRight = true
        while (y <= bounds.bottom) {
            if (leftToRight) {
                var x = bounds.left
                while (x <= bounds.right) {
                    waypoints.add(android.graphics.Point(x, y))
                    x += step
                }
            } else {
                var x = bounds.right
                while (x >= bounds.left) {
                    waypoints.add(android.graphics.Point(x, y))
                    x -= step
                }
            }
            leftToRight = !leftToRight
            y += step
        }
        return CoveragePath(
            fieldId = field.id,
            waypoints = waypoints,
            estimatedDurationMs = (waypoints.size * 500L)
        )
    }

    fun detectDeviation(current: PositionEstimate, target: android.graphics.Point, thresholdPx: Float): Boolean {
        val dx = current.x - target.x
        val dy = current.y - target.y
        val dist = Math.sqrt(dx.toDouble() * dx.toDouble() + dy.toDouble() * dy.toDouble()).toFloat()
        return dist > thresholdPx
    }

    fun getAvailableFields(): List<FieldModel> = worldModel.getFields()
}
