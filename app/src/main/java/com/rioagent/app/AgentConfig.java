package com.rioagent.app;

/** RIO RISE landscape control profile, scaled from the verified 1536x681 gameplay capture. */
public final class AgentConfig {
    private AgentConfig() {}
    public static final int PROCESS_WIDTH = 480;
    public static volatile boolean controlsCalibrated = false;
    public static volatile boolean autoEnabled = false; // Explicit user opt-in required.
    public static volatile boolean navigationCalibrated = false;
    public static volatile float playerAnchorX = 0.495f, playerAnchorY = 0.66f;
    // Screen-normalized controls from the user's RIO RISE screenshot (1536x681).
    public static volatile float joystickX = 0.080f, joystickY = 0.685f;
    public static volatile float joystickRadius = 0.022f;
    public static volatile float attackX = 0.835f, attackY = 0.684f;
    public static volatile float runX = 0.902f, runY = 0.793f;
    // Approximate player anchor in the captured gameplay view; not yet used for autonomous navigation.
    public static volatile float tractorX = 0.495f, tractorY = 0.66f;
    public static volatile float roiLeft = 0.04f, roiTop = 0.06f, roiRight = 0.96f, roiBottom = 0.90f;
    public static volatile int redMin = 150, greenMax = 105, blueMax = 105;
    public static volatile float steeringSensitivity = 1.15f, steeringSmoothing = 0.22f, arrivalRadius = 0.045f;
    public static volatile long lastCommandAt = 0L;
    public static float clamp(float v,float min,float max){return Math.max(min,Math.min(max,v));}
}
