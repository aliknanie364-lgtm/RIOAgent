package com.rioagent.app

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class PermissionManager(private val activity: Activity) {

    private val REQUIRED_PERMISSIONS = arrayOf(
        Manifest.permission.SYSTEM_ALERT_WINDOW,
        Manifest.permission.FOREGROUND_SERVICE_MEDIA_PROJECTION,
        Manifest.permission.POST_NOTIFICATIONS,
        Manifest.permission.WAKE_LOCK
    )

    private val REQUEST_CODE_PERMISSIONS = 1001
    private val REQUEST_CODE_OVERLAY = 1002
    private val REQUEST_CODE_MEDIA_PROJECTION = 1003

    fun checkAndRequest(): Boolean {
        val missing = REQUIRED_PERMISSIONS.filter { p ->
            ContextCompat.checkSelfPermission(activity, p) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            ActivityCompat.requestPermissions(activity, missing.toTypedArray(), REQUEST_CODE_PERMISSIONS)
            return false
        }
        return true
    }

    fun ensureOverlayPermission(): Boolean {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            if (!android.provider.Settings.canDrawOverlays(activity)) {
                val intent = Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    android.net.Uri.parse("package:${activity.packageName}"))
                activity.startActivityForResult(intent, REQUEST_CODE_OVERLAY)
                return false
            }
        }
        return true
    }

    fun onResult(requestCode: Int, resultCode: Int, data: Intent?): Boolean {
        return when (requestCode) {
            REQUEST_CODE_OVERLAY -> {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                    android.provider.Settings.canDrawOverlays(activity)
                } else true
            }
            else -> false
        }
    }
}
