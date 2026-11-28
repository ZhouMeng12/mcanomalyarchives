package net.mcreator.mcanomalyarchives.sanity;

/** Pure rules shared by the server and regression tests. Times are server ticks. */
public final class MentalRules {
    public static final String[] EMOTIONS = {"平静", "快乐", "悲伤", "满足", "恐惧"};
    public static final String[] RECOVERY = {"持续受扰", "正在稳定", "缓慢恢复", "休整中", "状态稳定"};
    public static int approach(int current, int target) {
        return current + Integer.signum(target-current) * Math.min(Math.abs(target-current), target>current?5:2);
    }
    public static int interval(boolean seated, boolean campfire, boolean music, boolean supported) {
        // Bonuses share one recovery clock. Stacking cannot exceed +1 per eight seconds.
        return Math.max(160, 600-(seated?180:0)-(campfire?100:0)-(music?100:0)-(supported?100:0));
    }
    public record RecoveryStep(int ticks, boolean gained) {}
    public static RecoveryStep advanceRecovery(int ticks, boolean safe, int interval) {
        if(!safe)return new RecoveryStep(0,false);
        int next=ticks+20;
        return next>=interval?new RecoveryStep(0,true):new RecoveryStep(next,false);
    }
    public record Mood(int kind,int strength) {}
    public static Mood transition(int currentMood,int currentStrength,int targetMood,int targetStrength) {
        currentMood=mood(currentMood);targetMood=mood(targetMood);
        currentStrength=Math.clamp(currentStrength,0,100);targetStrength=Math.clamp(targetStrength,0,100);
        if(currentMood!=targetMood&&currentStrength>30&&targetStrength<currentStrength)
            return new Mood(currentMood,approach(currentStrength,25));
        return new Mood(targetMood,approach(currentStrength,targetStrength));
    }
    public static boolean settled(long now, long disturbedUntil) { return now >= disturbedUntil; }
    public static int mood(int value) { return Math.clamp(value,0,EMOTIONS.length-1); }
    private MentalRules() {}
}
