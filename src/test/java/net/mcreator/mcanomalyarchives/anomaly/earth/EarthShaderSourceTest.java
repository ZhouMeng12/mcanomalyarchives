package net.mcreator.mcanomalyarchives.anomaly.earth;

import net.mcreator.mcanomalyarchives.client.earth.EarthShaderSource;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EarthShaderSourceTest {
    private static final String TERRAIN = "#version 150\n#moj_import <fog.glsl>\nvoid main() {\nvec3 pos = Position + ChunkOffset;\n gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);\nvertexDistance = fog_distance(pos, FogShape);\n}";
    @Test void patchesTerrainAfterModelViewAndBeforeProjection() {
        String patched = EarthShaderSource.patch(true, "minecraft:rendertype_solid", TERRAIN);
        assertTrue(patched.startsWith("#version 150\n#moj_import <fog.glsl>"));
        assertTrue(patched.contains("ProjMat * mcaEarthWarp(ModelViewMat * vec4(pos, 1.0))"));
        assertTrue(patched.indexOf("vec4 mcaEarthWarp") < patched.indexOf("void main()"));
        assertTrue(patched.contains("vertexDistance = fog_distance(pos, FogShape)"));
    }
    @Test void entityAndTerrainUseTheSameViewSpaceField() {
        String entity = TERRAIN.replace("vec4(pos, 1.0)", "vec4(Position, 1.0)");
        String patched = EarthShaderSource.patch(true, "rendertype_entity_cutout", entity);
        assertTrue(patched.contains("mcaEarthWarp(ModelViewMat * vec4(Position, 1.0))"));
        assertTrue(patched.contains("McaEarthUp"));
    }
    @Test void doesNotTouchFragmentsUnknownShadersOrGuiShaders() {
        assertEquals(TERRAIN, EarthShaderSource.patch(false, "rendertype_solid", TERRAIN));
        assertEquals(TERRAIN, EarthShaderSource.patch(true, "rendertype_gui", TERRAIN));
        assertEquals(TERRAIN, EarthShaderSource.patch(true, "anothermod:rendertype_solid", TERRAIN));
        assertEquals("void main() {}", EarthShaderSource.patch(true, "rendertype_solid", "void main() {}"));
    }
    @Test void patchIsIdempotentAcrossResourceReloads() {
        String once = EarthShaderSource.patch(true, "rendertype_translucent", TERRAIN);
        assertEquals(once, EarthShaderSource.patch(true, "rendertype_translucent", once));
    }
    @Test void postEffectUniformsAreDeclaredInShader() throws Exception {
        var path = java.nio.file.Path.of("src/main/resources/assets/mcanomalyarchives/shaders/program");
        String fragment = java.nio.file.Files.readString(path.resolve("earth.fsh"));
        var program = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(path.resolve("earth.json"))).getAsJsonObject();
        var declared = new java.util.HashSet<String>();
        var uniforms = java.util.regex.Pattern.compile("uniform\\s+\\w+\\s+([^;]+);").matcher(fragment);
        while (uniforms.find()) for (String name : uniforms.group(1).split(",")) declared.add(name.trim());
        for (var entry : program.getAsJsonArray("uniforms")) {
            String name = entry.getAsJsonObject().get("name").getAsString();
            // ProjMat belongs to Minecraft's blit vertex shader.
            if (!name.equals("ProjMat")) assertTrue(declared.contains(name), "Missing GLSL uniform: " + name);
        }
    }
    @Test void observerAndTerrainShareDisplacementAndFieldRadius() {
        String patched = EarthShaderSource.patch(true, "rendertype_solid", TERRAIN);
        assertTrue(patched.contains("mcaEarthDisplacement(viewPosition.xyz) - mcaEarthDisplacement(vec3(0.0))"));
        assertTrue(patched.contains("max(10.0, McaEarthRadius)"));
    }
}
