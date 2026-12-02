package com.rioagent.app;

import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.MotionEvent;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.widget.Toast;

import android.app.Activity;

public class MainActivity extends Activity {
    private static final String PREFS = "rioagent_farming_v27";
    private static final String[] CROPS = {"القمح", "الأفوكادو", "البطاطا"};
    private static final String[][] FIELDS = {{"حقل القمح 1", "حقل القمح 2"}, {"حقل الأفوكادو 1", "حقل الأفوكادو 2"}, {"حقل البطاطا 1", "حقل البطاطا 2"}};
    private static final String[] STEPS = {
        "التوجه إلى NPC المزرعة وبدء الدوام", "اختيار نشاط زراعة النباتات",
        "اختيار الحقل المخصص للمحصول", "أخذ البذور من المخزون المحلي للحقل",
        "زراعة 5 نقاط من أصل 60 نقطة في الحقل", "ري النباتات بالريّ المعبأ مسبقاً", "تسميد النباتات",
        "انتظار النضج والتحقق من حالة كل نبتة", "حصاد النباتات المكتملة فقط",
        "تسليم المحصول إلى مخزن الحقل المحلي", "التحقق من اكتمال الدورة وتسجيل الأجر في معلومات العمل"
    };

    private SharedPreferences prefs;
    private LinearLayout stepList;
    private TextView status, progressText, cropSummary, captureStatus;
    private Spinner cropSpinner, fieldSpinner;
    private Button startButton, stopButton, resetButton, autoButton;
    private ImageView preview;
    private boolean captureRegistered = false;
    private int completed = 0;
    private int calibrationStep = -1;
    private float calibrationJoyX, calibrationJoyY, calibrationRadius, calibrationInteractX, calibrationInteractY, calibrationPlayerX, calibrationPlayerY;
    private Bitmap latestPreview;

    private final BroadcastReceiver captureReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (FarmAutomationService.ACTION_STATUS.equals(intent.getAction())) {
                String message = intent.getStringExtra(FarmAutomationService.EXTRA_MESSAGE);
                if (message != null && status != null) status.setText(message);
                return;
            }
            if (!CaptureService.ACTION_STATUS.equals(intent.getAction())) return;
            String state = intent.getStringExtra(CaptureService.EXTRA_STATUS);
            if (state == null) return;
            if ("FRAME_ANALYZED".equals(state)) {
                captureStatus.setText("التقاط الشاشة يعمل — تحليل النصوص نشط");
            } else if ("FRAME_READY".equals(state)) {
                byte[] bytes = intent.getByteArrayExtra(CaptureService.EXTRA_FRAME);
                if (bytes != null && bytes.length > 0) {
                    Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                    if (bitmap != null) {
                        if (latestPreview != null && !latestPreview.isRecycled()) latestPreview.recycle();
                        latestPreview = bitmap;
                        preview.setImageBitmap(bitmap);
                        captureStatus.setText("التقاط الشاشة يعمل — آخر إطار وصل");
                    }
                }
            } else if ("ARABIC_OCR_READY".equals(state)) {
                captureStatus.setText("التقاط الشاشة نشط — محرك قراءة العربية جاهز");
            } else if ("CAPTURE_STARTED".equals(state)) {
                captureStatus.setText("جلسة التقاط الشاشة نشطة");
            } else if ("CAPTURE_STOPPED".equals(state)) {
                captureStatus.setText("التقاط الشاشة متوقف");
                preview.setImageDrawable(null);
            } else {
                captureStatus.setText(state);
            }
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        buildUi();
        restoreState();
        restoreAutomationSettings();
        renderSteps();
        updateHeader();
    }

    @Override protected void onStart() {
        super.onStart();
        IntentFilter filter = new IntentFilter(CaptureService.ACTION_STATUS);
        filter.addAction(FarmAutomationService.ACTION_STATUS);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(captureReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(captureReceiver, filter);
        }
        captureRegistered = true;
    }

    @Override protected void onStop() {
        if (captureRegistered) {
            try { unregisterReceiver(captureReceiver); } catch (Exception ignored) {}
            captureRegistered = false;
        }
        super.onStop();
    }

    private int dp(float v) {
        return (int)(v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(14), dp(16), dp(14));
        c.setBackgroundColor(Color.rgb(29, 36, 47));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = dp(12);
        c.setLayoutParams(p);
        return c;
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(18), dp(18), dp(24));
        root.setBackgroundColor(Color.rgb(13, 18, 26));
        scroll.addView(root);

        root.addView(text("RIO AGENT", 28, Color.WHITE, true));
        TextView subtitle = text("FARMING ASSISTANT  •  الإصدار 2.9.1", 12,
                Color.rgb(151, 169, 190), true);
        LinearLayout.LayoutParams subP = new LinearLayout.LayoutParams(-1, -2);
        subP.bottomMargin = dp(18);
        root.addView(subtitle, subP);

        LinearLayout statusCard = card();
        status = text("المساعد جاهز", 20, Color.rgb(99, 220, 151), true);
        statusCard.addView(status);
        statusCard.addView(text("مراقبة الشاشة وقراءة النصوص العربية؛ لا تُنفذ حركة أو تفاعلاً غير معاير.",
                13, Color.rgb(194, 204, 216), false));
        progressText = text("", 14, Color.WHITE, true);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, -2);
        pp.topMargin = dp(12);
        statusCard.addView(progressText, pp);
        root.addView(statusCard);

        LinearLayout captureCard = card();
        captureCard.addView(text("التقاط الشاشة", 17, Color.WHITE, true));
        captureStatus = text("لم تبدأ جلسة الالتقاط", 13,
                Color.rgb(180, 194, 210), false);
        LinearLayout.LayoutParams cst = new LinearLayout.LayoutParams(-1, -2);
        cst.topMargin = dp(5);
        captureCard.addView(captureStatus, cst);
        preview = new ImageView(this);
        preview.setBackgroundColor(Color.rgb(8, 12, 18));
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-1, dp(190));
        ip.topMargin = dp(10);
        captureCard.addView(preview, ip);
        LinearLayout captureButtons = new LinearLayout(this);
        startButton = new Button(this);
        startButton.setText("بدء مراقبة المزرعة");
        stopButton = new Button(this);
        stopButton.setText("إيقاف المراقبة");
        LinearLayout.LayoutParams sbp = new LinearLayout.LayoutParams(0, dp(52), 1);
        sbp.rightMargin = dp(5);
        captureButtons.addView(startButton, sbp);
        LinearLayout.LayoutParams ebp = new LinearLayout.LayoutParams(0, dp(52), 1);
        ebp.leftMargin = dp(5);
        captureButtons.addView(stopButton, ebp);
        captureCard.addView(captureButtons);
        Button calibrate = new Button(this);
        calibrate.setText("معايرة عصا الحركة وزر التفاعل من صورة اللعبة");
        captureCard.addView(calibrate, new LinearLayout.LayoutParams(-1, dp(50)));
        calibrate.setOnClickListener(v -> beginCalibration());
        Button quick = new Button(this);
        quick.setText("معايرة سريعة (إعدادات Rio Rise الافتراضية)");
        captureCard.addView(quick, new LinearLayout.LayoutParams(-1, dp(50)));
        quick.setOnClickListener(v -> quickCalibrate());
        autoButton = new Button(this);
        autoButton.setText("تفعيل التنفيذ الآلي بعد المعايرة");
        captureCard.addView(autoButton, new LinearLayout.LayoutParams(-1, dp(50)));
        autoButton.setOnClickListener(v -> toggleAutomation());
        preview.setOnTouchListener((v, event) -> {
            if (calibrationStep < 0 || event.getAction() != MotionEvent.ACTION_UP) return calibrationStep >= 0;
            float[] point = mapPreviewTouch(event.getX(), event.getY());
            if (point == null) {
                Toast.makeText(this, "المس داخل صورة اللعبة نفسها", Toast.LENGTH_SHORT).show();
                return true;
            }
            acceptCalibrationPoint(point[0], point[1]);
            return true;
        });
        root.addView(captureCard);

        LinearLayout selection = card();
        selection.addView(text("إعداد المهمة الزراعية", 17, Color.WHITE, true));
        selection.addView(text("المحصول", 13, Color.rgb(180, 194, 210), true));
        cropSpinner = new Spinner(this);
        cropSpinner.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, CROPS));
        selection.addView(cropSpinner);
        TextView fieldLabel = text("الحقل", 13, Color.rgb(180, 194, 210), true);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(-1, -2);
        flp.topMargin = dp(10);
        selection.addView(fieldLabel, flp);
        fieldSpinner = new Spinner(this);
        updateFieldChoices(0);
        selection.addView(fieldSpinner);
        cropSummary = text("", 12, Color.rgb(151, 169, 190), false);
        LinearLayout.LayoutParams csp = new LinearLayout.LayoutParams(-1, -2);
        csp.topMargin = dp(8);
        selection.addView(cropSummary, csp);
        root.addView(selection);

        LinearLayout stepsCard = card();
        stepsCard.addView(text("خطوات الزراعة", 18, Color.WHITE, true));
        TextView hint = text("هذه قائمة متابعة يدوية. خدمة المراقبة تقرأ النصوص، لكنها لا تعتبر الخطوة مكتملة إلا بعد ظهور تأكيد من اللعبة.", 12,
                Color.rgb(151, 169, 190), false);
        stepsCard.addView(hint);
        stepList = new LinearLayout(this);
        stepList.setOrientation(LinearLayout.VERTICAL);
        stepsCard.addView(stepList);
        root.addView(stepsCard);

        resetButton = new Button(this);
        resetButton.setText("تصفير تقدم المهمة");
        root.addView(resetButton, new LinearLayout.LayoutParams(-1, dp(52)));

        TextView footer = text("التوجيه المرئي يستخدم العلامة الحمراء بعد معايرة مركز الشخصية والعصا. يجب تفعيل التنفيذ الآلي يدوياً بعد المعايرة؛ وإذا اختفت العلامة أو ظهرت خلف الشخصية تتوقف الحركة. تصنيف نوع المحصول وحالة كل نبتة ما زال يحتاج تحققاً داخل اللعبة.", 
                11, Color.rgb(135, 150, 168), false);
        footer.setPadding(dp(4), dp(12), dp(4), dp(8));
        root.addView(footer);

        cropSpinner.setOnItemSelectedListener(new SimpleSelection(() -> { updateFieldChoices(cropSpinner.getSelectedItemPosition()); saveSelections(); }));
        fieldSpinner.setOnItemSelectedListener(new SimpleSelection(this::saveSelections));

        startButton.setOnClickListener(v -> {
            try {
                if (!GameControlService.isReady()) {
                    Toast.makeText(this, "فعّل خدمة إمكانية الوصول لـ RIOAgent أولاً", Toast.LENGTH_LONG).show();
                    return;
                }
                Intent i = new Intent(this, CapturePermissionActivity.class);
                i.putExtra("auto_start", true);
                i.putExtra(FarmAutomationService.EXTRA_CROP, cropSpinner.getSelectedItemPosition());
                i.putExtra(FarmAutomationService.EXTRA_FIELD, fieldSpinner.getSelectedItemPosition());
                startActivity(i);
            } catch (Exception e) {
                captureStatus.setText("تعذر فتح نافذة إذن التقاط الشاشة");
            }
        });
        stopButton.setOnClickListener(v -> {
            Intent i = new Intent(this, CaptureService.class);
            i.setAction(CaptureService.ACTION_STOP);
            startService(i);
            Intent farm = new Intent(this, FarmAutomationService.class);
            farm.setAction(FarmAutomationService.ACTION_STOP);
            startService(farm);
        });
        resetButton.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("تصفير تقدم الزراعة؟")
                .setMessage("سيتم إلغاء جميع علامات الإنجاز لهذه المهمة.")
                .setNegativeButton("إلغاء", null)
                .setPositiveButton("تصفير", (d, w) -> {
                    completed = 0;
                    saveState();
                    renderSteps();
                    updateHeader();
                }).show());
        setContentView(scroll);
    }

    private void beginCalibration() {
        if (latestPreview == null || latestPreview.isRecycled()) {
            Toast.makeText(this, "ابدأ التقاط الشاشة أولاً وانتظر ظهور صورة اللعبة", Toast.LENGTH_LONG).show();
            return;
        }
        calibrationStep = 0;
        new AlertDialog.Builder(this).setTitle("معايرة التحكم")
                .setMessage("ستحدد 4 نقاط من صورة اللعبة: مركز عصا الحركة، حافتها، زر التفاعل، ثم مركز شخصيتك داخل المشهد. التقط الصورة أثناء الوقوف في الحقل وبالكاميرا المعتادة؛ لا تستخدمها إذا كانت اللعبة تعرض قائمة أو نافذة مختلفة.")
                .setNegativeButton("إلغاء", (d,w) -> calibrationStep = -1)
                .setPositiveButton("ابدأ", (d,w) -> updateCalibrationPrompt()).show();
    }

    private void updateCalibrationPrompt() {
        String prompt = calibrationStep == 0 ? "المس مركز عصا الحركة في صورة اللعبة"
                : calibrationStep == 1 ? "المس حافة عصا الحركة لتحديد نصف قطرها"
                : calibrationStep == 2 ? "المس زر التفاعل الظاهر (زر العمل/التفاعل)"
                : calibrationStep == 3 ? "المس مركز شخصيتك في مشهد اللعبة"
                : "اكتملت المعايرة";
        captureStatus.setText("المعايرة: " + prompt + " — المس صورة اللعبة");
    }

    private float[] mapPreviewTouch(float x, float y) {
        if (latestPreview == null || preview.getWidth() <= 0 || preview.getHeight() <= 0) return null;
        float scale = Math.min(preview.getWidth() / (float) latestPreview.getWidth(),
                preview.getHeight() / (float) latestPreview.getHeight());
        float shownW = latestPreview.getWidth() * scale, shownH = latestPreview.getHeight() * scale;
        float left = (preview.getWidth() - shownW) / 2f, top = (preview.getHeight() - shownH) / 2f;
        if (x < left || x > left + shownW || y < top || y > top + shownH) return null;
        return new float[]{((x-left)/shownW), ((y-top)/shownH)};
    }

    private void acceptCalibrationPoint(float x, float y) {
        if (calibrationStep == 0) {
            calibrationJoyX=x; calibrationJoyY=y; calibrationStep=1;
        } else if (calibrationStep == 1) {
            float dx=(x-calibrationJoyX)*getResources().getDisplayMetrics().widthPixels;
            float dy=(y-calibrationJoyY)*getResources().getDisplayMetrics().heightPixels;
            calibrationRadius=(float)Math.sqrt(dx*dx+dy*dy)
                    / Math.max(1f,getResources().getDisplayMetrics().widthPixels);
            if (calibrationRadius < .005f || calibrationRadius > .12f) {
                calibrationStep=1;
                Toast.makeText(this, "المس حافة العصا على مسافة واضحة من مركزها", Toast.LENGTH_LONG).show();
                updateCalibrationPrompt(); return;
            }
            calibrationStep=2;
        } else if (calibrationStep == 2) {
            calibrationInteractX=x; calibrationInteractY=y; calibrationStep=3;
        } else if (calibrationStep == 3) {
            calibrationPlayerX=x; calibrationPlayerY=y;
            int w=getResources().getDisplayMetrics().widthPixels, h=getResources().getDisplayMetrics().heightPixels;
            FarmControlCalibration calibration=FarmControlCalibration.create(calibrationJoyX,calibrationJoyY,
                    calibrationRadius,calibrationInteractX,calibrationInteractY,calibrationPlayerX,calibrationPlayerY,w,h);
            if (calibration == null || !calibration.save(this)) {
                calibrationStep=-1;
                Toast.makeText(this, "فشلت المعايرة؛ تحقق من نقاط العصا والشخصية ثم أعد المحاولة", Toast.LENGTH_LONG).show();
                return;
            }
            calibration.apply();
            AgentConfig.autoEnabled=false;
            getSharedPreferences("rio_auto_mode",MODE_PRIVATE).edit().putBoolean("enabled",false).apply();
            calibrationStep=-1;
            updateAutomationButton();
            captureStatus.setText("اكتملت معايرة العصا والتفاعل وموضع الشخصية. التنفيذ الآلي ما زال متوقفاً حتى تفعيله صراحةً.");
            Toast.makeText(this, "حُفظت المعايرة بنجاح", Toast.LENGTH_LONG).show();
            return;
        }
        updateCalibrationPrompt();
    }


    private void quickCalibrate() {
        int w=getResources().getDisplayMetrics().widthPixels, h=getResources().getDisplayMetrics().heightPixels;
        FarmControlCalibration c=FarmControlCalibration.defaultProfile(w,h);
        if(c==null||!c.save(this)) {
            Toast.makeText(this,"المعايرة السريعة تتطلب الوضع الأفقي؛ استخدم المعايرة اليدوية",Toast.LENGTH_LONG).show();
            return;
        }
        c.apply();
        AgentConfig.autoEnabled=false;
        getSharedPreferences("rio_auto_mode",MODE_PRIVATE).edit().putBoolean("enabled",false).apply();
        updateAutomationButton();
        Toast.makeText(this,"طُبقت المعايرة الافتراضية. فعّل التنفيذ الآلي وراقب أول دورة؛ إن انحرفت الشخصية استخدم المعايرة اليدوية.",Toast.LENGTH_LONG).show();
    }

    private void restoreAutomationSettings() {
        int w=getResources().getDisplayMetrics().widthPixels, h=getResources().getDisplayMetrics().heightPixels;
        FarmControlCalibration c=FarmControlCalibration.load(this,w,h);
        if(c!=null) c.apply(); else { AgentConfig.controlsCalibrated=false; AgentConfig.navigationCalibrated=false; AgentConfig.autoEnabled=false; }
        boolean enabled=getSharedPreferences("rio_auto_mode",MODE_PRIVATE).getBoolean("enabled",false);
        AgentConfig.autoEnabled=enabled && AgentConfig.controlsCalibrated && AgentConfig.navigationCalibrated;
        updateAutomationButton();
    }

    private void toggleAutomation() {
        int w=getResources().getDisplayMetrics().widthPixels, h=getResources().getDisplayMetrics().heightPixels;
        FarmControlCalibration c=FarmControlCalibration.load(this,w,h);
        if(c==null) {
            AgentConfig.autoEnabled=false;
            Toast.makeText(this,"أكمل معايرة العصا وزر التفاعل وموضع الشخصية أولاً",Toast.LENGTH_LONG).show();
            updateAutomationButton(); return;
        }
        c.apply();
        AgentConfig.autoEnabled=!AgentConfig.autoEnabled;
        getSharedPreferences("rio_auto_mode",MODE_PRIVATE).edit().putBoolean("enabled",AgentConfig.autoEnabled).apply();
        updateAutomationButton();
        Toast.makeText(this,AgentConfig.autoEnabled?"تم تفعيل التوجيه المرئي المشروط بظهور العلامة الحمراء":"تم إيقاف التنفيذ الآلي",Toast.LENGTH_LONG).show();
    }

    private void updateAutomationButton() {
        if(autoButton!=null) autoButton.setText(AgentConfig.autoEnabled?"إيقاف التنفيذ الآلي":"تفعيل التنفيذ الآلي بعد المعايرة");
    }

    private void restoreState() {
        completed = Math.max(0, Math.min(STEPS.length, prefs.getInt("completed", 0)));
        cropSpinner.setSelection(Math.max(0, Math.min(2, prefs.getInt("crop", 0))));
        updateFieldChoices(cropSpinner.getSelectedItemPosition());
        fieldSpinner.setSelection(Math.max(0, Math.min(1, prefs.getInt("field", 0))));
    }

    private void renderSteps() {
        stepList.removeAllViews();
        for (int i = 0; i < STEPS.length; i++) {
            final int index = i;
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(8), 0, dp(8));
            TextView check = text(i < completed ? "✓" : "○", 20,
                    i < completed ? Color.rgb(99, 220, 151) : Color.rgb(140, 155, 174), true);
            check.setGravity(Gravity.CENTER);
            row.addView(check, new LinearLayout.LayoutParams(dp(34), -2));
            TextView label = text((i + 1) + ". " + STEPS[i], 14,
                    i < completed ? Color.rgb(130, 146, 164) : Color.WHITE, i == completed);
            row.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
            Button action = new Button(this);
            action.setText(i < completed ? "تراجع" : "تم");
            action.setTextSize(11);
            action.setMinWidth(dp(54));
            action.setOnClickListener(v -> {
                if (index < completed) completed = index;
                else if (index == completed) completed++;
                else {
                    Toast.makeText(this, "أكمل الخطوات بالترتيب أولاً", Toast.LENGTH_SHORT).show();
                    return;
                }
                saveState();
                renderSteps();
                updateHeader();
            });
            row.addView(action);
            stepList.addView(row);
            if (i != STEPS.length - 1) {
                View divider = new View(this);
                divider.setBackgroundColor(Color.rgb(48, 58, 72));
                stepList.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));
            }
        }
    }

    private void updateHeader() {
        progressText.setText("الإنجاز: " + completed + " / " + STEPS.length
                + " خطوة  (" + (completed * 100 / STEPS.length) + "%)");
        cropSummary.setText("المحدد: " + CROPS[cropSpinner.getSelectedItemPosition()]
                + " — " + FIELDS[cropSpinner.getSelectedItemPosition()][fieldSpinner.getSelectedItemPosition()]
                + " • 5 نقاط زراعة من أصل 60 نقطة في الحقل");
    }

    private void updateFieldChoices(int cropIndex) {
        if (fieldSpinner == null) return;
        int selected = Math.max(0, Math.min(1, fieldSpinner.getSelectedItemPosition()));
        fieldSpinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, FIELDS[Math.max(0, Math.min(2, cropIndex))]));
        fieldSpinner.setSelection(selected);
    }

    private void saveSelections() {
        if (prefs == null || cropSpinner == null || fieldSpinner == null) return;
        prefs.edit().putInt("crop", cropSpinner.getSelectedItemPosition())
                .putInt("field", fieldSpinner.getSelectedItemPosition()).apply();
        if (cropSummary != null) updateHeader();
    }

    @Override protected void onDestroy() {
        if (latestPreview != null && !latestPreview.isRecycled()) latestPreview.recycle();
        latestPreview = null;
        super.onDestroy();
    }

    private void saveState() {
        prefs.edit().putInt("completed", completed)
                .putInt("crop", cropSpinner.getSelectedItemPosition())
                .putInt("field", fieldSpinner.getSelectedItemPosition()).apply();
    }

    private static class SimpleSelection implements android.widget.AdapterView.OnItemSelectedListener {
        private final Runnable action;
        SimpleSelection(Runnable action) { this.action = action; }
        @Override public void onItemSelected(android.widget.AdapterView<?> p, View v, int pos, long id) { action.run(); }
        @Override public void onNothingSelected(android.widget.AdapterView<?> p) {}
    }
}
