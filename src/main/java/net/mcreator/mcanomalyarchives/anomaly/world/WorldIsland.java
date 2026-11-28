package net.mcreator.mcanomalyarchives.anomaly.world;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
/** Only the landing and exit are authored; terrain comes from the swallowed world. */
final class WorldIsland {
    private WorldIsland(){}
    static BlockPos landing(ServerLevel level,int slot){return WorldRooms.get(level.getServer()).center(slot).offset(0,0,-72);}
    static void finish(ServerLevel level,int slot){
        BlockPos p=landing(level,slot);
        for(int dx=-3;dx<=3;dx++)for(int dz=-3;dz<=3;dz++)
            if(level.getBlockState(p.offset(dx,-1,dz)).isAir())level.setBlock(p.offset(dx,-1,dz),Blocks.OBSIDIAN.defaultBlockState(),2);
        var id=java.util.UUID.nameUUIDFromBytes(("mcanomalyarchives:world-exit:"+slot).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        level.getChunkAt(p);
        if(level.getEntity(id)==null){
            var gate=WorldRegistry.GATE.get().create(level);
            if(gate==null)throw new IllegalStateException("World return gate could not be created");
            gate.setUUID(id);gate.setup(slot,true,null);gate.setPos(p.getX()+.5,p.getY(),p.getZ()+.5);
            if(!level.addFreshEntity(gate))throw new IllegalStateException("World return gate could not be added");
        }
    }
}
