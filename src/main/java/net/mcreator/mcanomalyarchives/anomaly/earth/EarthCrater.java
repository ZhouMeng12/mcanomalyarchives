package net.mcreator.mcanomalyarchives.anomaly.earth;

import java.util.List;
import net.minecraft.core.BlockPos;

/** Finishes all loaded columns in one call. The world adapter retains protected-block rules. */
public final class EarthCrater {
    public interface Terrain {
        boolean loaded(int x,int z);
        int surface(int x,int z);
        int minimumY();
        void clear(int x,int y,int z);
    }
    public static void excavate(BlockPos center,List<BlockPos> columns,int from,Terrain terrain){
        for(int i=Math.max(0,from);i<columns.size();i++){
            BlockPos offset=columns.get(i);int x=center.getX()+offset.getX(),z=center.getZ()+offset.getZ();
            if(!terrain.loaded(x,z))continue;
            int bottom=Math.max(terrain.minimumY(),center.getY()+EarthRules.bottom(offset.getX(),offset.getZ(),1));
            for(int y=terrain.surface(x,z);y>=bottom;y--)terrain.clear(x,y,z);
        }
    }
    private EarthCrater(){}
}
