package net.mcreator.mcanomalyarchives.anomaly.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid="mcanomalyarchives")
public final class WorldService {
    public static final ResourceKey<Level> DIMENSION=ResourceKey.create(Registries.DIMENSION,ResourceLocation.fromNamespaceAndPath("mcanomalyarchives","named_world"));
    public static final String ANCHOR="McanomalyWorldAnchor", ROOM="McanomalyWorldRoom", COOLDOWN="McanomalyWorldCooldown";
    private static boolean transferring;
    private WorldService(){}
    public static boolean start(ServerPlayer player,LivingEntity source){
        ServerLevel level=player.serverLevel();
        var roomData=WorldRooms.get(level.getServer());
        if(roomData.all().stream().anyMatch(r->r.dimension().equals(level.dimension().location().toString())&&roomData.recalling(r.slot())))return false;
        if(level.dimension().equals(DIMENSION)||level.getServer().getLevel(DIMENSION)==null||!source.isAlive()
            ||source.isPassenger()||source.isVehicle()||source.getPersistentData().contains(ANCHOR)
            ||source.getPersistentData().contains("McanomalyEarthAnchor"))return false;
        WorldGateEntity gate=WorldRegistry.GATE.get().create(level);if(gate==null)return false;
        int slot=WorldRooms.get(level.getServer()).allocate(level.dimension().location().toString(),source.blockPosition().getX()+.5,source.blockPosition().getY(),source.blockPosition().getZ()+.5,player.getYRot());
        if(slot<0)return false;
        gate.setup(slot,false,source);gate.setUUID(entryId(slot));gate.setPos(source.blockPosition().getX()+.5,source.blockPosition().getY(),source.blockPosition().getZ()+.5);gate.setYRot(player.getYRot());
        if(!level.addFreshEntity(gate)){WorldRooms.get(level.getServer()).abandon(slot);return false;}
        source.getPersistentData().putInt(ANCHOR,slot);
        source.getPersistentData().putUUID("WorldBirthGate",gate.getUUID());
        source.getPersistentData().putBoolean("WorldOldNoAI",source instanceof Mob m && m.isNoAi());
        source.getPersistentData().putBoolean("WorldOldGravity",source.isNoGravity());
        if(source instanceof Mob mob){mob.setNoAi(true);mob.setPersistenceRequired();mob.getNavigation().stop();}
        source.setNoGravity(true);return true;
    }
    public static boolean coolingDown(ServerPlayer player){return player.getPersistentData().getLong(COOLDOWN)>player.server.overworld().getGameTime();}
    private static void cooldown(ServerPlayer p){p.getPersistentData().putLong(COOLDOWN,p.server.overworld().getGameTime()+WorldRules.COOLDOWN);}
    public static void enter(ServerPlayer player,int slot){
        slot=WorldRooms.get(player.server).primary(slot);
        var room=WorldRooms.get(player.server).room(slot);ServerLevel pocket=player.server.getLevel(DIMENSION);
        if(room==null||!room.ready()||pocket==null)return;
        BlockPos entrance=room.radius()==16?new BlockPos(WorldRules.centerX(slot),81,WorldRules.centerZ(slot)-6):WorldIsland.landing(pocket,slot).offset(0,0,2);
        BlockPos safe=safeNear(pocket,entrance,player);
        if(safe==null)return; // A deliberately destroyed/blocked landing never teleports into suffocation or the void.
        player.getPersistentData().putInt(ROOM,slot);cooldown(player);player.stopRiding();
        transfer(player,pocket,safe,180);player.setDeltaMovement(Vec3.ZERO);player.fallDistance=0;
    }
    public static void leave(ServerPlayer player,int slot){
        slot=WorldRooms.get(player.server).primary(slot);
        var room=WorldRooms.get(player.server).room(slot);
        ServerLevel destination=null;BlockPos near=null;
        if(room!=null){
            ResourceLocation id=ResourceLocation.tryParse(room.dimension());
            if(id!=null)destination=player.server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
            if(destination!=null && !destination.dimension().equals(DIMENSION)){
                double angle=Math.toRadians(room.yaw());
                near=BlockPos.containing(room.x()-Math.sin(angle)*(room.radius()+5),room.y(),room.z()+Math.cos(angle)*(room.radius()+5));
            }
        }
        if(near==null){destination=player.server.overworld();near=destination.getSharedSpawnPos();}
        BlockPos safe=safeNear(destination,near,player);
        if(safe==null){destination=player.server.overworld();safe=safeNear(destination,destination.getSharedSpawnPos(),player);}
        if(safe==null){
            // Emergency platform only in this mod's private dimension, never overwrite the player's world.
            ServerLevel pocket=player.server.getLevel(DIMENSION);
            if(pocket!=null){BlockPos pad=new BlockPos(0,200,0);for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++){
                pocket.setBlock(pad.offset(x,-1,z),net.minecraft.world.level.block.Blocks.OBSIDIAN.defaultBlockState(),3);
                for(int y=0;y<3;y++)pocket.setBlock(pad.offset(x,y,z),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),3);
            }destination=pocket;safe=pad;}else return;
        }
        cooldown(player);player.stopRiding();
        transfer(player,destination,safe,room==null?0:room.yaw());
        player.setDeltaMovement(Vec3.ZERO);player.fallDistance=0;
        if(!destination.dimension().equals(DIMENSION))player.getPersistentData().remove(ROOM);
    }
    private static void transfer(ServerPlayer player,ServerLevel level,BlockPos p,float yaw){
        transferring=true;
        try{player.teleportTo(level,p.getX()+.5,p.getY(),p.getZ()+.5,yaw,0);}
        finally{transferring=false;}
    }
    static void returnPlayer(ServerPlayer player,ServerLevel level,BlockPos origin){
        BlockPos safe=safeNear(level,origin,player);if(safe==null){leave(player,player.getPersistentData().getInt(ROOM));return;}
        transfer(player,level,safe,player.getYRot());player.fallDistance=0;player.setDeltaMovement(Vec3.ZERO);player.getPersistentData().remove(ROOM);cooldown(player);
    }
    private static BlockPos safeNear(ServerLevel level,BlockPos origin,ServerPlayer player){
        for(int radius=0;radius<=12;radius++)for(int x=-radius;x<=radius;x++)for(int z=-radius;z<=radius;z++){
            if(Math.max(Math.abs(x),Math.abs(z))!=radius)continue;
            BlockPos horizontal=origin.offset(x,0,z);
            if(!level.getWorldBorder().isWithinBounds(horizontal))continue;
            level.getChunkAt(horizontal);
            for(int dy:new int[]{0,1,-1,2,-2,3,-3,4,-4}){
                BlockPos pos=horizontal.above(dy);if(safe(level,pos,player))return pos;
            }
            BlockPos top=level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,horizontal);
            if(safe(level,top,player))return top;
        }
        return null;
    }
    private static boolean safe(ServerLevel level,BlockPos p,ServerPlayer player){
        if(p.getY()<=level.getMinBuildHeight()||p.getY()+2>=level.getMaxBuildHeight())return false;
        var below=level.getBlockState(p.below());
        if(!below.isFaceSturdy(level,p.below(),net.minecraft.core.Direction.UP)||!level.getFluidState(p.below()).isEmpty()
            ||below.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)||below.is(net.minecraft.world.level.block.Blocks.CAMPFIRE))return false;
        AABB box=player.getBoundingBox().move(Vec3.atBottomCenterOf(p).subtract(player.position()));
        return level.noCollision(box)&&!level.containsAnyLiquid(box)&&!level.getBlockState(p).is(net.minecraft.world.level.block.Blocks.FIRE);
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer p)||!p.serverLevel().dimension().equals(DIMENSION)||p.tickCount%5!=0)return;
        if(!p.getPersistentData().contains(ROOM)){leave(p,-1);return;}
        int slot=p.getPersistentData().getInt(ROOM);var r=WorldRooms.get(p.server).room(slot);
        if(r==null||!WorldRooms.get(p.server).contains(slot,p.getX(),p.getY(),p.getZ())){leave(p,slot);return;}
        // An unbreakable return route remains even if a command removes the visible gate.
        BlockPos exit=r.radius()==16?new BlockPos(WorldRules.centerX(slot),81,WorldRules.centerZ(slot)-10):WorldIsland.landing(p.serverLevel(),slot);
        if(p.isShiftKeyDown() && p.distanceToSqr(Vec3.atCenterOf(exit))<16 && !coolingDown(p))leave(p,slot);
    }
    public static void capture(ServerPlayer player,int slot){
        ServerLevel pocket=player.server.getLevel(DIMENSION);if(pocket==null)return;
        WorldEntityTransfer.mark(player,slot);
        player.getPersistentData().putInt(ROOM,slot);cooldown(player);player.stopRiding();
        transfer(player,pocket,WorldIsland.landing(pocket,slot).offset(0,0,2),180);player.setDeltaMovement(Vec3.ZERO);player.fallDistance=0;
    }
    static java.util.UUID entryId(int slot){return java.util.UUID.nameUUIDFromBytes(("mcanomalyarchives:world-entry:"+slot).getBytes(java.nio.charset.StandardCharsets.UTF_8));}
    static void restoreAnchor(Entity entity){
        var t=entity.getPersistentData();if(!t.contains(ANCHOR))return;
        if(entity instanceof Mob mob)mob.setNoAi(t.getBoolean("WorldOldNoAI"));
        entity.setNoGravity(t.getBoolean("WorldOldGravity"));t.remove(ANCHOR);t.remove("WorldBirthGate");t.remove("WorldOldNoAI");t.remove("WorldOldGravity");
    }
    @SubscribeEvent public static void recoverOrphan(net.neoforged.neoforge.event.tick.EntityTickEvent.Post event){
        Entity e=event.getEntity();if(!(e.level() instanceof ServerLevel level)||e.tickCount%40!=0||!e.getPersistentData().contains(ANCHOR))return;
        var room=WorldRooms.get(level.getServer()).room(e.getPersistentData().getInt(ANCHOR));
        if(room==null||WorldRooms.get(level.getServer()).recalled(room.slot()))restoreAnchor(e);
        else if(room.ready()){
            restoreAnchor(e);
            ServerLevel pocket=level.getServer().getLevel(DIMENSION);
            if(pocket!=null)e.changeDimension(new net.minecraft.world.level.portal.DimensionTransition(pocket,Vec3.atBottomCenterOf(WorldIsland.landing(pocket,room.slot()).offset(2,0,0)),Vec3.ZERO,e.getYRot(),e.getXRot(),net.minecraft.world.level.portal.DimensionTransition.DO_NOTHING));
        }
    }
    @SubscribeEvent public static void holdDuringTransfer(net.neoforged.neoforge.event.tick.EntityTickEvent.Pre event){
        Entity e=event.getEntity();if(!(e.level() instanceof ServerLevel level)||!e.getPersistentData().contains(WorldEntityTransfer.HELD))return;
        var r=WorldRooms.get(level.getServer()).room(e.getPersistentData().getInt(WorldEntityTransfer.HELD));
        if(r==null||WorldRooms.get(level.getServer()).recalled(r.slot())||(r.ready()&&WorldRooms.get(level.getServer()).joined(r.slot())&&!WorldRooms.get(level.getServer()).recalling(r.slot())))WorldEntityTransfer.release(e);else event.setCanceled(true);
    }
    @SubscribeEvent public static void recoverGates(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event){
        var server=event.getServer();if(server.getTickCount()%100!=0)return;
        java.util.Map<ServerLevel,java.util.Set<Integer>> loadedGates=new java.util.HashMap<>();
        for(var room:WorldRooms.get(server).all()){
            var id=ResourceLocation.tryParse(room.dimension());if(id==null)continue;
            ServerLevel level=server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
            if(WorldRooms.get(server).recalled(room.slot())||WorldRooms.get(server).recalling(room.slot())||(WorldRooms.get(server).primary(room.slot())!=room.slot()&&WorldRooms.get(server).joined(room.slot())))continue;
            BlockPos p=BlockPos.containing(room.x(),room.y(),room.z());
            if(level==null)continue;
            var known=loadedGates.computeIfAbsent(level,l->{java.util.Set<Integer> slots=new java.util.HashSet<>();for(Entity e:l.getAllEntities())if(e instanceof WorldGateEntity g)slots.add(g.slot());return slots;});
            if(known.contains(room.slot()))continue;
            if(!room.ready()||!WorldRooms.get(server).joined(room.slot()))WorldEntityTransfer.loaded(level,p);
            if(!level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(p)))continue;
            if(level.getEntitiesOfClass(WorldGateEntity.class,new AABB(p).inflate(2)).stream().anyMatch(g->g.slot()==room.slot()))continue;
            var gate=WorldRegistry.GATE.get().create(level);if(gate==null)continue;
            gate.setUUID(entryId(room.slot()));gate.setup(room.slot(),false,null);gate.setPos(room.x(),room.y(),room.z());gate.setYRot(room.yaw());
            if(room.ready())gate.complete();level.addFreshEntity(gate);
        }
    }
    @SubscribeEvent public static void travel(net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent e){
        if(e.getEntity().level().dimension().equals(DIMENSION)&&!transferring)e.setCanceled(true);
    }
    private static boolean forming(net.minecraft.world.entity.player.Player player){
        if(!(player instanceof ServerPlayer p)||!p.serverLevel().dimension().equals(DIMENSION)||!p.getPersistentData().contains(ROOM))return false;
        var room=WorldRooms.get(p.server).room(p.getPersistentData().getInt(ROOM));return room!=null&&(!room.ready()||WorldRooms.get(p.server).recalling(room.slot()));
    }
    // NeoForge rejects abstract event bases during subscriber registration.
    @SubscribeEvent public static void formingBlockInteraction(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event){
        if(forming(event.getEntity())||WorldRecall.frozen(event.getLevel(),event.getPos()))event.setCanceled(true);
    }
    @SubscribeEvent public static void formingEntityInteraction(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract event){
        if(forming(event.getEntity()))event.setCanceled(true);
    }
    @SubscribeEvent public static void formingEntityInteractionSpecific(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteractSpecific event){
        if(forming(event.getEntity()))event.setCanceled(true);
    }
    @SubscribeEvent public static void formingBreak(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent event){if(forming(event.getPlayer())||WorldRecall.frozen(event.getLevel(),event.getPos()))event.setCanceled(true);}
    @SubscribeEvent public static void formingPlace(net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent event){if((event.getEntity() instanceof net.minecraft.world.entity.player.Player p&&forming(p))||WorldRecall.frozen(event.getLevel(),event.getPos()))event.setCanceled(true);}
    @SubscribeEvent public static void bed(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock e){
        if(!e.getLevel().dimension().equals(DIMENSION))return;
        var block=e.getLevel().getBlockState(e.getPos()).getBlock();
        if(block instanceof net.minecraft.world.level.block.BedBlock || block instanceof net.minecraft.world.level.block.RespawnAnchorBlock)e.setCanceled(true);
    }
}
