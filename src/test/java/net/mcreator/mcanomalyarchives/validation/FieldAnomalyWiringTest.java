package net.mcreator.mcanomalyarchives.validation;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import java.util.*;
import com.google.gson.*;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.*;

/** Check real game bytecode and generated resources without starting a client. */
class FieldAnomalyWiringTest {
    @Test void sunflowerTransparencyAndHeightMatchVanillaGeometry() throws Exception {
        Path root=Path.of("src/main/resources/assets/mcanomalyarchives/models/block");
        for(String half:List.of("upper","lower")){
            var model=JsonParser.parseString(Files.readString(root.resolve("sunshy_"+half+".json"))).getAsJsonObject();
            assertEquals("minecraft:cutout",model.get("render_type").getAsString());
        }
        var upper=JsonParser.parseString(Files.readString(root.resolve("sunshy_upper.json"))).getAsJsonObject();
        var flower=upper.getAsJsonArray("elements").get(2).getAsJsonObject();
        assertEquals(JsonParser.parseString("[9.6,-1,1]"),flower.get("from"));
        assertEquals(JsonParser.parseString("[9.6,15,15]"),flower.get("to"));
        assertEquals("z",flower.getAsJsonObject("rotation").get("axis").getAsString());
        assertEquals(22.5,flower.getAsJsonObject("rotation").get("angle").getAsDouble());
        // Explicit full UVs preserve the transparent margin; no stretched crop changes flower height.
        for(var face:flower.getAsJsonObject("faces").entrySet())
            assertEquals(JsonParser.parseString("[0,0,16,16]"),face.getValue().getAsJsonObject().get("uv"));
    }
    @Test void photophobiaPostPassUsesScratchColorTargetAndHasItsUniforms() throws Exception {
        Path root=Path.of("src/main/resources/assets/mcanomalyarchives/shaders");
        var chain=JsonParser.parseString(Files.readString(root.resolve("post/sunshy.json"))).getAsJsonObject();
        var pass=chain.getAsJsonArray("passes").get(0).getAsJsonObject();
        assertEquals("sunshy_swap",pass.get("outtarget").getAsString());
        assertEquals("minecraft:main",pass.get("intarget").getAsString());
        var program=JsonParser.parseString(Files.readString(root.resolve("program/sunshy.json"))).getAsJsonObject();
        String fragment=Files.readString(root.resolve("program/sunshy.fsh"));
        for(String name:List.of("Influence","Time","OutSize")){
            assertTrue(program.getAsJsonArray("uniforms").asList().stream().anyMatch(u->u.getAsJsonObject().get("name").getAsString().equals(name)));
            assertTrue(fragment.contains(name));
        }
    }
    @Test void bodyDeformationTargetIsInsideAnExistingEntityPoseScope() throws Exception {
        String descriptor="(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V";
        int[] pushes={0},pops={0},animationCalls={0};
        try(var stream=getClass().getClassLoader().getResourceAsStream("net/minecraft/client/renderer/entity/LivingEntityRenderer.class")){
            assertNotNull(stream);new ClassReader(stream).accept(new ClassVisitor(Opcodes.ASM9){
                @Override public MethodVisitor visitMethod(int access,String name,String desc,String sig,String[] ex){
                    if(!name.equals("render")||!desc.equals(descriptor))return null;
                    return new MethodVisitor(Opcodes.ASM9){@Override public void visitMethodInsn(int op,String owner,String name,String d,boolean itf){
                        if(owner.equals("com/mojang/blaze3d/vertex/PoseStack")){if(name.equals("pushPose"))pushes[0]++;if(name.equals("popPose"))pops[0]++;}
                        if(owner.equals("net/minecraft/client/model/EntityModel")&&name.equals("setupAnim")&&d.equals("(Lnet/minecraft/world/entity/Entity;FFFFF)V"))animationCalls[0]++;
                    }};
                }
            },0);
        }
        assertEquals(1,pushes[0]);assertEquals(1,pops[0]);assertEquals(1,animationCalls[0],"Rigid posture must attach after the real model animation call");
        var config=JsonParser.parseString(Files.readString(Path.of("src/main/resources/mcanomalyarchives.mixins.json"))).getAsJsonObject();
        assertTrue(config.getAsJsonArray("client").asList().stream().anyMatch(v->v.getAsString().equals("SunshyBodyMixin")));
        assertFalse(config.getAsJsonArray("mixins").asList().stream().anyMatch(v->v.getAsString().equals("SunshyBodyMixin")));
    }
    @Test void bothPlantHalvesHaveAllOrientationsAndDormancySharesGeometry() throws Exception {
        Path root=Path.of("src/main/resources/assets/mcanomalyarchives");
        var variants=JsonParser.parseString(Files.readString(root.resolve("blockstates/sunshy.json"))).getAsJsonObject().getAsJsonObject("variants");
        for(String half:List.of("lower","upper"))for(String face:List.of("north","east","south","west")) for(boolean dormant:List.of(false,true)){
            var model=variants.getAsJsonObject("half="+half+",facing="+face+",dormant="+dormant).get("model").getAsString().split(":")[1];
            assertTrue(Files.exists(root.resolve("models/"+model+".json")));
        }
    }
    @Test void codexExtensionKeepsExistingSaveBitPositions(){
        var entries=net.mcreator.mcanomalyarchives.codex.AnomalyCodex.ENTRIES;
        assertEquals("UO-012",entries.get(11).id());assertEquals("UO-014",entries.get(12).id());assertEquals("UD-002-2",entries.get(13).id());
        assertEquals(14,entries.size());
    }
    @Test void translationsCoverNewItemsAndDiscoveriesInBothLanguages() throws Exception {
        for(String lang:List.of("zh_cn","en_us")){
            var json=JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/mcanomalyarchives/lang/"+lang+".json"))).getAsJsonObject();
            for(String key:List.of("block.mcanomalyarchives.sunshy","entity.mcanomalyarchives.blue_horse","item.mcanomalyarchives.blue_horse_meat","entity.mcanomalyarchives.poppy_corpse","codex.mcanomalyarchives.note.poppy_bloom"))assertTrue(json.has(key),lang+":"+key);
        }
    }
}
