package com.rioagent.app;

/** Conservative action mapping. Color alone never authorizes watering, fertilizing or harvesting. */
public final class FarmActionPlanner {
    public enum Action { NONE, PLANT, WATER, FERTILIZE, WAIT, HARVEST, DELIVER }
    public static Action fromCue(FarmStateClassifier.Cue cue) {
        if(cue==null)return Action.NONE;
        switch(cue){
            case NEEDS_WATER:return Action.WATER;
            case NEEDS_FERTILIZER:return Action.FERTILIZE;
            case READY_TO_HARVEST:return Action.HARVEST;
            case PLANTING:return Action.PLANT;
            case DELIVER_HARVEST:return Action.DELIVER;
            default:return Action.NONE;
        }
    }
    public static boolean mayAct(Action action, boolean targetPlotVerified, boolean gameForeground,
                                 boolean controlsCalibrated, boolean autoEnabled) {
        return action!=null&&action!=Action.NONE&&targetPlotVerified&&gameForeground&&controlsCalibrated&&autoEnabled;
    }
    private FarmActionPlanner(){}
}
