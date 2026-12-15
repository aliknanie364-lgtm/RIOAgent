package com.rioagent.app

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.util.Log
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.rioagent.app.SharedAgentState
import com.rioagent.capture.ScreenCaptureManager
import com.rioagent.decision.DecisionEngine
import com.rioagent.memory.AgriculturalDatabase
import com.rioagent.vision.VisionEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class AgentService : Service() {

    private lateinit var agentState: SharedAgentState
    private lateinit var captureManager: ScreenCaptureManager
    private lateinit var visionEngine: VisionEngine
    private lateinit var decisionEngine: DecisionEngine
    private lateinit var database: AgriculturalDatabase

    private val agentScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var agentLoopJob: Job? = null

    private val CHANNEL_ID = "rio_agent_channel"

    override fun onCreate() {
        super.onCreate()
        agentState = SharedAgentState.getInstance()
        captureManager = ScreenCaptureManager.getInstance(applicationContext)
        visionEngine = VisionEngine.getInstance(captureManager)
        database = AgriculturalDatabase.getInstance(applicationContext)
        decisionEngine = DecisionEngine.getInstance(visionEngine, database)

        createNotificationChannel()

        agentState.setControllerStatus("Service started")
        agentState.setLastAction("Service started")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: "START"

        // Start foreground promptly for actions that require it
        when (action) {
            "START", "PAUSE", "RESUME", "EMERGENCY_STOP", "START_CAPTURE", "STOP_CAPTURE", "CAPTURE_READY" -> {
                startForegroundServiceIfNeeded()
            }
        }

        when (action) {
            "START" -> handleStart()
            "PAUSE" -> handlePause()
            "RESUME" -> handleResume()
            "EMERGENCY_STOP" -> handleEmergencyStop()
            "CLEAR_EMERGENCY_STOP" -> handleClearEmergencyStop()
            "START_CAPTURE" -> handleStartCapture()
            "STOP_CAPTURE" -> handleStopCapture()
            "CAPTURE_READY" -> handleCaptureReady()
            "SCAN_FIELD" -> handleScanField()
            "AUTO_FARM" -> handleAutoFarm()
        }
        return START_STICKY
    }

    private fun handleScanField() {
        if (!agentState.isCaptureActive()) {
            agentState.setAgentStatus("No frame available — start capture first")
            agentState.setLastError("Capture not active")
            return
        }
        agentState.setAgentStatus("Scanning field...")
        // Scan field is a read-only analysis of the current frame
        // Results are written to SharedAgentState by the AgentLoop or on demand
    }

    private fun handleClearEmergencyStop() {
        agentState.clearEmergencyStop()
        agentState.setAgentStatus("Emergency Cleared — Start Required")
        agentState.setLastError("Emergency stop cleared — press START to resume")
    }

    private fun handleAutoFarm() {
        agentState.enableAutoFarm()
        agentState.setAgentStatus("Auto Farm Enabled")
    }

    private fun startForegroundServiceIfNeeded() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val notification = NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("RIO Agent")
                .setContentText("Agent running in background")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .build()
            startForeground(1, notification)
        }
    }

    private fun handleStart() {
        if (agentState.isEmergencyStop()) {
            agentState.setLastError("Emergency stop active — clear emergency stop first")
            agentState.setAgentStatus("Blocked by Emergency Stop")
            return
        }
        if (agentState.isAgentLoopRunning()) {
            return // Already running
        }
        if (!agentState.isCaptureActive()) {
            // Set running intent so handleCaptureReady can start engines when capture becomes available
            agentState.setAgentRunning(true)
            agentState.setAgentLoopGuard(false)
            agentState.setCapturePermissionNeeded(true)
            agentState.setAgentStatus("Capture required — start screen capture first")
            return
        }

        // 1. فعّل حالة التشغيل والحارس قبل إطلاق الحلقة
        agentState.startAgent()

        // 2. ابدأ المحركات (مع معالجة الفشل)
        try {
            startEngines()
        } catch (e: Exception) {
            stopEngines()
            agentState.setAgentLoopGuard(false)
            agentState.setAgentRunning(false)
            agentState.setAgentStatus("Failed to start engines")
            agentState.setLastError(e.message ?: "Engine start failed")
            return
        }

        // 3. أطلق الحلقة — ستجد _agentLoopGuard = true وتستمر في العمل
        startAgentLoop()

        // 4. تأكد من أن الحلقة أُطلقت فعلياً، وإلا أعد الحالة إلى آمنة
        if (agentLoopJob == null || agentLoopJob?.isActive != true) {
            agentState.setAgentLoopGuard(false)
            agentState.setAgentRunning(false)
            agentState.setAgentStatus("Failed to start agent loop")
            agentState.setLastError("Agent loop did not start")
            stopEngines()
            return
        }

        agentState.setAgentStatus("Agent running")
    }

    private fun handlePause() {
        if (!agentState.isAgentRunning()) return
        agentState.setAgentPaused(true)
        agentState.setAgentStatus("Agent paused — capture still active")
    }

    private fun handleResume() {
        if (!agentState.isAgentRunning()) return
        if (agentState.isEmergencyStop()) {
            agentState.setAgentStatus("Blocked by Emergency Stop")
            return
        }
        agentState.setAgentPaused(false)
        agentState.setAgentStatus("Agent resumed")
    }

    private fun handleEmergencyStop() {
        agentScope.launch {
            stopAgentLoopSafely()
        }
        stopEngines()
        captureManager.stopCapture()
        agentState.emergencyStop()
        agentState.setAgentRunning(false)
        agentState.setAgentPaused(false)
        agentState.setCapturePermissionNeeded(false)
        agentState.setAgentStatus("Emergency Stop")
        agentState.setLastError("Emergency stop triggered")
    }

    private fun handleStartCapture() {
        if (agentState.isCaptureActive()) return
        // Capture permission must be requested from Activity (MainActivity)
        agentState.setCapturePermissionNeeded(true)
        agentState.setAgentStatus("Capture permission required from Activity")
    }

    private fun handleCaptureReady() {
        agentState.startCapture()
        agentState.setCapturePermissionNeeded(false)
        agentState.setControllerStatus("Capture Active")
        agentState.setAgentStatus("Capture active")

        // If agent was supposed to start, start it now
        if (agentState.isAgentRunning() && !agentState.isEmergencyStop()) {
            // Activate agent state and loop guard before starting engines
            agentState.startAgent()

            // Start engines with failure handling
            try {
                startEngines()
            } catch (e: Exception) {
                stopEngines()
                agentState.setAgentLoopGuard(false)
                agentState.setAgentRunning(false)
                agentState.setAgentPaused(false)
                agentState.setVisionStatus("Off")
                agentState.setIsVisionActive(false)
                agentState.setControllerStatus("Stopped")
                agentState.setAgentStatus("Failed to start engines")
                agentState.setLastError(e.message ?: "Engine start failed")
                return
            }

            // Launch loop and verify it started
            startAgentLoop()
            if (agentLoopJob == null || agentLoopJob?.isActive != true) {
                agentState.setAgentLoopGuard(false)
                agentState.setAgentRunning(false)
                agentState.setVisionStatus("Off")
                agentState.setIsVisionActive(false)
                agentState.setAgentStatus("Failed to start agent loop")
                agentState.setLastError("Agent loop did not start")
                stopEngines()
                return
            }

            agentState.setAgentStatus("Agent running")
        }
    }

    private fun handleStopCapture() {
        agentScope.launch {
            stopAgentLoopSafely()
        }
        stopEngines()
        captureManager.stopCapture()
        agentState.stopCapture()
        agentState.setAgentLoopGuard(false)
        agentState.setAgentRunning(false)
        agentState.setAgentPaused(false)
        agentState.setCapturePermissionNeeded(false)
        agentState.setControllerStatus("Capture Stopped")
        agentState.setAgentStatus("Capture stopped")
    }

    private fun startEngines() {
        visionEngine.start()
        decisionEngine.start()
        agentState.setVisionStatus("On")
        agentState.setIsVisionActive(true)
        agentState.setControllerStatus("Controller Active")
    }

    private fun stopEngines() {
        var visionStopped = false
        var decisionStopped = false
        try {
            visionEngine.stop()
            visionStopped = true
        } catch (e: Exception) {
            Log.e("AgentService", "Failed to stop VisionEngine", e)
            agentState.setLastError("VisionEngine stop failed: ${e.message}")
        }
        try {
            decisionEngine.stop()
            decisionStopped = true
        } catch (e: Exception) {
            Log.e("AgentService", "Failed to stop DecisionEngine", e)
            agentState.setLastError("DecisionEngine stop failed: ${e.message}")
        }
        if (visionStopped && decisionStopped) {
            agentState.setVisionStatus("Off")
            agentState.setIsVisionActive(false)
            agentState.setControllerStatus("Controller Stopped")
        } else {
            agentState.setVisionStatus("Stop Error")
            agentState.setControllerStatus("Controller Error")
        }
    }

    private fun startAgentLoop() {
        if (agentLoopJob?.isActive == true) return

        agentLoopJob = agentScope.launch {
            while (agentLoopJob?.isActive != false && agentState.isAgentLoopRunning()) {
                if (agentState.isEmergencyStop()) {
                    break
                }
                if (agentState.isAgentPaused()) {
                    delay(200)
                    continue
                }

                try {
                    val start = System.currentTimeMillis()
                    val observation = visionEngine.captureFrame()
                    val decision = decisionEngine.decide(observation)
                    val elapsed = System.currentTimeMillis() - start

                    agentState.setLastDecision(decision.summary)
                    agentState.setCurrentTask(decision.selectedTask)
                    agentState.setProgress(decision.progress)
                    agentState.setFps(if (elapsed > 0) (1000.0 / elapsed).toInt().coerceAtMost(60) else 0)
                    agentState.setProcessingTimeMs(elapsed)
                    agentState.setDetectedCount(observation.detections.size)
                    agentState.setFrameStatus("On")

                    val counts = observation.detections.groupBy { it.type }
                    val fields = counts["field"]?.size ?: 0
                    val crops = counts["crop"]?.size ?: 0
                    val equip = counts["equipment"]?.size ?: 0
                    agentState.setFieldsText(if (fields > 0) "$fields region(s)" else "None detected")
                    agentState.setCropsText(if (crops > 0) "$crops region(s)" else "None detected")
                    agentState.setEquipmentText(if (equip > 0) "$equip region(s)" else "None detected")
                    agentState.setActivityText(decision.state.name)

                } catch (e: Exception) {
                    agentState.setLastError(e.message ?: "Loop error")
                }

                delay(200)
            }
        }
    }

    private suspend fun stopAgentLoopSafely(timeoutMs: Long = 2000) {
        agentLoopJob?.cancel()
        try {
            agentLoopJob?.join()
        } catch (e: Exception) {
            Log.e("AgentService", "Agent loop join failed", e)
        }
        agentLoopJob = null
    }

    private fun createNotificationChannel() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val channel = android.app.NotificationChannel(
                CHANNEL_ID,
                "RIO Agent",
                android.app.NotificationManager.IMPORTANCE_LOW
            )
            (getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager)
                .createNotificationChannel(channel)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        agentScope.launch {
            stopAgentLoopSafely()
        }
        stopEngines()
        captureManager.stopCapture()
        agentState.emergencyStop()
        agentState.setAgentRunning(false)
        agentState.setAgentPaused(false)
        agentState.setControllerStatus("Service stopped")
        super.onDestroy()
    }
}
