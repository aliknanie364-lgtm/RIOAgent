package com.rioagent.app;

import java.util.List;

/** Screen-plane waypoint planner. A route is advisory until game-world projection is calibrated. */
public final class FarmRoutePlanner {
    public static final class Command {
        public final int targetSlot; public final float steering, throttle, distance;
        public final boolean arrived;
        Command(int slot,float s,float t,float d,boolean a){targetSlot=slot;steering=s;throttle=t;distance=d;arrived=a;}
    }
    private FarmRoutePlanner(){}
    public static Command next(List<FarmPlotMap.Plot> plots,int currentSlot,float playerX,float playerY) {
        if(plots==null||plots.size()!=FarmPlotMap.PLOT_COUNT||currentSlot<1||currentSlot>5)return null;
        FarmPlotMap.Plot target=plots.get(currentSlot-1);
        float dx=target.x-playerX,dy=target.y-playerY;
        float d=(float)Math.sqrt(dx*dx+dy*dy);
        // This vector is only valid after perspective/game-world calibration; it is not sent to controls here.
        float steering=AgentConfig.clamp(dx*5.0f,-1f,1f);
        float throttle=d<=AgentConfig.arrivalRadius?0f:AgentConfig.clamp(d*2.4f,.18f,.65f);
        return new Command(currentSlot,steering,throttle,d,d<=AgentConfig.arrivalRadius);
    }
    public static int nextSlot(int current){return current>=5?1:Math.max(1,current+1);}
}
