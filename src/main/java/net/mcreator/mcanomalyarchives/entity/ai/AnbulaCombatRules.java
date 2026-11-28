package net.mcreator.mcanomalyarchives.entity.ai;
public final class AnbulaCombatRules {
    private AnbulaCombatRules() {}
    public static boolean rage(int cooldown,int hits,float damage,float maxHealth,boolean major) {
        return cooldown<=0 && (hits>=2 || maxHealth>0 && damage/maxHealth>=.15f || major);
    }
    public static boolean recentEvent(int now,int stamp,int handled) { return stamp!=handled && now>=stamp && now-stamp<=100; }
    public static boolean finishRecovery(int ticks,float health,float maxHealth) { return health>=maxHealth || ticks>=1200 && health>=maxHealth*.25f; }
}
