package net.mcreator.mcanomalyarchives.entity.ai;
public final class AnbulaGunTactics {
    private AnbulaGunTactics() {}
    public record Range(double near,double far) {}
    public static Range range(String type,boolean heavy) {
        if(heavy) return new Range(18,27);
        if(type.contains("sniper")) return new Range(14,27);
        if(type.contains("shotgun")) return new Range(5,11);
        if(type.contains("pistol")||type.contains("smg")) return new Range(6,15);
        return new Range(9,22);
    }
    public static boolean retreat(double distance,Range r,boolean reloading) { return distance<r.near()+(reloading?3:0); }
    public static int shotDelay(String mode) { return "AUTO".equals(mode)?1:"BURST".equals(mode)?3:4; }
    public static double aimHeight(double height) { return height*.7; }
}
