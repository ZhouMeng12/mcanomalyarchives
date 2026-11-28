package net.mcreator.mcanomalyarchives.entity.ai;
public final class AnbulaLastStandRules {
    private AnbulaLastStandRules() {}
    public static boolean trigger(boolean used,float health,float absorption,float damage) {
        return !used && damage>0 && damage>absorption && health-Math.max(0,damage-absorption)<=1;
    }
    public static float cappedDamage(float health,float absorption,float damage) {
        return Math.min(damage,Math.max(0,health-1)+Math.max(0,absorption));
    }
    public static float recoveryHealth(float maximum) { return Math.max(1,maximum*.2f); }
}
