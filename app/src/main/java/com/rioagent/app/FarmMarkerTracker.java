package com.rioagent.app;

/** Temporal validation for the red route marker before it can drive the joystick. */
public final class FarmMarkerTracker {
    public static final class Result {
        public final int[] bounds;
        public final float confidence;
        public final boolean stable;
        Result(int[] b, float c, boolean s) { bounds=b; confidence=c; stable=s; }
    }
    private float cx, cy, width, height, confidence;
    private int stableFrames;
    private boolean initialized;

    public synchronized Result update(int[] b, float c, int frameWidth, int frameHeight) {
        if (b == null || b.length != 4 || frameWidth < 320 || frameHeight < 180 ||
                b[0] < 0 || b[1] < 0 || b[2] <= b[0] || b[3] <= b[1] ||
                b[2] > frameWidth || b[3] > frameHeight || c < .72f || c > 1f) {
            reset(); return new Result(null, 0f, false);
        }
        float nx=(b[0]+b[2])*.5f/frameWidth, ny=(b[1]+b[3])*.5f/frameHeight;
        float nw=(b[2]-b[0])/(float)frameWidth, nh=(b[3]-b[1])/(float)frameHeight;
        if (!initialized || Math.abs(nx-cx)>.14f || Math.abs(ny-cy)>.14f ||
                Math.abs(nw-width)>.12f || Math.abs(nh-height)>.12f) {
            cx=nx; cy=ny; width=nw; height=nh; confidence=c; stableFrames=1; initialized=true;
            return new Result(null, c, false);
        }
        cx=.65f*cx+.35f*nx; cy=.65f*cy+.35f*ny;
        width=.65f*width+.35f*nw; height=.65f*height+.35f*nh;
        confidence=.65f*confidence+.35f*c; stableFrames++;
        int l=Math.max(0,Math.round((cx-width*.5f)*frameWidth));
        int t=Math.max(0,Math.round((cy-height*.5f)*frameHeight));
        int r=Math.min(frameWidth,Math.round((cx+width*.5f)*frameWidth));
        int bot=Math.min(frameHeight,Math.round((cy+height*.5f)*frameHeight));
        return new Result(stableFrames>=3?new int[]{l,t,r,bot}:null, confidence, stableFrames>=3);
    }
    public synchronized void reset() { initialized=false; stableFrames=0; cx=cy=width=height=confidence=0f; }
}
