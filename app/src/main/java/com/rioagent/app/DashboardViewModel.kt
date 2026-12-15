package com.rioagent.app

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.rioagent.app.SharedAgentState

class DashboardViewModel : ViewModel() {

    val sharedState = SharedAgentState.getInstance()

    // Agent — delegates to SharedAgentState
    val agentStatus: LiveData<String> = sharedState.getAgentStatus()
    val isRunning: LiveData<Boolean> = sharedState.getAgentRunning()
    val isPaused: LiveData<Boolean> = sharedState.getAgentPaused()

    // Vision — delegates to SharedAgentState
    val visionStatus: LiveData<String> = sharedState.getVisionStatus()
    val detectedCount: LiveData<Int> = sharedState.getDetectedCount()

    // Controller — delegates to SharedAgentState
    val controllerStatus: LiveData<String> = sharedState.getControllerStatus()

    // FPS / perf — delegates to SharedAgentState
    val fps: LiveData<Int> = sharedState.getFps()
    val processingTimeMs: LiveData<Long> = sharedState.getProcessingTimeMs()

    // Task — delegates to SharedAgentState
    val currentTask: LiveData<String> = sharedState.getCurrentTask()
    val progress: LiveData<String> = sharedState.getProgress()

    // Decisions — delegates to SharedAgentState
    val lastDecision: LiveData<String> = sharedState.getLastDecision()
    private val _decisionHistory = MutableLiveData<MutableList<String>>(mutableListOf())
    val decisionHistory: LiveData<MutableList<String>> = _decisionHistory

    // Field intelligence — delegates to SharedAgentState
    val fieldsText: LiveData<String> = sharedState.getFieldsText()
    val soilText: LiveData<String> = sharedState.getSoilText()
    val cropsText: LiveData<String> = sharedState.getCropsText()
    val equipmentText: LiveData<String> = sharedState.getEquipmentText()
    val activityText: LiveData<String> = sharedState.getActivityText()

    // Task manager — delegates to SharedAgentState
    val pendingTasks: LiveData<String> = sharedState.getPendingTasks()
    val activeTask: LiveData<String> = sharedState.getCurrentTask()
    val completedCount: LiveData<Int> = sharedState.getCompletedCount()
    val failedCount: LiveData<Int> = sharedState.getFailedCount()
    val priorityText: LiveData<String> = sharedState.getPriorityText()

    // AI — delegates to SharedAgentState
    private val _aiVision = MutableLiveData<String>("Off")
    val aiVision: LiveData<String> = _aiVision
    val aiDecision: LiveData<String> = sharedState.getAiDecision()
    val aiWorld: LiveData<String> = sharedState.getAiWorld()
    val aiPlanner: LiveData<String> = sharedState.getAiPlanner()

    // Diagnostics — delegates to SharedAgentState
    val lastError: LiveData<String> = sharedState.getLastError()
    val memoryText: LiveData<String> = sharedState.getMemoryText()
    val frameStatus: LiveData<String> = sharedState.getFrameStatus()

    // Instant state reads — delegate to SharedAgentState
    fun isAgentRunning(): Boolean = sharedState.isAgentRunning()
    fun isAgentPaused(): Boolean = sharedState.isAgentPaused()
    fun isAgentLoopRunning(): Boolean = sharedState.isAgentLoopRunning()
    fun isEmergencyStop(): Boolean = sharedState.isEmergencyStop()
    fun isCaptureActive(): Boolean = sharedState.isCaptureActive()
    fun isVisionActive(): Boolean = sharedState.isVisionActive()

    // Setters — delegate to SharedAgentState
    fun setAgentStatus(t: String) { sharedState.setAgentStatus(t) }
    fun setRunning(r: Boolean) { sharedState.setAgentRunning(r) }
    fun setPaused(p: Boolean) { sharedState.setAgentPaused(p) }
    fun setVisionStatus(t: String) { sharedState.setVisionStatus(t) }
    fun setDetectedCount(n: Int) { sharedState.setDetectedCount(n) }
    fun setControllerStatus(t: String) { sharedState.setControllerStatus(t) }
    fun setFps(n: Int) { sharedState.setFps(n) }
    fun setProcessingTime(ms: Long) { sharedState.setProcessingTimeMs(ms) }
    fun setCurrentTask(t: String) { sharedState.setCurrentTask(t) }
    fun setProgress(t: String) { sharedState.setProgress(t) }
    fun setLastDecision(t: String) {
        sharedState.setLastDecision(t)
        val list = _decisionHistory.value ?: mutableListOf()
        list.add(t)
        if (list.size > 200) list.removeAt(0)
        _decisionHistory.value = list
    }
    fun setFieldsText(t: String) { sharedState.setFieldsText(t) }
    fun setSoilText(t: String) { sharedState.setSoilText(t) }
    fun setCropsText(t: String) { sharedState.setCropsText(t) }
    fun setEquipmentText(t: String) { sharedState.setEquipmentText(t) }
    fun setActivityText(t: String) { sharedState.setActivityText(t) }
    fun setPendingTasks(t: String) { sharedState.setPendingTasks(t) }
    fun setActiveTask(t: String) { sharedState.setCurrentTask(t) }
    fun setCompletedCount(n: Int) { sharedState.setCompletedCount(n) }
    fun setFailedCount(n: Int) { sharedState.setFailedCount(n) }
    fun setPriorityText(t: String) { sharedState.setPriorityText(t) }
    fun setAiVision(t: String) { _aiVision.value = t }
    fun setAiDecision(t: String) { sharedState.setAiDecision(t) }
    fun setAiWorld(t: String) { sharedState.setAiWorld(t) }
    fun setAiPlanner(t: String) { sharedState.setAiPlanner(t) }
    fun setLastError(t: String) { sharedState.setLastError(t) }
    fun setMemoryText(t: String) { sharedState.setMemoryText(t) }
    fun setFrameStatus(t: String) { sharedState.setFrameStatus(t) }

    // Read-only diagnostic helpers (no loop, no engine management)
    fun taskManager() {
        val fields = sharedState.getFieldsText().value ?: ""
        setPendingTasks(if (fields.isEmpty() || fields == "No Fields Detected") "No tasks" else "Fields tracked")
        setActiveTask(currentTask.value ?: "Idle")
        setCompletedCount(0)
        setFailedCount(0)
        setPriorityText("Fields first")
    }

    fun settings() {
        setAgentStatus("Settings (configure via rebuild)")
    }

    fun diagnostics() {
        setAgentStatus("Diagnostics OK")
        val rt = Runtime.getRuntime()
        val usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024)
        val maxMb = rt.maxMemory() / (1024 * 1024)
        setMemoryText("$usedMb / $maxMb MB")
    }

    fun onPermissionsResult(requestCode: Int, grantResults: IntArray) {
        // Permissions handled; capture start is gated by user action
    }

    fun shutdown() {
        sharedState.emergencyStop()
    }
}
