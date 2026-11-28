package net.mcreator.mcanomalyarchives.anomaly.world;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Stable room identities and return addresses live in the overworld, never in a static map. */
public final class WorldRooms extends SavedData {
    public record Room(int slot, String dimension, double x, double y, double z, float yaw, boolean ready, int radius) {
        public Room completed() { return new Room(slot,dimension,x,y,z,yaw,true,radius); }
    }
    private final Map<Integer,Room> rooms = new HashMap<>();
    private int nextSlot;
    private final Map<Integer,BlockPos> collisionCenters=new HashMap<>();
    private final Map<Integer,List<BlockPos>> collisionBuffers=new HashMap<>();
    private final Set<Integer> collisionActive=new HashSet<>();
    public BlockPos terrainCenter(int slot){return collisionCenters.getOrDefault(slot,center(slot));}
    public boolean collisionActive(int slot){return collisionActive.contains(slot);}
    public void startCollision(int slot,BlockPos destination){collisionCenters.put(slot,destination);collisionActive.add(slot);setDirty();}
    public void stopCollision(int slot){collisionActive.remove(slot);setDirty();}
    public void undoCollision(int slot){collisionActive.remove(slot);collisionCenters.remove(slot);setDirty();}
    public BlockPos collisionBuffer(int slot,int index){
        var buffers=collisionBuffers.computeIfAbsent(slot,k->new ArrayList<>());
        while(buffers.size()<=index){buffers.add(reserve(primary(slot)));setDirty();}
        return buffers.get(index);
    }
    public Collection<BlockPos> visibleRegions(int slot){var all=new ArrayList<>(regions(slot));if(collisionCenters.containsKey(slot))all.add(collisionCenters.get(slot));return all;}
    public boolean collisionZone(int slot,BlockPos p){
        if(!collisionActive(slot))return false;
        for(BlockPos c:visibleRegions(slot))if(Math.abs(p.getX()-c.getX())<=98&&Math.abs(p.getZ()-c.getZ())<=98)return true;
        for(BlockPos c:collisionBuffers.getOrDefault(slot,List.of()))if(Math.abs(p.getX()-c.getX())<=80&&Math.abs(p.getZ()-c.getZ())<=80)return true;
        return false;
    }
    private final Map<Integer,Integer> parents=new HashMap<>();
    private final Map<Integer,BlockPos> centers=new HashMap<>();
    private final Map<Integer,Map<Long,BlockPos>> annexes=new HashMap<>();
    private final Set<Integer> joined=new HashSet<>(),recalling=new HashSet<>(),recalled=new HashSet<>();
    public int primary(int slot){return parents.getOrDefault(slot,slot);}
    public boolean joined(int slot){return primary(slot)==slot||joined.contains(slot);}
    public boolean recalled(int slot){return recalled.contains(slot);}
    public void finishRecall(int slot){recalling.remove(slot);recalled.add(slot);setDirty();}
    public boolean recalling(int slot){return recalling.contains(slot);}
    public void recall(int slot){recalling.add(slot);setDirty();}
    public void merge(int slot){joined.add(slot);setDirty();}
    public BlockPos center(int slot){return centers.getOrDefault(slot,new BlockPos(WorldRules.centerX(slot),128,WorldRules.centerZ(slot)));}
    public Room latest(String dimension){return rooms.values().stream().filter(r->r.dimension().equals(dimension)&&!recalled(r.slot())).max(Comparator.comparingInt(Room::slot)).orElse(null);}
    public boolean busy(String dimension){return rooms.values().stream().anyMatch(r->r.dimension().equals(dimension)&&!recalled(r.slot())&&(!r.ready()||!joined(r.slot())||recalling(r.slot())));}
    public Collection<BlockPos> regions(int slot){List<BlockPos> result=new ArrayList<>();result.add(center(slot));result.addAll(annexes.getOrDefault(slot,Map.of()).values());return result;}
    public BlockPos routeDestination(int slot,BlockPos source){
        long section=net.minecraft.core.SectionPos.asLong(source.getX()>>4,source.getY()>>4,source.getZ()>>4);
        var map=annexes.computeIfAbsent(slot,k->new HashMap<>());
        BlockPos target=map.get(section);
        if(target==null){target=reserve(primary(slot));map.put(section,target);setDirty();}
        return target.offset((source.getX()&15)-8,(source.getY()&15)-8,(source.getZ()&15)-8);
    }
    public net.minecraft.world.phys.Vec3 originalPosition(int slot,net.minecraft.world.phys.Vec3 point){
        var r=room(slot);if(r==null)return null;BlockPos c=center(slot);
        if(Math.abs(point.x-c.getX())<=65&&Math.abs(point.y-c.getY())<=65&&Math.abs(point.z-c.getZ())<=65)
            return point.subtract(net.minecraft.world.phys.Vec3.atLowerCornerOf(c)).add(net.minecraft.world.phys.Vec3.atLowerCornerOf(BlockPos.containing(r.x(),r.y(),r.z())));
        for(var entry:annexes.getOrDefault(slot,Map.of()).entrySet()){
            BlockPos p=entry.getValue();if(Math.abs(point.x-p.getX())<=9&&Math.abs(point.y-p.getY())<=9&&Math.abs(point.z-p.getZ())<=9)
                return point.subtract(net.minecraft.world.phys.Vec3.atLowerCornerOf(p.offset(-8,-8,-8))).add(net.minecraft.world.phys.Vec3.atLowerCornerOf(net.minecraft.core.SectionPos.of(entry.getKey()).origin()));
        }
        if(collisionCenters.containsKey(slot)){
            BlockPos actual=collisionCenters.get(slot);
            if(Math.abs(point.x-actual.getX())<=98&&Math.abs(point.z-actual.getZ())<=98)
                return point.subtract(net.minecraft.world.phys.Vec3.atLowerCornerOf(actual)).add(net.minecraft.world.phys.Vec3.atLowerCornerOf(BlockPos.containing(r.x(),r.y(),r.z())));
        }
        return null;
    }
    private Collection<BlockPos> reservedRegions(int slot){var result=new ArrayList<>(visibleRegions(slot));result.addAll(collisionBuffers.getOrDefault(slot,List.of()));return result;}
    private BlockPos reserve(int primary){
        BlockPos base=center(primary);
        for(int index=1;index<10000;index++){
            BlockPos candidate=base.offset((index%100)*160,0,(index/100)*160);
            boolean occupied=false;
            for(var r:rooms.values())for(BlockPos old:reservedRegions(r.slot()))
                if(Math.abs(candidate.getX()-old.getX())<160&&Math.abs(candidate.getZ()-old.getZ())<160){occupied=true;break;}
            if(!occupied)return candidate;
        }
        throw new IllegalStateException("Small world capacity reached; originals retained");
    }
    public boolean contains(int slot,double x,double y,double z){
        if(y<16||y>240)return false;
        int root=primary(slot);
        for(Room r:rooms.values())if(!recalled(r.slot())&&(r.slot()==slot||(primary(r.slot())==root&&joined(r.slot())))){
            for(BlockPos p:visibleRegions(r.slot()))if(Math.abs(x-p.getX())<=104&&Math.abs(z-p.getZ())<=104)return true;
            BlockPos a=center(root).offset(0,0,-72),b=center(r.slot()).offset(0,0,-72);
            if(joined(r.slot())&&((Math.abs(z-a.getZ())<=6&&x>=Math.min(a.getX(),b.getX())-6&&x<=Math.max(a.getX(),b.getX())+6)
                ||(Math.abs(x-b.getX())<=6&&z>=Math.min(a.getZ(),b.getZ())-6&&z<=Math.max(a.getZ(),b.getZ())+6)))return true;
        }
        return false;
    }
    public static WorldRooms get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(WorldRooms::new,WorldRooms::load,null),"mcanomalyarchives_world_rooms");
    }
    public java.util.Collection<Room> all(){return java.util.List.copyOf(rooms.values());}
    public Room room(int slot) { return rooms.get(slot); }
    public int allocate(String dim,double x,double y,double z,float yaw) {
        if (nextSlot >= 10000) return -1;
        Room first=rooms.values().stream().filter(r->r.dimension().equals(dim)&&!recalled(r.slot())).min(Comparator.comparingInt(Room::slot)).orElse(null);
        int id=nextSlot++;
        int parent=first==null?id:primary(first.slot());
        BlockPos place=first==null?new BlockPos((int)rooms.values().stream().filter(r->primary(r.slot())==r.slot()).count()*32768,128,0):reserve(parent);
        parents.put(id,parent);centers.put(id,place);rooms.put(id,new Room(id,dim,x,y,z,yaw,false,WorldRules.RADIUS));setDirty();return id;
    }
    public void abandon(int slot){rooms.remove(slot);parents.remove(slot);centers.remove(slot);annexes.remove(slot);joined.remove(slot);recalling.remove(slot);setDirty();}
    public void complete(int slot) { Room r=rooms.get(slot); if(r!=null){rooms.put(slot,r.completed());setDirty();} }
    public static WorldRooms load(CompoundTag tag,HolderLookup.Provider lookup) {
        WorldRooms data=new WorldRooms();data.nextSlot=Math.clamp(tag.getInt("Next"),0,10000);
        ListTag list=tag.getList("Rooms",Tag.TAG_COMPOUND);
        Set<Integer> legacy=new HashSet<>();
        for(int i=0;i<list.size();i++) {
            CompoundTag n=list.getCompound(i); int id=n.getInt("Slot");
            if(id<0 || id>=10000 || n.getString("Dimension").isBlank())continue;
            double x=n.getDouble("X"),y=n.getDouble("Y"),z=n.getDouble("Z");
            if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z))continue;
            data.rooms.put(id,new Room(id,n.getString("Dimension"),x,y,z,n.getFloat("Yaw"),n.getBoolean("Ready"),n.contains("Radius")?Math.clamp(n.getInt("Radius"),16,64):16));
            if(!n.contains("Parent"))legacy.add(id);
            data.parents.put(id,n.contains("Parent")?n.getInt("Parent"):id);
            if(n.contains("Destination"))data.centers.put(id,BlockPos.of(n.getLong("Destination")));
            if(n.getBoolean("Joined"))data.joined.add(id);if(n.getBoolean("Recalling"))data.recalling.add(id);if(n.getBoolean("Recalled"))data.recalled.add(id);
            ListTag annex=n.getList("Annexes",Tag.TAG_COMPOUND);Map<Long,BlockPos> map=new HashMap<>();
            for(int j=0;j<annex.size();j++){var a=annex.getCompound(j);map.put(a.getLong("Section"),BlockPos.of(a.getLong("Center")));}data.annexes.put(id,map);
            if(n.contains("CollisionCenter"))data.collisionCenters.put(id,BlockPos.of(n.getLong("CollisionCenter")));
            if(n.getBoolean("CollisionActive"))data.collisionActive.add(id);
            List<BlockPos> buffers=new ArrayList<>();for(long p:n.getLongArray("CollisionBuffers"))buffers.add(BlockPos.of(p));data.collisionBuffers.put(id,buffers);
            data.nextSlot=Math.max(data.nextSlot,id+1);
        }
        for(int id:legacy){var r=data.room(id);var first=data.rooms.values().stream().filter(other->other.dimension().equals(r.dimension())&&!data.recalled(other.slot())).min(Comparator.comparingInt(Room::slot)).orElse(r);data.parents.put(id,first.slot());}
        if(!legacy.isEmpty())data.setDirty();
        return data;
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider lookup) {
        tag.putInt("Next",nextSlot);ListTag list=new ListTag();
        for(Room r:rooms.values()) {
            CompoundTag n=new CompoundTag();n.putInt("Slot",r.slot());n.putString("Dimension",r.dimension());
            n.putDouble("X",r.x());n.putDouble("Y",r.y());n.putDouble("Z",r.z());n.putFloat("Yaw",r.yaw());n.putBoolean("Ready",r.ready());n.putInt("Radius",r.radius());
            n.putInt("Parent",primary(r.slot()));n.putLong("Destination",center(r.slot()).asLong());n.putBoolean("Joined",joined.contains(r.slot()));n.putBoolean("Recalling",recalling(r.slot()));n.putBoolean("Recalled",recalled(r.slot()));
            if(collisionCenters.containsKey(r.slot()))n.putLong("CollisionCenter",collisionCenters.get(r.slot()).asLong());n.putBoolean("CollisionActive",collisionActive(r.slot()));
            n.putLongArray("CollisionBuffers",collisionBuffers.getOrDefault(r.slot(),List.of()).stream().mapToLong(BlockPos::asLong).toArray());
            ListTag annex=new ListTag();annexes.getOrDefault(r.slot(),Map.of()).forEach((key,p)->{var a=new CompoundTag();a.putLong("Section",key);a.putLong("Center",p.asLong());annex.add(a);});n.put("Annexes",annex);list.add(n);
        }
        tag.put("Rooms",list);return tag;
    }
}
