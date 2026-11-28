package net.mcreator.mcanomalyarchives.entity.ai;
public final class AnbulaEquipmentRules {
    private AnbulaEquipmentRules() {}
    public static boolean showShield(boolean combat,boolean faint,boolean gun) { return combat && !faint && !gun; }
    public static boolean preserveFeet(boolean faint,float previousHeight) { return faint || previousHeight<=.6f; }
}
