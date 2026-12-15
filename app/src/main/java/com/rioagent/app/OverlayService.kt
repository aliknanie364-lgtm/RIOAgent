package com.rioagent.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.rioagent.app.R
import android.util.Log
import android.view.WindowManager.BadTokenException


class OverlayService : Service() {
    private lateinit var windowManager: WindowManager
    private var overlayView: View? = null
    private var modMenu: View? = null
    private val CHANNEL_ID = "rio_overlay_channel"
    private val sharedState = SharedAgentState.getInstance()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        setupOverlay()
        startForeground(1, createNotification())
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "RIO Agent Overlay",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("RIO Agent Overlay")
            .setContentText("Agent running")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()
    }

    private fun setupOverlay() {
        val inflater = android.view.LayoutInflater.from(this)
        overlayView = inflater.inflate(R.layout.overlay_mod_menu, null)
        modMenu = overlayView

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.TOP or Gravity.START
        params.x = 100
        params.y = 100

        overlayView?.setOnTouchListener(object : View.OnTouchListener {
            private var dragStartX = 0f
            private var dragStartY = 0f
            private var initialX = 0
            private var initialY = 0

            override fun onTouch(v: View?, event: MotionEvent?): Boolean {
                when (event?.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        dragStartX = event.rawX
                        dragStartY = event.rawY
                        initialX = params.x
                        initialY = params.y
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = event.rawX - dragStartX
                        val dy = event.rawY - dragStartY
                        params.x = initialX + dx.toInt()
                        params.y = initialY + dy.toInt()
                        windowManager.updateViewLayout(overlayView, params)
                        return true
                    }
                    MotionEvent.ACTION_UP -> {
                        return true
                    }
                }
                return false
            }
        })

        setupModMenuButtons()
        try {
            if (canDrawOverlays()) {
                windowManager.addView(overlayView, params)
            } else {
                Log.w("OverlayService", "SYSTEM_ALERT_WINDOW permission not granted — overlay will not be shown")
            }
        } catch (e: SecurityException) {
            Log.e("OverlayService", "SecurityException adding overlay view", e)
        } catch (e: BadTokenException) {
            Log.e("OverlayService", "BadTokenException adding overlay view", e)
        }
    }

    private fun canDrawOverlays(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            android.provider.Settings.canDrawOverlays(this)
        } else {
            true
        }
    }

    private fun sendCommand(action: String) {
        val intent = Intent(this, com.rioagent.app.AgentService::class.java)
        intent.action = action
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    private fun setupModMenuButtons() {
        modMenu?.let { root ->
            root.findViewById<Button>(R.id.btnStartAi)?.setOnClickListener {
                sendCommand("START")
                Log.d("OverlayService", "START AI clicked")
            }
            root.findViewById<Button>(R.id.btnPauseAi)?.setOnClickListener {
                sendCommand("PAUSE")
                Log.d("OverlayService", "PAUSE AI clicked")
            }
            root.findViewById<Button>(R.id.btnResumeAi)?.setOnClickListener {
                sendCommand("RESUME")
                Log.d("OverlayService", "RESUME AI clicked")
            }
            root.findViewById<Button>(R.id.btnEmergencyStop)?.setOnClickListener {
                sendCommand("EMERGENCY_STOP")
                Log.d("OverlayService", "EMERGENCY STOP clicked")
            }
            root.findViewById<Button>(R.id.btnAutoFarm)?.setOnClickListener {
                sendCommand("AUTO_FARM")
                Log.d("OverlayService", "AUTO FARM clicked")
            }
            root.findViewById<Button>(R.id.btnScanField)?.setOnClickListener {
                sendCommand("SCAN_FIELD")
                Log.d("OverlayService", "SCAN FIELD clicked")
            }
            root.findViewById<Button>(R.id.btnVision)?.setOnClickListener {
                val status = sharedState.getVisionStatus().value ?: "Unknown"
                Log.d("OverlayService", "VISION status: $status")
            }
            root.findViewById<Button>(R.id.btnCurrentTask)?.setOnClickListener {
                val task = sharedState.getCurrentTask().value ?: "No Task"
                Log.d("OverlayService", "CURRENT TASK: $task")
            }
            root.findViewById<Button>(R.id.btnTaskList)?.setOnClickListener {
                val pending = sharedState.getPendingTasks().value ?: "0 Pending"
                Log.d("OverlayService", "TASK LIST: $pending")
            }
            root.findViewById<Button>(R.id.btnMinimize)?.setOnClickListener {
                minimizeOverlay()
            }
            root.findViewById<Button>(R.id.btnCloseOverlay)?.setOnClickListener {
                closeOverlay()
            }
        }
    }

    private fun minimizeOverlay() {
        modMenu?.visibility = View.GONE
    }

    private fun closeOverlay() {
        stopSelf()
    }

    private fun updateOverlayVisibility() {
        val shouldShow = sharedState.isAgentRunning() && !sharedState.isEmergencyStop()
        modMenu?.visibility = if (shouldShow) View.VISIBLE else View.GONE
    }

    override fun onDestroy() {
        super.onDestroy()
        overlayView?.let {
            windowManager.removeView(it)
        }
        overlayView = null
        modMenu = null
    }
}
