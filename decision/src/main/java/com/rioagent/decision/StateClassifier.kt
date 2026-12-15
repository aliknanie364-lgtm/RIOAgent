package com.rioagent.decision

enum class AgriculturalState {
    MAIN_SCREEN,
    FIELD_SELECTION,
    FIELD_PREPARATION,
    PLANTING,
    CROP_GROWING,
    HARVESTING,
    TRANSPORTATION,
    TASK_COMPLETION,
    VEHICLE_UNAVAILABLE,
    INSUFFICIENT_RESOURCES,
    UNEXPECTED_INTERFACE,
    UNKNOWN
}

data class Decision(
    val selectedTask: String,
    val nextAction: String,
    val expectedResult: String,
    val verificationCondition: String,
    val progress: String,
    val summary: String,
    val state: AgriculturalState = AgriculturalState.UNKNOWN,
    val confidence: Float = 0f
)

data class VerificationResult(
    val verified: Boolean,
    val expected: String,
    val observed: String,
    val confidence: Float
)

class StateClassifier {

    fun classify(uiElements: List<String>, warnings: List<String>, fields: List<com.rioagent.worldmodel.FieldModel>): AgriculturalState {
        if (warnings.isNotEmpty() && warnings.any { it.contains("vehicle", ignoreCase = true) }) {
            return AgriculturalState.VEHICLE_UNAVAILABLE
        }
        if (warnings.isNotEmpty() && warnings.any { it.contains("resource", ignoreCase = true) }) {
            return AgriculturalState.INSUFFICIENT_RESOURCES
        }
        val hasHarvestReady = fields.any { it.isHarvestReady }
        val hasPlanted = fields.any { it.isPlanted }
        val hasPlowed = fields.any { it.isPlowed }
        if (hasHarvestReady) return AgriculturalState.HARVESTING
        if (hasPlanted && !hasHarvestReady) return AgriculturalState.CROP_GROWING
        if (hasPlowed && !hasPlanted) return AgriculturalState.PLANTING
        if (hasPlowed) return AgriculturalState.FIELD_PREPARATION
        if (fields.isNotEmpty()) return AgriculturalState.FIELD_SELECTION
        return AgriculturalState.MAIN_SCREEN
    }
}
