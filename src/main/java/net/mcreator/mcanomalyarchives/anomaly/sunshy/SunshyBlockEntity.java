package net.mcreator.mcanomalyarchives.anomaly.sunshy;

import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.core.particles.ParticleTypes;
import net.mcreator.mcanomalyarchives.init.FieldAnomalies;

public final class SunshyBlockEntity extends BlockEntity {
    private int darkness;
    public SunshyBlockEntity(BlockPos pos,BlockState state){super(FieldAnomalies.SUNSHY_TILE.get(),pos,state);}
    public static void tick(Level world,BlockPos pos,BlockState state,SunshyBlockEntity tile){
        if(!(world instanceof ServerLevel level)||level.getGameTime()%20!=Math.floorMod(pos.asLong(),20))return;
        if(!level.getBlockState(pos.above()).is(FieldAnomalies.SUNSHY.get()))return;
        boolean dark=level.getMaxLocalRawBrightness(pos.above())==0;
        tile.darkness=dark?Math.min(SunshyRules.DORMANCY,tile.darkness+20):0;tile.setChanged();
        boolean dormant=tile.darkness>=SunshyRules.DORMANCY;
        if(dormant&&!state.getValue(SunshyBlock.DORMANT))for(var observer:level.players())if(observer.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(pos))<32*32)net.mcreator.mcanomalyarchives.codex.CodexObservations.record(observer,"sunshy_dark");
        long time=Math.floorMod(level.getDayTime(),24000);
        Direction away=time<6000||time>18000?Direction.WEST:Direction.EAST;
        if(state.getValue(SunshyBlock.DORMANT)!=dormant||state.getValue(SunshyBlock.FACING)!=away){
            if(state.getValue(SunshyBlock.DORMANT)&&!dormant){level.sendParticles(ParticleTypes.FLAME,pos.getX()+.5,pos.getY()+1.5,pos.getZ()+.5,16,.3,.5,.3,.01);level.playSound(null,pos,net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH,net.minecraft.sounds.SoundSource.BLOCKS,.8f,.6f);}
            level.setBlock(pos,state.setValue(SunshyBlock.DORMANT,dormant).setValue(SunshyBlock.FACING,away),2);
            var upper=level.getBlockState(pos.above());level.setBlock(pos.above(),upper.setValue(SunshyBlock.DORMANT,dormant).setValue(SunshyBlock.FACING,away),2);
        }
        boolean observed=dark&&level.players().stream().anyMatch(p->p.hasEffect(MobEffects.NIGHT_VISION)&&p.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(pos))<=25&&SunshyInfection.visible(p,pos.above()));
        int radius=SunshyRules.radius(dark,level.isDay(),observed);if(radius==0)return;
        for(var entity:level.getEntitiesOfClass(LivingEntity.class,new AABB(pos).inflate(radius),SunshyInfection::susceptible))
            if(entity.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(pos))<=radius*radius)SunshyInfection.expose(entity);
        if(!dark)level.sendParticles(ParticleTypes.ASH,pos.getX()+.5,pos.getY()+1.4,pos.getZ()+.5,2,.2,.3,.2,.005);
    }
    @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider lookup){super.saveAdditional(tag,lookup);tag.putInt("Darkness",darkness);}
    @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider lookup){super.loadAdditional(tag,lookup);darkness=Math.clamp(tag.getInt("Darkness"),0,SunshyRules.DORMANCY);}
}
