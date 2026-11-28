package net.mcreator.mcanomalyarchives.entity.ai;
/** Server impact and client pose share this timeline. Hits remain outside vanilla's 10-tick hurt window. */
public final class AnbulaMeleeTiming {
    private AnbulaMeleeTiming() {}
    public static int impact(int stage) { return stage==3?6:4; }
    public static int duration(int stage) { return stage==3?15:11; }
    public static boolean interruptible(int stage,int elapsed) {
        return stage==0 || elapsed<impact(stage)-1 || elapsed>=impact(stage)+1;
    }
}
