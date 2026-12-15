package com.rioagent.testing

import com.rioagent.agriculture.ActivityType
import com.rioagent.agriculture.AgricultureManager
import com.rioagent.worldmodel.FieldModel
import org.junit.Test
import org.junit.Assert.*

class TaskPrioritizationTests {

    @Test
    fun harvestTasksIdentifiedForReadyFields() {
        val manager = AgricultureManager()
        val fields = listOf(
            FieldModel(id = "f1", name = "F1", bounds = android.graphics.Rect(0, 0, 100, 100), isHarvestReady = true, confidence = 0.9f),
            FieldModel(id = "f2", name = "F2", bounds = android.graphics.Rect(0, 0, 100, 100), isPlowed = true, isPlanted = false, confidence = 0.9f)
        )
        val activities = manager.identifyActivities(fields)
        val types = activities.map { it.type }
        assertTrue("Should include harvesting", types.contains(ActivityType.HARVESTING))
        assertTrue("Should include planting", types.contains(ActivityType.PLANTING))
    }

    @Test
    fun noActivitiesForIdleFields() {
        val manager = AgricultureManager()
        val fields = listOf(
            FieldModel(id = "f1", name = "F1", bounds = android.graphics.Rect(0, 0, 100, 100), confidence = 0.9f)
        )
        val activities = manager.identifyActivities(fields)
        assertTrue("No activity for unplowed, unplanted field", activities.isEmpty())
    }
}
