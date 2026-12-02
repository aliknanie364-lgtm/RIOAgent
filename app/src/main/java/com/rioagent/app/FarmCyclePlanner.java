package com.rioagent.app;

/**
 * Plans the continuous five-plot crop cycle documented by Rio Rise.
 * The caller must increment progress only after the game confirms a harvest.
 */
public final class FarmCyclePlanner {
    public enum Next { PLANT_NEXT_PLOT, DELIVER_HARVEST }

    private FarmCyclePlanner() {}

    public static Next afterConfirmedHarvest(int completedBeforeThisHarvest) {
        if (completedBeforeThisHarvest < 0 || completedBeforeThisHarvest >= FarmPlotMap.PLOT_COUNT) {
            throw new IllegalArgumentException("completed plot count out of range");
        }
        return completedBeforeThisHarvest + 1 >= FarmPlotMap.PLOT_COUNT
                ? Next.DELIVER_HARVEST : Next.PLANT_NEXT_PLOT;
    }

    /** After the payout, the game restarts the same assigned points; seeds/field are not reselected. */
    public static boolean restartAtSamePlotsAfterPayment(boolean paymentConfirmed) {
        return paymentConfirmed;
    }
}
