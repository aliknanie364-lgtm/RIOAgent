package com.rioagent.app

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModelProvider
import com.rioagent.app.R
import com.rioagent.capture.ScreenCaptureManager

class MainActivity : AppCompatActivity() {

    private lateinit var viewModel: DashboardViewModel
    private lateinit var sharedState: SharedAgentState
    private lateinit var permissionManager: PermissionManager
    private lateinit var captureManager: ScreenCaptureManager

    private val sections by lazy {
        listOf(
            R.id.sectionDashboard,
            R.id.sectionFieldIntel,
            R.id.sectionAutonomous,
            R.id.sectionTasks,
            R.id.sectionAi,
            R.id.sectionDiagnostics
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)

        viewModel = ViewModelProvider(this)[DashboardViewModel::class.java]
        sharedState = SharedAgentState.getInstance()
        permissionManager = PermissionManager(this)
        captureManager = ScreenCaptureManager.getInstance(applicationContext)

        setContentView(R.layout.activity_main)

        setupLanguageButton()
        setupTabNavigation()
        setupControlButtons()
        observeState()

        // Request permissions
        permissionManager.checkAndRequest()
        permissionManager.ensureOverlayPermission()

        // Start OverlayService
        val overlayIntent = Intent(this, OverlayService::class.java)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            startForegroundService(overlayIntent)
        } else {
            startService(overlayIntent)
        }
    }

    private fun setupLanguageButton() {
        findViewById<Button>(R.id.btnLanguage)?.setOnClickListener {
            val current = java.util.Locale.getDefault().toString()
            val newLocale = if (current.startsWith("ar")) "en" else "ar"
        }
    }

    private fun setupTabNavigation() {
        val tabIds = listOf(
            R.id.tabDashboard,
            R.id.tabFieldIntel,
            R.id.tabAutonomous,
            R.id.tabTasks,
            R.id.tabAi,
            R.id.tabDiagnostics
        )

        for (i in tabIds.indices) {
            findViewById<Button>(tabIds[i])?.setOnClickListener {
                showSection(i)
            }
        }

        showSection(0)
    }

    private fun showSection(index: Int) {
        for (i in sections.indices) {
            findViewById<LinearLayout>(sections[i])?.visibility =
                if (i == index) View.VISIBLE else View.GONE
        }
    }

    private fun sendAgentCommand(action: String) {
        val intent = Intent(this, AgentService::class.java)
        intent.action = action
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    private fun setupControlButtons() {
        findViewById<Button>(R.id.btnStartAutonomous)?.setOnClickListener {
            sendAgentCommand("START")
        }

        findViewById<Button>(R.id.btnPause)?.setOnClickListener {
            sendAgentCommand("PAUSE")
        }

        findViewById<Button>(R.id.btnResume)?.setOnClickListener {
            sendAgentCommand("RESUME")
        }

        findViewById<Button>(R.id.btnEmergencyStop)?.setOnClickListener {
            sendAgentCommand("EMERGENCY_STOP")
        }

        findViewById<Button>(R.id.btnScreenCapture)?.setOnClickListener {
            requestCapturePermission()
        }

        findViewById<Button>(R.id.btnScanField)?.setOnClickListener {
            sendAgentCommand("SCAN_FIELD")
        }

        findViewById<Button>(R.id.btnAutoFarm)?.setOnClickListener {
            sharedState.enableAutoFarm()
        }

        findViewById<Button>(R.id.btnManualControl)?.setOnClickListener {
            sharedState.disableAutoFarm()
        }

        findViewById<Button>(R.id.btnTaskManager)?.setOnClickListener {
            viewModel.setAgentStatus("Task Manager opened")
        }

        findViewById<Button>(R.id.btnDecisionHistory)?.setOnClickListener {
            viewModel.setAgentStatus("Decision History opened")
        }

        findViewById<Button>(R.id.btnSettings)?.setOnClickListener {
            viewModel.setAgentStatus("Settings opened")
        }

        findViewById<Button>(R.id.btnDiagnostics)?.setOnClickListener {
            showSection(5)
        }
    }

    private fun requestCapturePermission() {
        if (sharedState.isCaptureActive()) {
            sendAgentCommand("CAPTURE_READY")
            return
        }
        captureManager.startCapture(this) { success ->
            runOnUiThread {
                if (success) {
                    sendAgentCommand("CAPTURE_READY")
                } else {
                    sharedState.setAgentStatus("Capture failed — check permissions")
                    sharedState.setLastError("Screen capture failed")
                }
            }
        }
    }

    private fun observeState() {
        sharedState.getAgentStatus().observe(this) { status: String? ->
            viewModel.setAgentStatus(status!!)
            findViewById<TextView>(R.id.tvAgentStatus)?.text = status!!
            findViewById<TextView>(R.id.dashAgentStatus)?.text = status!!
        }

        sharedState.getVisionStatus().observe(this) { status: String? ->
            viewModel.setVisionStatus(status!!)
            findViewById<TextView>(R.id.tvVisionStatus)?.text = status!!
            findViewById<TextView>(R.id.dashVisionStatus)?.text = status!!
        }

        sharedState.getControllerStatus().observe(this) { status: String? ->
            viewModel.setControllerStatus(status!!)
            findViewById<TextView>(R.id.tvControllerStatus)?.text = status!!
            findViewById<TextView>(R.id.dashControllerStatus)?.text = status!!
        }

        sharedState.getFps().observe(this) { fps: Int? ->
            viewModel.setFps(fps!!)
            findViewById<TextView>(R.id.tvFps)?.text = fps!!.toString()
            findViewById<TextView>(R.id.dashFps)?.text = fps!!.toString()
        }

        sharedState.getDetectedCount().observe(this) { count: Int? ->
            viewModel.setDetectedCount(count!!)
            findViewById<TextView>(R.id.dashDetected)?.text = count!!.toString()
        }

        sharedState.getCurrentTask().observe(this) { task: String? ->
            viewModel.setCurrentTask(task!!)
            findViewById<TextView>(R.id.dashCurrentTask)?.text = task!!
        }

        sharedState.getProgress().observe(this) { progress: String? ->
            viewModel.setProgress(progress!!)
            findViewById<TextView>(R.id.dashProgress)?.text = progress!!
        }

        sharedState.getLastDecision().observe(this) { decision: String? ->
            viewModel.setLastDecision(decision!!)
            findViewById<TextView>(R.id.dashLastDecision)?.text = decision!!
        }

        sharedState.getFieldsText().observe(this) { text: String? ->
            viewModel.setFieldsText(text!!)
            findViewById<TextView>(R.id.fiFields)?.text = text!!
        }

        sharedState.getSoilText().observe(this) { text: String? ->
            viewModel.setSoilText(text!!)
            findViewById<TextView>(R.id.fiSoil)?.text = text!!
        }

        sharedState.getCropsText().observe(this) { text: String? ->
            viewModel.setCropsText(text!!)
            findViewById<TextView>(R.id.fiCrops)?.text = text!!
        }

        sharedState.getEquipmentText().observe(this) { text: String? ->
            viewModel.setEquipmentText(text!!)
            findViewById<TextView>(R.id.fiEquipment)?.text = text!!
        }

        sharedState.getActivityText().observe(this) { text: String? ->
            viewModel.setActivityText(text!!)
            findViewById<TextView>(R.id.fiActivity)?.text = text!!
        }

        sharedState.getPendingTasks().observe(this) { text: String? ->
            viewModel.setPendingTasks(text!!)
            findViewById<TextView>(R.id.tmPending)?.text = text!!
        }

        sharedState.getCompletedCount().observe(this) { count: Int? ->
            viewModel.setCompletedCount(count!!)
            findViewById<TextView>(R.id.tmCompleted)?.text = count!!.toString()
        }

        sharedState.getFailedCount().observe(this) { count: Int? ->
            viewModel.setFailedCount(count!!)
            findViewById<TextView>(R.id.tmFailed)?.text = count!!.toString()
        }

        sharedState.getPriorityText().observe(this) { text: String? ->
            viewModel.setPriorityText(text!!)
            findViewById<TextView>(R.id.tmPriority)?.text = text!!
        }

        sharedState.getAiDecision().observe(this) { text: String? ->
            viewModel.setAiDecision(text!!)
            findViewById<TextView>(R.id.aiDecision)?.text = text!!
        }

        sharedState.getAiWorld().observe(this) { text: String? ->
            viewModel.setAiWorld(text!!)
            findViewById<TextView>(R.id.aiWorld)?.text = text!!
        }

        sharedState.getAiPlanner().observe(this) { text: String? ->
            viewModel.setAiPlanner(text!!)
            findViewById<TextView>(R.id.aiPlanner)?.text = text!!
        }

        sharedState.getProcessingTimeMs().observe(this) { ms: Long? ->
            viewModel.setProcessingTime(ms!!)
            findViewById<TextView>(R.id.diagProcTime)?.text = ms!!.toString() + " ms"
        }

        sharedState.getLastError().observe(this) { error: String? ->
            viewModel.setLastError(error!!)
            findViewById<TextView>(R.id.diagLastError)?.text = error!!
        }

        sharedState.getFrameStatus().observe(this) { status: String? ->
            viewModel.setFrameStatus(status!!)
            findViewById<TextView>(R.id.diagFrameStatus)?.text = status!!
        }

        sharedState.getMemoryText().observe(this) { text: String? ->
            viewModel.setMemoryText(text!!)
            findViewById<TextView>(R.id.diagMemory)?.text = text!!
        }

        // Observe capture permission needed flag
        sharedState.getCapturePermissionNeeded().observe(this) { needed: Boolean? ->
            if (needed == true) {
                // UI can show a hint to the user to grant capture permission
                // The actual permission request is triggered by btnScreenCapture
            }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        captureManager.onActivityResult(requestCode, resultCode, data) { granted ->
            runOnUiThread {
                if (granted) {
                    sendAgentCommand("CAPTURE_READY")
                } else {
                    sharedState.setAgentStatus("Screen capture not authorized")
                    sharedState.setLastError("Screen capture not authorized")
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        // Don't stop the agent when activity is destroyed
        // The overlay and agent continue running in background
    }
}
