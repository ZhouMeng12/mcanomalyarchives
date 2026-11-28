package net.mcreator.mcanomalyarchives.client.dialogue;

import com.google.gson.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.fml.loading.FMLPaths;

/** Local preferences and read markers; story hashes invalidate edited script lines. */
final class ConversationSettings {
    static int speed=24;
    static boolean camera=true, unread=false;
    private static boolean loaded;
    private static final LinkedHashSet<String> read=new LinkedHashSet<>();
    private static final Path file=FMLPaths.CONFIGDIR.get().resolve("mcanomalyarchives-dialogue.json");
    static void load(){
        if(loaded)return;loaded=true;
        try {
            if(!Files.exists(file))return;
            JsonObject json=JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            if(json.has("speed")){int n=json.get("speed").getAsInt();speed=n==0||n==48?n:24;}
            if(json.has("camera"))camera=json.get("camera").getAsBoolean();
            if(json.has("unread"))unread=json.get("unread").getAsBoolean();
            if(json.has("read"))for(JsonElement entry:json.getAsJsonArray("read")){read.add(entry.getAsString());trim();}
        }catch(Exception e){net.mcreator.mcanomalyarchives.McanomalyarchivesMod.LOGGER.warn("Cannot read dialogue preferences",e);}
    }
    private static String key(String line){
        Minecraft mc=Minecraft.getInstance();String scope="local";
        if(mc.getSingleplayerServer()!=null)scope=mc.getSingleplayerServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().toString();
        else if(mc.getCurrentServer()!=null)scope=mc.getCurrentServer().ip;
        return UUID.nameUUIDFromBytes((scope+"|"+line).getBytes(StandardCharsets.UTF_8)).toString();
    }
    static boolean seen(String line){return !line.isEmpty() && read.contains(key(line));}
    static void mark(String line){if(!line.isEmpty()){read.add(key(line));trim();}}
    private static void trim(){while(read.size()>5000)read.remove(read.iterator().next());}
    static void save(){
        if(!loaded)return;
        try {
            JsonObject json=new JsonObject();json.addProperty("speed",speed);json.addProperty("camera",camera);json.addProperty("unread",unread);
            JsonArray entries=new JsonArray();read.forEach(entries::add);json.add("read",entries);
            Files.createDirectories(file.getParent());Path tmp=file.resolveSibling(file.getFileName()+".tmp");
            Files.writeString(tmp,new GsonBuilder().setPrettyPrinting().create().toJson(json));
            Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);
        }catch(Exception e){net.mcreator.mcanomalyarchives.McanomalyarchivesMod.LOGGER.warn("Cannot save dialogue preferences",e);}
    }
    static void reset(){loaded=false;read.clear();speed=24;camera=true;unread=false;}
}
