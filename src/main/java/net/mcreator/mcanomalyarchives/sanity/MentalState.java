package net.mcreator.mcanomalyarchives.sanity;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.nbt.CompoundTag;

/** Authoritative mood and recovery telemetry. Independent of the sanity attachment. */
public final class MentalState {
    public static long now(ServerPlayer p) { return p.server.overworld().getGameTime(); }
    public static CompoundTag data(ServerPlayer p) {
        var root=p.getPersistentData();
        if(!root.contains("ArchiveMental"))root.put("ArchiveMental",new CompoundTag());
        return root.getCompound("ArchiveMental");
    }
    public static void pressure(ServerPlayer p,int emotion,int strength,int ticks) {
        var d=data(p);long now=now(p);
        if(d.getLong("pressureUntil")<=now || strength>=d.getInt("pressureStrength")) {
            d.putInt("pressureMood",emotion);d.putInt("pressureStrength",Math.clamp(strength,0,100));
        }
        d.putLong("pressureUntil",Math.max(d.getLong("pressureUntil"),now+ticks));
        d.putLong("disturbedUntil",now+ticks+300);
    }
    public static boolean cooldown(ServerPlayer p,String key,long ticks) {
        var d=data(p);long now=now(p);
        if(d.contains(key)&&now<d.getLong(key))return false;
        d.putLong(key,now+ticks);return true;
    }
    public static void comfort(ServerPlayer p,int mood,int strength,int ticks) {
        var d=data(p);d.putInt("comfortMood",mood);d.putInt("comfortStrength",strength);d.putLong("comfortUntil",now(p)+ticks);
    }
    public static int mood(ServerPlayer p){return MentalRules.mood(data(p).getInt("mood"));}
    public static int strength(ServerPlayer p){var d=data(p);return d.contains("strength")?Math.clamp(d.getInt("strength"),0,100):35;}
    public static int recovery(ServerPlayer p){return Math.clamp(data(p).getInt("recovery"),0,4);}
    public static void update(ServerPlayer p,int targetMood,int targetStrength,int recovery) {
        var d=data(p);int oldMood=mood(p),oldStrength=strength(p),oldRecovery=recovery(p);
        var next=MentalRules.transition(oldMood,oldStrength,targetMood,targetStrength);
        oldMood=next.kind();int value=next.strength();
        boolean changed=mood(p)!=oldMood||oldStrength!=value||oldRecovery!=recovery;
        d.putInt("mood",oldMood);d.putInt("strength",value);d.putInt("recovery",recovery);
        if(changed)PlayerSanity.syncToClient(p);
    }
    private MentalState(){}
}
