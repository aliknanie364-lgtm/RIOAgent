package com.rioagent.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Bundle;

public class CapturePermissionActivity extends Activity {
    private static final int REQUEST_CAPTURE = 2801;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        MediaProjectionManager manager =
                (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
        if (manager == null) {
            finish();
            return;
        }
        try {
            startActivityForResult(manager.createScreenCaptureIntent(), REQUEST_CAPTURE);
        } catch (Exception e) {
            finish();
        }
    }

    @Override @Deprecated
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_CAPTURE && resultCode == RESULT_OK && data != null) {
            Intent service = new Intent(this, CaptureService.class);
            service.setAction(CaptureService.ACTION_START);
            service.putExtra(CaptureService.EXTRA_RESULT_CODE, resultCode);
            service.putExtra(CaptureService.EXTRA_RESULT_DATA, data);
            // Start capture first so the automation service never begins its state
            // machine before the projection session has been requested.
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(service);
            else startService(service);
            if (getIntent().getBooleanExtra("auto_start", false)) {
                Intent auto = new Intent(this, FarmAutomationService.class);
                auto.setAction(FarmAutomationService.ACTION_START);
                auto.putExtra(FarmAutomationService.EXTRA_CROP, getIntent().getIntExtra(FarmAutomationService.EXTRA_CROP, 0));
                auto.putExtra(FarmAutomationService.EXTRA_FIELD, getIntent().getIntExtra(FarmAutomationService.EXTRA_FIELD, 0));
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(auto); else startService(auto);
            }
        }
        finish();
    }
}
