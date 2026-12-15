package com.rioagent.testing

import com.rioagent.decision.AgriculturalState
import com.rioagent.decision.StateClassifier
import org.junit.Test
import org.junit.Assert.*

class StateClassificationTests {

    @Test
    fun harvestReadyFieldClassifiesAsHarvesting() {
        val classifier = StateClassifier()
        val fields = listOf(
            com.rioagent.worldmodel.FieldModel(
                id = "f1", name = "Field 1",
                bounds = android.graphics.Rect(0, 0, 100, 100),
                isHarvestReady = true, confidence = 0.9f
            )
        )
        val state = classifier.classify(uiElements = emptyList(), warnings = emptyList(), fields = fields)
        assertEquals(AgriculturalState.HARVESTING, state)
    }

    @Test
    fn plowedNotPlantedClassifiesAsPlanting() {
        val classifier = StateClassifier()
        val fields = listOf(
            com.rioagent.worldmodel.FieldModel(
                id = "f1", name = "Field 1",
                bounds = android.graphics.Rect(0, 0, 100, 100),
                isPlowed = true, isPlanted = false, confidence = 0.9f
            )
        )
        val state = classifier.classify(uiElements = emptyList(), warnings = emptyList(), fields = fields)
        assertEquals(AgriculturalState.PLANTING, state)
    }

    @Test
    fun noFieldsClassifiesAsMainScreen() {
        val classifier = StateClassifier()
        val state = classifier.classify(uiElements = emptyList(), warnings = emptyList(), fields = emptyList())
        assertEquals(AgriculturalState.MAIN_SCREEN, state)
    }

    @Test
    fun vehicleWarningClassifiesAsVehicleUnavailable() {
        val classifier = StateClassifier()
        val state = classifier.classify(
            uiElements = emptyList(),
            warnings = listOf("Vehicle unavailable"),
            fields = emptyList()
        )
        assertEquals(AgriculturalState.VEHICLE_UNAVAILABLE, state)
    }
}
