package com.rioagent.app;

import android.content.Context;
import android.content.SharedPreferences;

/** Persisted, screen-normalized control calibration. Defaults are deliberately not trusted. */
public final class FarmControlCalibration {
    private static final String PREF="rio_control_calibration_291";
    public final float joystickX,joystickY,joystickRadius;
    public final float interactX,interactY,playerX,playerY;
    public final int screenWidth,screenHeight;
    private FarmControlCalibration(float x,float y,float radius,float ix,float iy,float px,float py,int w,int h){
        joystickX=x;joystickY=y;joystickRadius=radius;interactX=ix;interactY=iy;playerX=px;playerY=py;screenWidth=w;screenHeight=h;
    }
    public static FarmControlCalibration create(float x,float y,float radius,float ix,float iy,float px,float py,int w,int h){
        if(w<320||h<180||h>w||!unit(x)||!unit(y)||!unit(ix)||!unit(iy)||!unit(px)||!unit(py)||radius<.005f||radius>.12f)return null;
        if(x<.02f||x>.30f||y<.45f||y>.98f||px<.12f||px>.88f||py<.18f||py>.92f)return null;
        return new FarmControlCalibration(x,y,radius,ix,iy,px,py,w,h);
    }
    /** One-tap profile from the verified 1536x681 Rio Rise capture. Not user-verified on this device; requires landscape. */
    public static FarmControlCalibration defaultProfile(int w,int h){
        if(w<320||h<180||h>w)return null;
        return create(.080f,.685f,.022f,.835f,.684f,.495f,.66f,w,h);
    }
    public boolean save(Context c){
        return c.getSharedPreferences(PREF,Context.MODE_PRIVATE).edit()
                .putFloat("jx",joystickX).putFloat("jy",joystickY).putFloat("jr",joystickRadius)
                .putFloat("ix",interactX).putFloat("iy",interactY)
                .putFloat("px",playerX).putFloat("py",playerY)
                .putInt("w",screenWidth).putInt("h",screenHeight).putBoolean("valid",true).commit();
    }
    public static FarmControlCalibration load(Context c,int currentW,int currentH){
        SharedPreferences p=c.getSharedPreferences(PREF,Context.MODE_PRIVATE);
        if(!p.getBoolean("valid",false))return null;
        int w=p.getInt("w",0),h=p.getInt("h",0);
        // A changed aspect ratio invalidates calibration; scale alone is safe only within 1%.
        if(w<=0||h<=0||Math.abs(w/(float)h-currentW/(float)currentH)>.01f)return null;
        return create(p.getFloat("jx",-1),p.getFloat("jy",-1),p.getFloat("jr",-1),
                p.getFloat("ix",-1),p.getFloat("iy",-1),p.getFloat("px",-1),p.getFloat("py",-1),w,h);
    }
    public void apply(){
        AgentConfig.joystickX=joystickX;AgentConfig.joystickY=joystickY;AgentConfig.joystickRadius=joystickRadius;
        AgentConfig.controlsCalibrated=true;AgentConfig.playerAnchorX=playerX;AgentConfig.playerAnchorY=playerY;AgentConfig.navigationCalibrated=true;
    }
    public static void invalidate(Context c){c.getSharedPreferences(PREF,Context.MODE_PRIVATE).edit().clear().commit();AgentConfig.controlsCalibrated=false;AgentConfig.navigationCalibrated=false;AgentConfig.autoEnabled=false;}
    private static boolean unit(float v){return !Float.isNaN(v)&&!Float.isInfinite(v)&&v>=0f&&v<=1f;}
}
