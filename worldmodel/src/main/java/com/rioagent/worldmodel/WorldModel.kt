package com.rioagent.worldmodel

import com.rioagent.memory.AgriculturalDatabase
import com.rioagent.memory.FieldEntity
import com.rioagent.memory.CropStateEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class FieldModel(
    val id: String,
    val name: String,
    val bounds: android.graphics.Rect,
    val cropType: String? = null,
    val growthStage: Float = 0f,
    val isHarvestReady: Boolean = false,
    val isPlowed: Boolean = false,
    val isPlanted: Boolean = false,
    val lastObservedNs: Long = 0,
    val confidence: Float = 0f
)

data class CropModel(
    val fieldId: String,
    val cropType: String,
    val growthStage: Float,
    val isHarvestReady: Boolean,
    val estimatedYield: Float = 0f,
    val lastObservedNs: Long = 0,
    val confidence: Float = 0f
)

data class VehicleModel(
    val id: String,
    val type: String,
    val position: android.graphics.Point,
    val heading: Float = 0f,
    val isAvailable: Boolean = true,
    val hasImplement: Boolean = false,
    val lastObservedNs: Long = 0,
    val confidence: Float = 0f
)

data class TaskModel(
    val id: String,
    val type: String,
    val targetFieldId: String?,
    val status: String,
    val progress: Float = 0f,
    val requiredEquipment: List<String> = emptyList(),
    val completionConditions: List<String> = emptyList()
)

data class AgriculturalObservation(
    val timestampNs: Long,
    val fields: List<FieldModel> = emptyList(),
    val vehicles: List<VehicleModel> = emptyList(),
    val uiElements: List<String> = emptyList(),
    val warnings: List<String> = emptyList()
)

class WorldModel private constructor(private val database: AgriculturalDatabase) {

    companion object {
        @Volatile private var instance: WorldModel? = null
        fun getInstance(database: AgriculturalDatabase): WorldModel {
            return instance ?: synchronized(this) {
                instance ?: WorldModel(database).also { instance = it }
            }
        }
    }

    private val fields = mutableMapOf<String, FieldModel>()
    private val vehicles = mutableMapOf<String, VehicleModel>()
    private var currentTask: TaskModel? = null

    fun updateFromObservation(obs: AgriculturalObservation) {
        for (field in obs.fields) {
            val existing = fields[field.id]
            val merged = if (existing == null) field else {
                existing.copy(
                    cropType = field.cropType ?: existing.cropType,
                    growthStage = if (field.confidence > existing.confidence) field.growthStage else existing.growthStage,
                    isHarvestReady = field.isHarvestReady,
                    isPlowed = field.isPlowed,
                    isPlanted = field.isPlanted,
                    lastObservedNs = field.lastObservedNs,
                    confidence = field.confidence.coerceAtLeast(existing.confidence)
                )
            }
            fields[field.id] = merged
            persistField(merged)
        }
        for (vehicle in obs.vehicles) {
            vehicles[vehicle.id] = vehicle
        }
    }

    fun getFields(): List<FieldModel> = fields.values.toList()
    fun getField(id: String): FieldModel? = fields[id]
    fun getVehicles(): List<VehicleModel> = vehicles.values.toList()
    fun getCurrentTask(): TaskModel? = currentTask
    fun setCurrentTask(task: TaskModel) { currentTask = task }

    fun getHarvestReadyFields(): List<FieldModel> =
        fields.values.filter { it.isHarvestReady }.toList()

    fun getUnplantedFields(): List<FieldModel> =
        fields.values.filter { !it.isPlanted }.toList()

    private fun persistField(field: FieldModel) {
        CoroutineScope(Dispatchers.IO).launch {
            withContext(Dispatchers.IO) {
                val entity = FieldEntity(
                    id = field.id,
                    name = field.name,
                    boundsLeft = field.bounds.left,
                    boundsTop = field.bounds.top,
                    boundsRight = field.bounds.right,
                    boundsBottom = field.bounds.bottom,
                    cropType = field.cropType,
                    growthStage = field.growthStage,
                    isHarvestReady = field.isHarvestReady,
                    isPlowed = field.isPlowed,
                    isPlanted = field.isPlanted,
                    lastObservedNs = field.lastObservedNs,
                    confidence = field.confidence
                )
                database.fieldDao().insert(entity)
            }
        }
    }
}
