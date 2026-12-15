package com.rioagent.testing

import com.rioagent.navigation.CoveragePath
import com.rioagent.navigation.NavigationEngine
import com.rioagent.worldmodel.FieldModel
import com.rioagent.worldmodel.VehicleModel
import com.rioagent.worldmodel.WorldModel
import com.rioagent.memory.AgriculturalDatabase
import org.junit.Test
import org.junit.Assert.*

class NavigationTests {

    @Test
    fun coveragePathGeneratesWaypoints() {
        val db = AgriculturalDatabase.getInstance(androidx.test.core.app.ApplicationProvider.getApplicationContext())
        val worldModel = WorldModel.getInstance(db)
        val nav = NavigationEngine(worldModel)
        val field = FieldModel(id = "f1", name = "F1", bounds = android.graphics.Rect(0, 0, 200, 200))
        val path = nav.planCoverage(field, android.graphics.Point(0, 0))
        assertTrue("Coverage path should have waypoints", path.waypoints.isNotEmpty())
        assertEquals("f1", path.fieldId)
    }

    @Test
    fun deviationDetectedBeyondThreshold() {
        val db = AgriculturalDatabase.getInstance(androidx.test.core.app.ApplicationProvider.getApplicationContext())
        val worldModel = WorldModel.getInstance(db)
        val nav = NavigationEngine(worldModel)
        val pos = com.rioagent.navigation.PositionEstimate(x = 0f, y = 0f, heading = 0f, confidence = 1f, timestampNs = 0)
        val target = android.graphics.Point(1000, 1000)
        assertTrue("Should detect large deviation", nav.detectDeviation(pos, target, 10f))
    }

    @Test
    fun noDeviationWithinThreshold() {
        val db = AgriculturalDatabase.getInstance(androidx.test.core.app.ApplicationProvider.getApplicationContext())
        val worldModel = WorldModel.getInstance(db)
        val nav = NavigationEngine(worldModel)
        val pos = com.rioagent.navigation.PositionEstimate(x = 0f, y = 0f, heading = 0f, confidence = 1f, timestampNs = 0)
        val target = android.graphics.Point(5, 5)
        assertFalse("Should not detect small deviation", nav.detectDeviation(pos, target, 10f))
    }

    @Test
    fun vehiclePositionEstimate() {
        val db = AgriculturalDatabase.getInstance(androidx.test.core.app.ApplicationProvider.getApplicationContext())
        val worldModel = WorldModel.getInstance(db)
        val nav = NavigationEngine(worldModel)
        val vehicle = VehicleModel(
            id = "v1", type = "tractor",
            position = android.graphics.Point(10, 20),
            heading = 45f, confidence = 0.8f, lastObservedNs = 123
        )
        val estimate = nav.estimatePosition(vehicle)
        assertEquals(10f, estimate.x, 0.001f)
        assertEquals(45f, estimate.heading, 0.001f)
    }
}
