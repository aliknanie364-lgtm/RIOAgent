package com.rioagent.memory

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "fields")
data class FieldEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "bounds_left") val boundsLeft: Int,
    @ColumnInfo(name = "bounds_top") val boundsTop: Int,
    @ColumnInfo(name = "bounds_right") val boundsRight: Int,
    @ColumnInfo(name = "bounds_bottom") val boundsBottom: Int,
    @ColumnInfo(name = "crop_type") val cropType: String?,
    @ColumnInfo(name = "growth_stage") val growthStage: Float,
    @ColumnInfo(name = "is_harvest_ready") val isHarvestReady: Boolean,
    @ColumnInfo(name = "is_plowed") val isPlowed: Boolean,
    @ColumnInfo(name = "is_planted") val isPlanted: Boolean,
    @ColumnInfo(name = "last_observed_ns") val lastObservedNs: Long,
    @ColumnInfo(name = "confidence") val confidence: Float
)

@Entity(tableName = "task_history")
data class TaskHistoryEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "task_type") val taskType: String,
    @ColumnInfo(name = "target_field_id") val targetFieldId: String?,
    @ColumnInfo(name = "status") val status: String,
    @ColumnInfo(name = "progress") val progress: Float,
    @ColumnInfo(name = "started_ns") val startedNs: Long,
    @ColumnInfo(name = "completed_ns") val completedNs: Long?,
    @ColumnInfo(name = "failure_reason") val failureReason: String?
)

@Entity(tableName = "crop_states")
data class CropStateEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "field_id") val fieldId: String,
    @ColumnInfo(name = "crop_type") val cropType: String,
    @ColumnInfo(name = "growth_stage") val growthStage: Float,
    @ColumnInfo(name = "is_harvest_ready") val isHarvestReady: Boolean,
    @ColumnInfo(name = "last_observed_ns") val lastObservedNs: Long,
    @ColumnInfo(name = "confidence") val confidence: Float
)
