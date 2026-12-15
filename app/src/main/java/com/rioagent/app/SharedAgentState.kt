package com.rioagent.app

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.rioagent.memory.FieldEntity
import com.rioagent.memory.TaskHistoryEntity
import com.rioagent.vision.FrameObservation
import com.rioagent.decision.Decision

class SharedAgentState {
    companion object {
        @Volatile private var _instance: SharedAgentState? = null
        fun getInstance(): SharedAgentState {
            return _instance ?: synchronized(this) {
                _instance ?: SharedAgentState().also { _instance = it }
            }
        }
    }

    private val _agentStatus = MutableLiveData<String>("Not Started")
    private val _visionStatus = MutableLiveData<String>("Not Active")
    private val _controllerStatus = MutableLiveData<String>("Not Connected")
    private val _fps = MutableLiveData<Int>(0)
    private val _detectedCount = MutableLiveData<Int>(0)
    private val _currentTask = MutableLiveData<String>("No Task")
    private val _progress = MutableLiveData<String>("--")
    private val _lastDecision = MutableLiveData<String>("No Decision")
    private val _fieldsText = MutableLiveData<String>("No Fields Detected")
    private val _soilText = MutableLiveData<String>("No Soil Data")
    private val _cropsText = MutableLiveData<String>("No Crops Detected")
    private val _equipmentText = MutableLiveData<String>("No Equipment Detected")
    private val _activityText = MutableLiveData<String>("No Activity Detected")
    private val _pendingTasks = MutableLiveData<String>("0 Pending")
    private val _completedCount = MutableLiveData<Int>(0)
    private val _failedCount = MutableLiveData<Int>(0)
    private val _priorityText = MutableLiveData<String>("Normal")
    private val _aiDecision = MutableLiveData<String>("No Decision")
    private val _aiWorld = MutableLiveData<String>("No World State")
    private val _aiPlanner = MutableLiveData<String>("No Plan")
    private val _processingTimeMs = MutableLiveData<Long>(0)
    private val _lastError = MutableLiveData<String>("No Error")
    private val _frameStatus = MutableLiveData<String>("Processing...")
    private val _memoryText = MutableLiveData<String>("Normal")
    private val _agentRunning = MutableLiveData<Boolean>(false)
    private val _agentPaused = MutableLiveData<Boolean>(false)
    private val _isCaptureActive = MutableLiveData<Boolean>(false)
    private val _isVisionActive = MutableLiveData<Boolean>(false)
    private val _isAutoFarm = MutableLiveData<Boolean>(false)
    private val _agentLoopGuard = MutableLiveData<Boolean>(false)
    private val _emergencyStop = MutableLiveData<Boolean>(false)
    private val _capturePermissionNeeded = MutableLiveData<Boolean>(false)
    private val _lastAction = MutableLiveData<String>("None")
    private val _taskProgress = MutableLiveData<String>("--")
    private val _taskPriority = MutableLiveData<String>("Normal")

    fun getAgentStatus(): LiveData<String> = _agentStatus
    fun getVisionStatus(): LiveData<String> = _visionStatus
    fun getControllerStatus(): LiveData<String> = _controllerStatus
    fun getFps(): LiveData<Int> = _fps
    fun getDetectedCount(): LiveData<Int> = _detectedCount
    fun getCurrentTask(): LiveData<String> = _currentTask
    fun getProgress(): LiveData<String> = _progress
    fun getLastDecision(): LiveData<String> = _lastDecision
    fun getFieldsText(): LiveData<String> = _fieldsText
    fun getSoilText(): LiveData<String> = _soilText
    fun getCropsText(): LiveData<String> = _cropsText
    fun getEquipmentText(): LiveData<String> = _equipmentText
    fun getActivityText(): LiveData<String> = _activityText
    fun getPendingTasks(): LiveData<String> = _pendingTasks
    fun getCompletedCount(): LiveData<Int> = _completedCount
    fun getFailedCount(): LiveData<Int> = _failedCount
    fun getPriorityText(): LiveData<String> = _priorityText
    fun getAiDecision(): LiveData<String> = _aiDecision
    fun getAiWorld(): LiveData<String> = _aiWorld
    fun getAiPlanner(): LiveData<String> = _aiPlanner
    fun getProcessingTimeMs(): LiveData<Long> = _processingTimeMs
    fun getLastError(): LiveData<String> = _lastError
    fun getFrameStatus(): LiveData<String> = _frameStatus
    fun getMemoryText(): LiveData<String> = _memoryText
    fun getAgentRunning(): LiveData<Boolean> = _agentRunning
    fun getAgentPaused(): LiveData<Boolean> = _agentPaused
    fun getIsCaptureActive(): LiveData<Boolean> = _isCaptureActive
    fun getIsVisionActive(): LiveData<Boolean> = _isVisionActive
    fun getIsAutoFarm(): LiveData<Boolean> = _isAutoFarm
    fun getAgentLoopGuard(): LiveData<Boolean> = _agentLoopGuard
    fun getEmergencyStop(): LiveData<Boolean> = _emergencyStop
    fun getCapturePermissionNeeded(): LiveData<Boolean> = _capturePermissionNeeded
    fun getLastAction(): LiveData<String> = _lastAction
    fun getTaskProgress(): LiveData<String> = _taskProgress
    fun getTaskPriority(): LiveData<String> = _taskPriority

    fun setAgentStatus(status: String) { _agentStatus.value = status }
    fun setVisionStatus(status: String) { _visionStatus.value = status }
    fun setControllerStatus(status: String) { _controllerStatus.value = status }
    fun setFps(fps: Int) { _fps.value = fps }
    fun setDetectedCount(count: Int) { _detectedCount.value = count }
    fun setCurrentTask(task: String) { _currentTask.value = task }
    fun setProgress(progress: String) { _progress.value = progress }
    fun setLastDecision(decision: String) { _lastDecision.value = decision }
    fun setFieldsText(text: String) { _fieldsText.value = text }
    fun setSoilText(text: String) { _soilText.value = text }
    fun setCropsText(text: String) { _cropsText.value = text }
    fun setEquipmentText(text: String) { _equipmentText.value = text }
    fun setActivityText(text: String) { _activityText.value = text }
    fun setPendingTasks(text: String) { _pendingTasks.value = text }
    fun setCompletedCount(count: Int) { _completedCount.value = count }
    fun setFailedCount(count: Int) { _failedCount.value = count }
    fun setPriorityText(text: String) { _priorityText.value = text }
    fun setAiDecision(text: String) { _aiDecision.value = text }
    fun setAiWorld(text: String) { _aiWorld.value = text }
    fun setAiPlanner(text: String) { _aiPlanner.value = text }
    fun setProcessingTimeMs(ms: Long) { _processingTimeMs.value = ms }
    fun setLastError(error: String) { _lastError.value = error }
    fun setFrameStatus(status: String) { _frameStatus.value = status }
    fun setMemoryText(text: String) { _memoryText.value = text }
    fun setAgentRunning(running: Boolean) { _agentRunning.value = running }
    fun setAgentPaused(paused: Boolean) { _agentPaused.value = paused }
    fun setIsCaptureActive(active: Boolean) { _isCaptureActive.value = active }
    fun setIsVisionActive(active: Boolean) { _isVisionActive.value = active }
    fun setIsAutoFarm(active: Boolean) { _isAutoFarm.value = active }
    fun setVisionRunning(running: Boolean) { _isVisionActive.value = running }
    fun setControllerRunning(running: Boolean) { _controllerStatus.value = if (running) "Controller Active" else "Controller Stopped" }
    fun setLastDetection(detection: String) { _detectedCount.value = detection.length }
    fun setVisionState(state: String) { _visionStatus.value = state }
    fun setAgentLoopGuard(guard: Boolean) { _agentLoopGuard.value = guard }
    fun setEmergencyStop(stop: Boolean) { _emergencyStop.value = stop }
    fun setCapturePermissionNeeded(needed: Boolean) { _capturePermissionNeeded.value = needed }
    fun setLastAction(action: String) { _lastAction.value = action }
    fun setTaskProgress(progress: String) { _taskProgress.value = progress }
    fun setTaskPriority(priority: String) { _taskPriority.value = priority }

    fun isCaptureActive(): Boolean = _isCaptureActive.value ?: false
    fun isVisionActive(): Boolean = _isVisionActive.value ?: false
    fun isAgentRunning(): Boolean = _agentRunning.value ?: false
    fun isAgentPaused(): Boolean = _agentPaused.value ?: false
    fun isAgentLoopGuard(): Boolean = _agentLoopGuard.value ?: false
    fun isEmergencyStop(): Boolean = _emergencyStop.value ?: false
    fun isAgentLoopRunning(): Boolean = _agentLoopGuard.value ?: false

    fun toggleAgentLoopGuard() {
        _agentLoopGuard.value = !(_agentLoopGuard.value ?: false)
    }

    fun startAgent() {
        if (_emergencyStop.value == true) {
            _agentStatus.value = "Blocked by Emergency Stop"
            return
        }
        _agentRunning.value = true
        _agentLoopGuard.value = true
        _agentStatus.value = "Running"
    }

    fun pauseAgent() {
        _agentLoopGuard.value = false
        _agentStatus.value = "Paused"
    }

    fun resumeAgent() {
        _agentLoopGuard.value = true
        _agentStatus.value = "Running"
    }

    fun emergencyStop() {
        _emergencyStop.value = true
        _agentLoopGuard.value = false
        _agentStatus.value = "Emergency Stop"
    }

    fun clearEmergencyStop() {
        _emergencyStop.value = false
        _agentLoopGuard.value = false
        _agentStatus.value = "Emergency Cleared — Start Required"
    }

    fun startCapture() {
        _isCaptureActive.value = true
        _controllerStatus.value = "Capture Active"
    }

    fun stopCapture() {
        _isCaptureActive.value = false
        _controllerStatus.value = "Capture Stopped"
    }

    fun scanField() {
        if (_isCaptureActive.value != true) {
            _fieldsText.value = "No frame available"
            _soilText.value = "No soil data"
            _cropsText.value = "No crops detected"
            _lastError.value = "Capture not active — start screen capture first"
            return
        }
        _fieldsText.value = "Scanning..."
        _soilText.value = "Analyzing..."
        _cropsText.value = "Analyzing..."
    }

    fun enableAutoFarm() {
        _isAutoFarm.value = true
        _agentStatus.value = "Auto Farm Enabled"
    }

    fun disableAutoFarm() {
        _isAutoFarm.value = false
        _agentStatus.value = "Auto Farm Disabled"
    }
}
