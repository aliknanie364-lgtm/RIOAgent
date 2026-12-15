package com.rioagent.agriculture

enum class ActivityType {
    FIELD_IDENTIFICATION,
    LAND_PREPARATION,
    PLOWING,
    CULTIVATION,
    SEEDING,
    PLANTING,
    GROWTH_MONITORING,
    IRRIGATION,
    FERTILIZATION,
    HARVESTING,
    TRANSPORTATION,
    EQUIPMENT_MANAGEMENT,
    TASK_COMPLETION
}

data class AgriculturalActivity(
    val type: ActivityType,
    val targetFieldId: String?,
    val requiredEquipment: List<String> = emptyList(),
    val requiredResources: List<String> = emptyList(),
    val actionSequence: List<String> = emptyList(),
    val completionConditions: List<String> = emptyList(),
    val failureConditions: List<String> = emptyList(),
    val recoveryStrategy: String = "reinspect_and_retry"
)

class AgricultureManager {

    fun identifyActivities(fields: List<com.rioagent.worldmodel.FieldModel>): List<AgriculturalActivity> {
        val activities = mutableListOf<AgriculturalActivity>()
        for (field in fields) {
            if (!field.isPlowed) {
                activities.add(AgriculturalActivity(
                    type = ActivityType.LAND_PREPARATION,
                    targetFieldId = field.id,
                    requiredEquipment = listOf("tractor", "plow"),
                    actionSequence = listOf("select_vehicle", "attach_plow", "navigate_to_field", "plow", "verify_preparation"),
                    completionConditions = listOf("field_marked_plowed")
                ))
            }
            if (field.isPlowed && !field.isPlanted) {
                activities.add(AgriculturalActivity(
                    type = ActivityType.PLANTING,
                    targetFieldId = field.id,
                    requiredEquipment = listOf("tractor", "seeder"),
                    actionSequence = listOf("select_vehicle", "attach_seeder", "load_seed", "navigate_to_field", "plant", "verify_planting"),
                    completionConditions = listOf("field_marked_planted")
                ))
            }
            if (field.isPlanted && field.isHarvestReady) {
                activities.add(AgriculturalActivity(
                    type = ActivityType.HARVESTING,
                    targetFieldId = field.id,
                    requiredEquipment = listOf("tractor", "harvester"),
                    actionSequence = listOf("select_vehicle", "attach_harvester", "navigate_to_field", "harvest", "verify_harvest"),
                    completionConditions = listOf("field_marked_harvested")
                ))
            }
            if (field.isPlanted && !field.isHarvestReady && field.cropType != null) {
                activities.add(AgriculturalActivity(
                    type = ActivityType.GROWTH_MONITORING,
                    targetFieldId = field.id,
                    actionSequence = listOf("observe_crop", "record_growth_stage"),
                    completionConditions = listOf("growth_stage_recorded")
                ))
            }
        }
        return activities
    }
}
