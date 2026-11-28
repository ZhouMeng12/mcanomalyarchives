package net.mcreator.mcanomalyarchives.audio;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.LinkedHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;

/** Original cues layered over vanilla foley. Bounded, per-world spatial cooldowns prevent sound spam. */
public final class AnomalyAudio {
    private static final Map<ServerLevel, Map<String, Long>> RECENT = new WeakHashMap<>();
    private AnomalyAudio() { }
    public static SoundEvent event(String cue) {
        return SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("mcanomalyarchives_audio", cue));
    }
    public static void play(Level world, BlockPos pos, String cue, SoundSource category, float volume, float pitch) {
        if (!(world instanceof ServerLevel level) || net.mcreator.mcanomalyarchives.anomaly.rewind.RewindService.restoring()) return;
        var recent = RECENT.computeIfAbsent(level, ignored -> new LinkedHashMap<>());
        String key = cue + ":" + (pos.getX() >> 3) + ":" + (pos.getY() >> 3) + ":" + (pos.getZ() >> 3);
        long now = level.getGameTime();
        Long last = recent.get(key);
        if (last != null && now >= last && now - last < 12) return;
        if (recent.size() >= 512) recent.remove(recent.keySet().iterator().next());
        recent.put(key, now);
        level.playSound(null, pos.getX()+.5, pos.getY()+.5, pos.getZ()+.5,
                Holder.direct(event(cue)), category, volume, pitch);
    }
}
