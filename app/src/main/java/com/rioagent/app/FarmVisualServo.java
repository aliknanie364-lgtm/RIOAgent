package com.rioagent.app;

/** Conservative screen-space steering from a red route marker to a calibrated player anchor. */
public final class FarmVisualServo {
    public static final class Command {
        public final float steering, throttle, distance;
        public final boolean valid, arrived, markerBehind;
        private Command(float s,float t,float d,boolean v,boolean a,boolean b){
            steering=s;throttle=t;distance=d;valid=v;arrived=a;markerBehind=b;
        }
    }
    private FarmVisualServo() {}

    public static Command compute(int[] bounds,float confidence,int width,int height,
                                  float playerX,float playerY) {
        if(bounds==null||bounds.length!=4||confidence<.72f||width<320||height<180||height>width
                ||!unit(playerX)||!unit(playerY)||bounds[2]<=bounds[0]||bounds[3]<=bounds[1]
                ||bounds[0]<0||bounds[1]<0||bounds[2]>width||bounds[3]>height)
            return new Command(0,0,Float.POSITIVE_INFINITY,false,false,false);
        float tx=(bounds[0]+bounds[2])*.5f/width;
        float ty=(bounds[1]+bounds[3])*.5f/height;
        float dx=tx-playerX,dy=ty-playerY;
        float distance=(float)Math.sqrt(dx*dx+dy*dy);
        if(distance<.055f)return new Command(0,0,distance,true,true,false);
        // A marker below the calibrated player anchor may require reversing or camera rotation.
        // Do not guess: stop until a forward-facing marker is visible.
        if(dy>.035f)return new Command(0,0,distance,true,false,true);
        float steering=AgentConfig.clamp(dx*5f,-.72f,.72f);
        float throttle=AgentConfig.clamp(.24f+Math.abs(dy)*1.35f,.22f,.48f);
        return new Command(steering,throttle,distance,true,false,false);
    }
    private static boolean unit(float v){return !Float.isNaN(v)&&!Float.isInfinite(v)&&v>=0f&&v<=1f;}
}
