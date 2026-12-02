package com.rioagent.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.IBinder;

import androidx.core.app.NotificationCompat;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Locale;

/**
 * OCR-guided farm workflow. A tap is never treated as a completed game action:
 * the next screen state must be observed in two consecutive OCR frames first.
 * Unknown screens and unrecognized plant states fail closed.
 */
public final class FarmAutomationService extends Service {
    public static final String ACTION_START = "com.rioagent.app.action.FARM_START";
    public static final String ACTION_STOP = "com.rioagent.app.action.FARM_STOP";
    public static final String EXTRA_CROP = "crop_index";
    public static final String EXTRA_FIELD = "field_index";
    public static final String ACTION_STATUS = "com.rioagent.app.action.FARM_STATUS";
    public static final String EXTRA_MESSAGE = "farm_status_message";
    private static final String CHANNEL = "rio_farm_auto";
    private static final int NOTIFICATION_ID = 2810;
    private static final long TAP_COOLDOWN_MS = 2200L;
    private static final long MENU_CONFIRM_TIMEOUT_MS = 45000L;
    private static final long MATURITY_TIMEOUT_MS = 30L * 60L * 1000L;
    private static final String PROGRESS_PREFS = "rio_farm_progress_293";
    private static final long PROGRESS_MAX_AGE_MS = 24L * 60L * 60L * 1000L;
    private long lastNavigationAt;
    private boolean navigationActive;
    private boolean navigationAtTarget;

    private enum Stage {
        WAIT_SHIFT, WAIT_ACTIVITY, WAIT_CROP, WAIT_FIELD, WAIT_LOCAL_INVENTORY, WAIT_SEEDS,
        WAIT_PLANT, WAIT_WATER, WAIT_FERTILIZER, WAIT_MATURITY, WAIT_HARVEST,
        WAIT_DELIVERY, WAIT_PAYMENT, PAUSED
    }

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (intent == null) return;
            if (OverlayService.ACTION_EMERGENCY_STOP.equals(intent.getAction())
                    || (CaptureService.ACTION_STATUS.equals(intent.getAction())
                    && "CAPTURE_STOPPED".equals(intent.getStringExtra(CaptureService.EXTRA_STATUS)))) {
                stage=Stage.PAUSED;
                persistProgress();
                stopSelf();
                return;
            }
            if (!CaptureService.ACTION_STATUS.equals(intent.getAction())
                    || !"FRAME_ANALYZED".equals(intent.getStringExtra(CaptureService.EXTRA_STATUS))) return;
            ArrayList<String> texts = intent.getStringArrayListExtra(CaptureService.EXTRA_OCR_TEXTS);
            int[] bounds = intent.getIntArrayExtra(CaptureService.EXTRA_OCR_BOUNDS);
            int[] confidence = intent.getIntArrayExtra(CaptureService.EXTRA_OCR_CONFIDENCE);
            int[] marker = intent.getIntArrayExtra(CaptureService.EXTRA_FARM_MARKER);
            int[] plants = intent.getIntArrayExtra(CaptureService.EXTRA_PLANT_CANDIDATES);
            int[] controls = intent.getIntArrayExtra(CaptureService.EXTRA_CONTROL_CANDIDATE);
            float markerConfidence = intent.getFloatExtra(CaptureService.EXTRA_FARM_MARKER_CONFIDENCE, 0f);
            if (texts != null && bounds != null && confidence != null) analyze(texts, bounds, confidence, marker, markerConfidence, plants, controls);
        }
    };

    private Stage stage = Stage.WAIT_SHIFT;
    private Stage pendingStage;
    private Stage pendingFromStage;
    private int harvestedPlots;
    private int pendingFrames;
    private int maturityFrames;
    private int paymentFrames;
    private int cropIndex, fieldIndex;
    private long lastTapAt, pendingSince;
    private String status = "بانتظار ظهور واجهة المزرعة";
    private boolean receiverRegistered;
    private final PlantTrackManager plantTracks = new PlantTrackManager();
    private final FarmPlotMap plotMap = new FarmPlotMap();
    private final FarmMarkerTracker markerTracker = new FarmMarkerTracker();
    private final FarmWatchdog watchdog = new FarmWatchdog();

    @Override public void onCreate() {
        super.onCreate();
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(CHANNEL, "RIOAgent Auto Farm", NotificationManager.IMPORTANCE_LOW);
            getSystemService(NotificationManager.class).createNotificationChannel(channel);
        }
        IntentFilter filter = new IntentFilter(CaptureService.ACTION_STATUS);
        filter.addAction(OverlayService.ACTION_EMERGENCY_STOP);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(receiver, filter);
        receiverRegistered = true;
        android.util.DisplayMetrics dm=getResources().getDisplayMetrics();
        FarmControlCalibration calibration=FarmControlCalibration.load(this,dm.widthPixels,dm.heightPixels);
        if(calibration!=null) calibration.apply();
        else { AgentConfig.controlsCalibrated=false; AgentConfig.navigationCalibrated=false; AgentConfig.autoEnabled=false; }
        AgentConfig.autoEnabled = AgentConfig.autoEnabled && getSharedPreferences("rio_auto_mode", MODE_PRIVATE).getBoolean("enabled", false) && AgentConfig.navigationCalibrated;
        restoreProgress();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (intent != null && ACTION_START.equals(intent.getAction())) {
            cropIndex = Math.max(0, Math.min(2, intent.getIntExtra(EXTRA_CROP, 0)));
            fieldIndex = Math.max(0, Math.min(1, intent.getIntExtra(EXTRA_FIELD, 0)));
            stage = Stage.WAIT_SHIFT;
            pendingStage = null;
            pendingFromStage = null;
            harvestedPlots = 0;
            pendingFrames = maturityFrames = paymentFrames = 0;
            plantTracks.reset();
            plotMap.clear();
            markerTracker.reset();
            navigationAtTarget=false;
            navigationActive=false;
            lastTapAt = pendingSince = 0;
            watchdog.reset(System.currentTimeMillis());
            status = "بدأت مراقبة المزرعة؛ لن تُقبل الخطوة إلا بعد ظهور حالة الشاشة التالية";
            persistProgress();
            startForeground(NOTIFICATION_ID, notification(status));
            publishStatus(status);
        }
        return START_NOT_STICKY;
    }

    /** Persist the workflow so a service/process restart does not silently restart the crop cycle. */
    private void persistProgress() {
        try {
            getSharedPreferences(PROGRESS_PREFS, MODE_PRIVATE).edit()
                    .putInt("version", 2)
                    .putInt("stage", stage.ordinal())
                    .putInt("crop", cropIndex)
                    .putInt("field", fieldIndex)
                    .putInt("harvested", harvestedPlots)
                    .putBoolean("pending", pendingStage != null)
                    .putLong("saved_at", System.currentTimeMillis())
                    .commit();
        } catch (Throwable ignored) { }
    }

    private void restoreProgress() {
        try {
            android.content.SharedPreferences p=getSharedPreferences(PROGRESS_PREFS, MODE_PRIVATE);
            if(p.getInt("version",0)!=2) return;
            long age=System.currentTimeMillis()-p.getLong("saved_at",0L);
            int savedStage=p.getInt("stage",Stage.WAIT_SHIFT.ordinal());
            if(age<0L || age>PROGRESS_MAX_AGE_MS || savedStage<0 || savedStage>=Stage.values().length) return;
            cropIndex=Math.max(0,Math.min(2,p.getInt("crop",0)));
            fieldIndex=Math.max(0,Math.min(1,p.getInt("field",0)));
            harvestedPlots=Math.max(0,Math.min(FarmPlotMap.PLOT_COUNT,p.getInt("harvested",0)));
            // An interrupted gesture has an ambiguous outcome. Never replay it automatically.
            stage=p.getBoolean("pending",false)?Stage.PAUSED:Stage.values()[savedStage];
            pendingStage=null; pendingFromStage=null; pendingFrames=0;
            if(stage==Stage.PAUSED) status="استؤنفت الخدمة بعد انقطاع أثناء إجراء؛ أوقفت التنفيذ لتجنب تكرار اللمسة";
            else status="استؤنفت دورة المزرعة من المرحلة المحفوظة: "+stageLabel(stage);
        } catch(Throwable ignored) { stage=Stage.PAUSED; }
    }

    private Notification notification(String message) {
        return new NotificationCompat.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_menu_manage)
                .setContentTitle("RIOAgent — مراقبة المزرعة")
                .setContentText(message)
                .setOngoing(true).build();
    }

    private void analyze(ArrayList<String> lines, int[] bounds, int[] confidence,
                          int[] markerBounds, float markerConfidence, int[] plantCandidates, int[] controlCandidate) {
        if (stage == Stage.PAUSED || !GameControlService.isReady()) { GameControlService.stopContinuous(); navigationActive=false; return; }
        int frameW=getResources().getDisplayMetrics().widthPixels;
        int frameH=getResources().getDisplayMetrics().heightPixels;
        java.util.List<PlantTrackManager.Observation> observations = plantTracks.update(plantCandidates, frameW, frameH);
        if(controlCandidate!=null && controlCandidate.length>=4) {
            float jx=controlCandidate[0]/10000f, jy=controlCandidate[1]/10000f;
            float jr=controlCandidate[2]/10000f, jc=controlCandidate[3]/10000f;
            if(jx>=.035f&&jx<=.34f&&jy>=.48f&&jy<=.97f&&jr>=.025f&&jr<=.105f&&jc>=.52f) {
                AgentConfig.joystickX=jx; AgentConfig.joystickY=jy; AgentConfig.joystickRadius=jr;
                AgentConfig.controlsCalibrated=true;
                // Joystick detection never overrides an independently verified navigation calibration.
            }
        }
        // A single red blob is not enough to steer: require a temporally stable marker.
        FarmMarkerTracker.Result trackedMarker = markerTracker.update(markerBounds, markerConfidence, frameW, frameH);
        int[] stableMarkerBounds = trackedMarker.stable ? trackedMarker.bounds : null;
        // Keep plot slot identities updated even while the action engine is active.
        plotMap.rebuild(observations, frameW, frameH);
        if (requiresPlotNavigation(stage) && AgentConfig.autoEnabled && AgentConfig.controlsCalibrated
                && AgentConfig.navigationCalibrated && GameControlService.isGameForeground()) {
            steerTowardMarker(stableMarkerBounds, trackedMarker.stable ? trackedMarker.confidence : 0f);
        } else if (navigationActive) {
            GameControlService.stopContinuous(); navigationActive=false; navigationAtTarget=false;
        }
        if (!AgentConfig.autoEnabled || !AgentConfig.controlsCalibrated || !AgentConfig.navigationCalibrated) {
            int count = observations.size(), stable = 0, green = 0, yellow = 0, brown = 0;
            String plantEvidenceLabel = "لا توجد حالة نبات مرتبطة مكانياً بنص اللعبة";
            for (PlantTrackManager.Observation observation : observations) {
                if (observation.stable) stable++;
                if (!observation.stable) continue;
                if (observation.state == FarmVision.VisualState.GREEN_DOMINANT) green++;
                else if (observation.state == FarmVision.VisualState.YELLOWING) yellow++;
                else if (observation.state == FarmVision.VisualState.BROWN_OR_DRY) brown++;
                FarmPlantEvidence.Result evidence=FarmPlantEvidence.classify(cropIndex,
                        observation.bounds,lines,bounds,confidence,frameW,frameH,.18f);
                if(evidence.actionable) {
                    plantEvidenceLabel="دليل قريب للنبتة #"+observation.id+": المحصول "+evidence.crop
                            +"، الحالة "+evidence.state;
                    break;
                }
            }
            FarmStateClassifier.Cue cue = FarmStateClassifier.classify(lines, confidence);
            FarmActionPlanner.Action suggestedAction=FarmActionPlanner.fromCue(cue);
            boolean fiveCandidates=plotMap.isComplete();
            String plotLabel=fiveCandidates?" خمس نقاط مرشحة مرتبة بصرياً، غير مؤكدة كهوية نباتات":" لم تكتمل خريطة خمس نقاط مستقرة";
            String cueLabel;
            switch (cue) {
                case NEEDS_WATER: cueLabel = "نص اللعبة يشير إلى الري"; break;
                case NEEDS_FERTILIZER: cueLabel = "نص اللعبة يشير إلى التسميد"; break;
                case READY_TO_HARVEST: cueLabel = "نص اللعبة يشير إلى جاهزية الحصاد"; break;
                case PLANTING: cueLabel = "نص اللعبة يشير إلى الزراعة"; break;
                case DELIVER_HARVEST: cueLabel = "نص اللعبة يشير إلى تسليم المحصول"; break;
                case SHIFT_OR_JOB: cueLabel = "نص اللعبة يشير إلى بدء الدوام"; break;
                default: cueLabel = "لا يوجد توجيه زراعي نصي واضح";
            }
            String visual = count == 0 ? "لم تُكتشف مناطق نباتية مرشحة"
                    : "مرشحات مرئية " + count + "، مستقرة زمنياً " + stable
                    + " (خضراء " + green + "، صفراء " + yellow + "، بنية " + brown + ")";
            setStatus(visual + plotLabel + "؛ " + cueLabel + "؛ " + plantEvidenceLabel
                    + "؛ الإجراء المقترح: " + suggestedAction
                    + (AgentConfig.controlsCalibrated?"؛ تم اكتشاف عصا الحركة تلقائياً":"؛ لم تُكتشف عصا الحركة بثقة")
                    + ". أدلة OCR المحلية للعرض فقط ولا تسمح وحدها بلمس آلي. ما زال اكتشاف اللاعب واتجاه العالم مطلوباً قبل الملاحة.");
            return;
        }
        if (!GameControlService.isGameForeground()) {
            setStatus("اللعبة ليست في المقدمة — أوقفت أي إجراء حتى تعود إليها");
            return;
        }

        long now = System.currentTimeMillis();
        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        boolean rioOverlayVisible = containsAny(lines,
                "تصفير تقدم المهمة", "خطوات الزراعة", "مساعد الزراعة",
                "يلتقط التطبيق الشاشة بعد موافقتك", "لا توجد حتى الآن قراءة تلقائية للمحاصيل");

        if (watchdog.onIdle(stage == Stage.WAIT_MATURITY || pendingStage == Stage.WAIT_MATURITY, now) == FarmWatchdog.Verdict.PAUSE) {
            GameControlService.stopContinuous(); navigationActive = false;
            stage = Stage.PAUSED;
            setStatus("لا تقدم مؤكد منذ فترة طويلة؛ أوقفت الأتمتة بأمان. تحقق من اللعبة ثم ابدأ من جديد.");
            return;
        }
        // Do not advance just because Android accepted a gesture. Confirm the next
        // expected game prompt in two independent OCR frames.
        if (pendingStage != null) {
            if (expectedStateVisible(pendingStage, lines, bounds, confidence, rioOverlayVisible)) {
                pendingFrames++;
                if (pendingFrames >= 2) {
                    stage = pendingStage;
                    watchdog.onProgress(System.currentTimeMillis());
                    if (pendingFromStage == Stage.WAIT_HARVEST) {
                        harvestedPlots = Math.min(FarmPlotMap.PLOT_COUNT, harvestedPlots + 1);
                    }
                    pendingStage = null;
                    pendingFromStage = null;
                    pendingFrames = 0;
                    maturityFrames = paymentFrames = 0;
                    if (stage == Stage.WAIT_DELIVERY) {
                        setStatus("اكتمل حصاد النقاط الخمس؛ أنتقل الآن إلى تسليم المحصول للمخزن المحلي");
                    } else if (stage == Stage.WAIT_PLANT && harvestedPlots > 0) {
                        setStatus("تم تأكيد حصاد النقطة " + harvestedPlots + " من 5؛ أنتقل إلى نقطة الزراعة التالية");
                    } else {
                        setStatus("تم التحقق من انتقال اللعبة. المرحلة التالية: " + stageLabel(stage));
                    }
                }
                return;
            }
            pendingFrames = 0;
            long timeout = pendingStage == Stage.WAIT_MATURITY ? MATURITY_TIMEOUT_MS : MENU_CONFIRM_TIMEOUT_MS;
            if (now - pendingSince > timeout) {
                Stage retryStage = pendingFromStage != null ? pendingFromStage : stage;
                pendingStage = null;
                pendingFromStage = null;
                if (watchdog.onConfirmTimeout() == FarmWatchdog.Verdict.RETRY) {
                    // The tap outcome is unconfirmed: re-observe the same stage and try again.
                    stage = retryStage;
                    lastTapAt = now;
                    setStatus("لم تظهر شاشة التأكيد؛ إعادة المحاولة " + watchdog.retries() + "/" + FarmWatchdog.MAX_RETRIES + " للمرحلة: " + stageLabel(stage));
                } else {
                    stage = Stage.PAUSED;
                    setStatus("تعذر تأكيد الخطوة بعد " + FarmWatchdog.MAX_RETRIES + " محاولات؛ أوقفت الأتمتة بأمان. تحقق من اللعبة ثم ابدأ من جديد.");
                }
            }
            return;
        }

        if (stage == Stage.WAIT_MATURITY) {
            if (containsAnyGameText(lines, bounds, confidence, rioOverlayVisible,
                    "جاهز للحصاد", "ناضج", "اكتمل النمو", "اكتمال النمو", "ready to harvest", "fully grown", "mature")) {
                maturityFrames++;
                if (maturityFrames >= 2) {
                    stage = Stage.WAIT_HARVEST;
                    watchdog.onProgress(now);
                    maturityFrames = 0;
                    setStatus("تم رصد علامة نضج في إطارين؛ بانتظار زر الحصاد");
                }
            } else maturityFrames = 0;
            return;
        }

        if (stage == Stage.WAIT_PAYMENT) {
            if (containsAnyGameText(lines, bounds, confidence, rioOverlayVisible,
                    "تم استلام الأجر", "تم دفع الأجر", "تمت إضافة الأجر", "حصلت على الأجر",
                    "salary received", "payment received", "you earned")) {
                paymentFrames++;
                if (paymentFrames >= 2) {
                    if (FarmCyclePlanner.restartAtSamePlotsAfterPayment(true)) {
                        stage = Stage.WAIT_PLANT;
                        harvestedPlots = 0;
                    }
                    paymentFrames = 0;
                    watchdog.onProgress(now);
                    setStatus("تم التحقق من الأجر؛ تبدأ دورة النقاط الخمس التالية في المواقع نفسها دون إعادة اختيار الحقل");
                }
            } else paymentFrames = 0;
            return;
        }

        if (requiresPlotNavigation(stage) && !navigationAtTarget) {
            setStatus("أتحقق من ثبات علامة الطريق الحمراء عبر عدة إطارات قبل الحركة أو التفاعل: " + stageLabel(stage));
            return;
        }
        if (now - lastTapAt < TAP_COOLDOWN_MS) return;
        int count = Math.min(lines.size(), bounds.length / 4);
        for (int i = 0; i < count; i++) {
            if (i >= confidence.length || confidence[i] < 82) continue;
            String normalized = normalize(lines.get(i));
            if (normalized.length() < 3 || !matchesAction(stage, normalized)) continue;
            int left = bounds[i * 4], top = bounds[i * 4 + 1];
            int right = bounds[i * 4 + 2], bottom = bounds[i * 4 + 3];
            if (right <= left || bottom <= top) continue;
            float x = (left + right) / 2f;
            float y = (top + bottom) / 2f;
            // Never click the RIOAgent floating panel or OCR lines in its area.
            if (rioOverlayVisible && x < screenWidth * 0.42f) continue;
            if (x < 2 || x > screenWidth - 2 || y < 2 || y > getResources().getDisplayMetrics().heightPixels - 2) continue;
            if (GameControlService.tap(x, y, 90)) {
                if (requiresPlotNavigation(stage)) navigationAtTarget=false;
                lastTapAt = now;
                pendingFromStage = stage;
                pendingStage = nextStage(stage);
                pendingSince = now;
                pendingFrames = 0;
                setStatus("أُرسلت لمسة واحدة لزر ظاهر: " + stageLabel(stage) + " — أنتظر تأكيد اللعبة");
                return;
            }
        }
    }


    /** Visual-servo navigation toward the game's red route marker. It stops on loss or arrival. */
    private void steerTowardMarker(int[] markerBounds, float confidence) {
        long now=System.currentTimeMillis();
        if(now-lastNavigationAt<650L) return;
        lastNavigationAt=now;
        int w=getResources().getDisplayMetrics().widthPixels, h=getResources().getDisplayMetrics().heightPixels;
        FarmVisualServo.Command command=FarmVisualServo.compute(markerBounds,confidence,w,h,
                AgentConfig.playerAnchorX,AgentConfig.playerAnchorY);
        if(!command.valid || command.arrived || command.markerBehind) {
            if(navigationActive) GameControlService.stopContinuous();
            navigationActive=false;
            navigationAtTarget=command.arrived;
            watchdog.onNavigation(false,now);
            if(command.arrived) setStatus("وصلت الشخصية إلى نطاق علامة المهمة؛ أتحقق الآن من زر التفاعل الظاهر");
            else if(command.markerBehind) setStatus("العلامة الحمراء خلف/أسفل موضع الشخصية؛ أوقفت الحركة لتجنب انعطاف خاطئ");
            return;
        }
        FarmWatchdog.Verdict navVerdict=watchdog.onNavigation(true,now);
        if(navVerdict!=FarmWatchdog.Verdict.OK) {
            GameControlService.stopContinuous(); navigationActive=false;
            if(navVerdict==FarmWatchdog.Verdict.PAUSE) { stage=Stage.PAUSED; setStatus("لم تصل الشخصية إلى العلامة خلال المهلة؛ أوقفت الأتمتة بأمان."); }
            else setStatus("تأخر الوصول إلى العلامة؛ إعادة المحاولة " + watchdog.retries() + "/" + FarmWatchdog.MAX_RETRIES);
            return;
        }
        navigationAtTarget=false;
        navigationActive=GameControlService.executeAgentCommand(command.steering,command.throttle,false,false);
        if(!navigationActive) setStatus("تعذر إرسال حركة الملاحة؛ تحقق من خدمة إمكانية الوصول");
        else setStatus("ملاحة مرئية نحو العلامة الحمراء — توجيه " + (command.steering<-.12f?"يسار":command.steering>.12f?"يمين":"مستقيم"));
    }

    private boolean requiresPlotNavigation(Stage value) {
        return value==Stage.WAIT_LOCAL_INVENTORY || value==Stage.WAIT_PLANT
                || value==Stage.WAIT_WATER || value==Stage.WAIT_FERTILIZER
                || value==Stage.WAIT_HARVEST || value==Stage.WAIT_DELIVERY;
    }

    private boolean expectedStateVisible(Stage expected, ArrayList<String> lines, int[] bounds,
                                         int[] confidence, boolean overlayVisible) {
        if (expected == Stage.WAIT_MATURITY) {
            return containsAnyGameText(lines, bounds, confidence, overlayVisible,
                    "جاهز للحصاد", "ناضج", "اكتمل النمو", "اكتمال النمو", "ready to harvest", "fully grown", "mature");
        }
        if (expected == Stage.WAIT_PAYMENT) {
            return containsAnyGameText(lines, bounds, confidence, overlayVisible,
                    "تم استلام الأجر", "تم دفع الأجر", "تمت إضافة الأجر", "حصلت على الأجر",
                    "salary received", "payment received", "you earned");
        }
        int count = Math.min(lines.size(), bounds.length / 4);
        for (int i = 0; i < count; i++) {
            if (i >= confidence.length || confidence[i] < 82) continue;
            int centerX = (bounds[i * 4] + bounds[i * 4 + 2]) / 2;
            if (overlayVisible && centerX < getResources().getDisplayMetrics().widthPixels * 0.42f) continue;
            if (matchesAction(expected, normalize(lines.get(i)))) return true;
        }
        return false;
    }

    private boolean matchesAction(Stage s, String value) {
        switch (s) {
            case WAIT_SHIFT: return any(value, "بدء الدوام", "ابدأ الدوام", "بدء الوردية", "start shift", "begin shift", "iniciar turno");
            case WAIT_ACTIVITY: return any(value, "زراعة النباتات", "نشاط النباتات", "plant farming", "cultivo de plantas");
            case WAIT_CROP:
                String cropAr = cropIndex == 0 ? "القمح" : cropIndex == 1 ? "الأفوكادو" : "البطاطا";
                String cropEn = cropIndex == 0 ? "wheat" : cropIndex == 1 ? "avocado" : "potato";
                String cropPt = cropIndex == 0 ? "trigo" : cropIndex == 1 ? "abacate" : "batata";
                return any(value, cropAr, cropEn, cropPt);
            case WAIT_FIELD:
                String n = fieldIndex == 0 ? "1" : "2";
                String an = fieldIndex == 0 ? "١" : "٢";
                return (any(value, "الحقل " + n, "الحقل " + an, fieldIndex == 0 ? "الحقل الأول" : "الحقل الثاني")
                        || any(value, "field " + n, "campo " + n));
            case WAIT_LOCAL_INVENTORY:
                return any(value, "المخزون المحلي", "المستودع المحلي", "المخزن المحلي", "الجرد المحلي",
                        "local inventory", "local storage", "inventory", "estoque local", "inventario local");
            case WAIT_SEEDS: return any(value, "أخذ البذور", "استلام البذور", "اخذ البذور", "take seeds", "pegar sementes");
            case WAIT_PLANT: return any(value, "ازرع", "غرس", "plant seed", "plant crop", "semear");
            case WAIT_WATER: return any(value, "ري النباتات", "اسق النباتات", "سقي النباتات", "water plants", "regar plantas");
            case WAIT_FERTILIZER: return any(value, "تسميد النباتات", "سمّد النباتات", "fertilize plants", "fertilizar plantas");
            case WAIT_HARVEST: return any(value, "حصاد النباتات", "احصد النباتات", "حصد النباتات", "harvest plants", "colher plantas");
            case WAIT_DELIVERY: return any(value, "تسليم المحصول", "إيداع المحصول", "ايداع المحصول", "deliver harvest", "deposit harvest");
            default: return false;
        }
    }

    private Stage nextStage(Stage current) {
        switch (current) {
            case WAIT_SHIFT: return Stage.WAIT_ACTIVITY;
            case WAIT_ACTIVITY: return Stage.WAIT_CROP;
            case WAIT_CROP: return Stage.WAIT_FIELD;
            case WAIT_FIELD: return Stage.WAIT_LOCAL_INVENTORY;
            case WAIT_LOCAL_INVENTORY: return Stage.WAIT_SEEDS;
            case WAIT_SEEDS: return Stage.WAIT_PLANT;
            case WAIT_PLANT: return Stage.WAIT_WATER;
            case WAIT_WATER: return Stage.WAIT_FERTILIZER;
            case WAIT_FERTILIZER: return Stage.WAIT_MATURITY;
            case WAIT_HARVEST: return FarmCyclePlanner.afterConfirmedHarvest(harvestedPlots) == FarmCyclePlanner.Next.DELIVER_HARVEST ? Stage.WAIT_DELIVERY : Stage.WAIT_PLANT;
            case WAIT_DELIVERY: return Stage.WAIT_PAYMENT;
            default: return current;
        }
    }

    private String stageLabel(Stage value) {
        switch (value) {
            case WAIT_SHIFT: return "بدء الدوام";
            case WAIT_ACTIVITY: return "اختيار نشاط النباتات";
            case WAIT_CROP: return "اختيار المحصول";
            case WAIT_FIELD: return "اختيار الحقل";
            case WAIT_LOCAL_INVENTORY: return "الوصول إلى المخزون المحلي واستلام البذور";
            case WAIT_SEEDS: return "استلام البذور";
            case WAIT_PLANT: return "الزراعة";
            case WAIT_WATER: return "الري";
            case WAIT_FERTILIZER: return "التسميد";
            case WAIT_MATURITY: return "انتظار النضج";
            case WAIT_HARVEST: return "الحصاد";
            case WAIT_DELIVERY: return "التسليم للمخزن المحلي";
            case WAIT_PAYMENT: return "التحقق من الأجر";
            case PAUSED: return "متوقفة بانتظار إعادة التشغيل";
            default: return "غير معروفة";
        }
    }

    private static boolean containsAny(ArrayList<String> lines, String... terms) {
        for (String line : lines) {
            String normalized = normalize(line);
            for (String term : terms) if (containsWhole(normalized, normalize(term))) return true;
        }
        return false;
    }

    private boolean containsAnyGameText(ArrayList<String> lines, int[] bounds, int[] confidence,
                                        boolean overlayVisible, String... terms) {
        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int count = Math.min(lines.size(), bounds.length / 4);
        for (int i = 0; i < count; i++) {
            if (i >= confidence.length || confidence[i] < 82) continue;
            int centerX = (bounds[i * 4] + bounds[i * 4 + 2]) / 2;
            if (overlayVisible && centerX < screenWidth * 0.42f) continue;
            String normalized = normalize(lines.get(i));
            for (String term : terms) if (containsWhole(normalized, normalize(term))) return true;
        }
        return false;
    }

    private void setStatus(String value) {
        if (value.equals(status)) return;
        status = value;
        persistProgress();
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null) nm.notify(NOTIFICATION_ID, notification(value));
        publishStatus(value);
    }

    private void publishStatus(String value) {
        Intent update = new Intent(ACTION_STATUS);
        update.setPackage(getPackageName());
        update.putExtra(EXTRA_MESSAGE, value);
        sendBroadcast(update);
    }

    private static String normalize(String input) {
        String value = Normalizer.normalize(input.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
        return value.replaceAll("[^\\p{L}\\p{N}\\s]", " ").replaceAll("\\s+", " ").trim();
    }
    private static boolean any(String text, String... values) {
        for (String value : values) if (containsWhole(text, normalize(value))) return true;
        return false;
    }
    private static boolean containsWhole(String text, String value) {
        return (" " + text + " ").contains(" " + value + " ");
    }

    @Override public void onDestroy() {
        if (receiverRegistered) {
            try { unregisterReceiver(receiver); } catch (Exception ignored) {}
            receiverRegistered = false;
        }
        GameControlService.stopContinuous();
        navigationActive=false; navigationAtTarget=false;
        stopForeground(true);
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent) { return null; }
}
