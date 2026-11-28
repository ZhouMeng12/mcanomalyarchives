package net.mcreator.mcanomalyarchives.anomaly.world;

import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** Pure geometry: overlap the edges, retain old blocks, lift incoming material into a ridge. */
public final class WorldCollisionRules {
    public static final int APPROACH=80, WARNING=40, SETTLE=100, SEPARATION=112;
    public static final int SCAN=16384, MOVE=4096, SAMPLE_LIMIT=1024;
    public static Vec3 trajectory(Vec3 from,Vec3 to,float progress){
        double f=Math.clamp(progress,0,1),e=f*f*f;
        return from.lerp(to,e).add(0,Math.sin(Math.PI*f)*18,0);
    }
    @FunctionalInterface public interface ColumnSpace { int firstEmpty(int x,int z,int minY); }
    /** The column lookup may use bitsets, avoiding a vertical world scan for every displaced block. */
    public static BlockPos landing(BlockPos desired,BlockPos center,ColumnSpace space){
        int start=Math.clamp(desired.getY(),20,238);
        for(int r=0;r<=32;r++)for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
            if(Math.max(Math.abs(x),Math.abs(z))!=r)continue;
            int px=desired.getX()+x,pz=desired.getZ()+z;
            if(Math.abs(px-center.getX())>96||Math.abs(pz-center.getZ())>96)continue;
            int y=space.firstEmpty(px,pz,start);if(y>=start&&y<=239)return new BlockPos(px,y,pz);
        }
        return null;
    }
    public static BlockPos landing(BlockPos desired,BlockPos center,Predicate<BlockPos> empty){
        return landing(desired,center,(x,z,start)->{for(int y=start;y<=239;y++)if(empty.test(new BlockPos(x,y,z)))return y;return 240;});
    }
    public static int compress(int along){return along< -32?-56+Math.floorDiv(along+64,4):along-16;}
    private WorldCollisionRules(){}
}
