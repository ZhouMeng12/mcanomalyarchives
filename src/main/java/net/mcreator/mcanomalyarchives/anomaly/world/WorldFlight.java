package net.mcreator.mcanomalyarchives.anomaly.world;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.Vec3;

/** Four one-block sweeps per tick: fast travel without tunnelling through walls. */
final class WorldFlight {
    private final ServerLevel source,pocket;
    private final WorldGateEntity gate;
    private final Path directory;
    private final ArrayDeque<Path> replay=new ArrayDeque<>();
    private final WorldEntityTransfer entities;
    private CompoundTag pending;
    private int step;
    private WorldCollision collision;
    private final boolean committed,colliding;
    WorldFlight(ServerLevel source,WorldGateEntity gate) throws IOException {
        this.source=source;this.gate=gate;pocket=source.getServer().getLevel(WorldService.DIMENSION);
        directory=WorldRecall.directory(source.getServer(),gate.slot());Files.createDirectories(directory);
        committed=Files.exists(directory.resolve("flight-committed.nbt"));
        colliding=Files.exists(directory.resolve("collision-plan.nbt"));
        if(!colliding)try(var files=Files.list(directory)){files.filter(p->p.getFileName().toString().startsWith("path-")&&p.toString().endsWith(".nbt")).sorted().forEach(replay::add);}
        entities=new WorldEntityTransfer(source,pocket,gate,directory,true);
    }
    static Vec3 next(Vec3 from,Vec3 target){Vec3 delta=target.subtract(from);return delta.lengthSqr()<=1?target:from.add(delta.normalize());}
    boolean advance() throws IOException {
        if(committed)return true;
        var rooms=WorldRooms.get(source.getServer());var first=rooms.room(rooms.primary(gate.slot()));
        if(first==null||!first.ready())return false;
        if(!colliding&&!entities.recover())return false;
        Vec3 goal=new Vec3(first.x(),first.y(),first.z());
        if(colliding){gate.setPos(goal);if(collision==null)collision=new WorldCollision(source,gate);return collision.advance();}
        for(int sub=0;sub<4;sub++){
            if(pending==null&&!replay.isEmpty())pending=WorldTransfer.read(replay.remove());
            if(pending!=null){WorldCells.apply(source,pocket,pending);gate.setPos(new Vec3(pending.getDouble("X"),pending.getDouble("Y"),pending.getDouble("Z")));step=Math.max(step,pending.getInt("Step"));pending=null;continue;}
            if(gate.position().distanceToSqr(goal)<.01){if(!WorldCollision.mayBegin(source,gate.slot()))return false;if(collision==null)collision=new WorldCollision(source,gate);return collision.advance();}
            Vec3 next=next(gate.position(),goal);BlockPos center=BlockPos.containing(next);
            if(!source.getWorldBorder().isWithinBounds(center))throw new IOException("Flight reached world border");
            if(!WorldEntityTransfer.loaded(source,center))return false;
            // Put the visible sphere at the current sweep while checking entities.
            Vec3 old=gate.position();gate.setPos(next);
            if(!entities.swallow(2,p->Vec3.atLowerCornerOf(rooms.routeDestination(gate.slot(),BlockPos.containing(p))).add(p.x-Math.floor(p.x),p.y-Math.floor(p.y),p.z-Math.floor(p.z)))){gate.setPos(old);return false;}
            ListTag cells=new ListTag();
            for(int x=-2;x<=2;x++)for(int y=-2;y<=2;y++)for(int z=-2;z<=2;z++)if(WorldRules.inside(x,y,z,2)){
                BlockPos from=center.offset(x,y,z);if(source.isOutsideBuildHeight(from)||source.getBlockState(from).isAir())continue;
                cells.add(WorldCells.capture(source,from,rooms.routeDestination(gate.slot(),from)));
            }
            if(rooms.isDirty())source.getServer().overworld().getDataStorage().save();
            CompoundTag batch=new CompoundTag();batch.put("Cells",cells);batch.putInt("Step",step+1);batch.putDouble("X",next.x);batch.putDouble("Y",next.y);batch.putDouble("Z",next.z);
            WorldTransfer.write(directory.resolve(String.format(Locale.ROOT,"path-%08d.nbt",step+1)),batch);pending=batch;
            WorldCells.apply(source,pocket,batch);pending=null;step++;
            source.sendParticles(ParticleTypes.REVERSE_PORTAL,next.x,next.y+.5,next.z,4,.3,.3,.3,.03);
        }
        return false;
    }
}
