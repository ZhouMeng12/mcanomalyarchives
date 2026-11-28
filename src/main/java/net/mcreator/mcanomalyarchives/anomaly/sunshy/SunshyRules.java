package net.mcreator.mcanomalyarchives.anomaly.sunshy;

/** Survival adaptation: three active game days; darkness contains the source, not an existing infection. */
public final class SunshyRules {
    public static final int DAY_RANGE=64,NIGHT_RANGE=21,INCUBATION=72000,DORMANCY=1200;
    public static int radius(boolean dark,boolean day,boolean nightVision){return dark?(nightVision?5:0):(day?DAY_RANGE:NIGHT_RANGE);}
    public static int stage(int ticks){return ticks<INCUBATION/5?0:ticks<INCUBATION*7/15?1:ticks<INCUBATION*2/3?2:3;}
    public static boolean mature(int ticks){return ticks>=INCUBATION;}
    private SunshyRules(){}
}
