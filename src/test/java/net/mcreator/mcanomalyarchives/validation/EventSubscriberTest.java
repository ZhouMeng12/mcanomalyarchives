package net.mcreator.mcanomalyarchives.validation;

import static org.junit.jupiter.api.Assertions.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.*;

/** Inspect bytecode without booting Minecraft: the bus rejects abstract event parameters at startup. */
class EventSubscriberTest {
    private static boolean abstractEvent(String name) throws IOException {
        try(var stream=EventSubscriberTest.class.getClassLoader().getResourceAsStream(name+".class")){
            assertNotNull(stream,"Missing event class: "+name);
            return (new ClassReader(stream).getAccess()&Opcodes.ACC_ABSTRACT)!=0;
        }
    }
    @Test void regressionFixtureDistinguishesBaseFromConcreteInteraction() throws Exception {
        assertTrue(abstractEvent("net/neoforged/neoforge/event/entity/player/PlayerInteractEvent"));
        for(String subtype:List.of("RightClickBlock","EntityInteract","EntityInteractSpecific"))
            assertFalse(abstractEvent("net/neoforged/neoforge/event/entity/player/PlayerInteractEvent$"+subtype));
    }
    @Test void everyAnnotatedListenerUsesAConcreteEvent() throws Exception {
        List<String> failures=new ArrayList<>();int[] count={0};
        try(var paths=Files.walk(Path.of("build/classes/java/main/net/mcreator/mcanomalyarchives"))){
            for(Path path:paths.filter(p->p.toString().endsWith(".class")).toList()){
                new ClassReader(Files.readAllBytes(path)).accept(new ClassVisitor(Opcodes.ASM9){
                    @Override public MethodVisitor visitMethod(int access,String name,String descriptor,String signature,String[] exceptions){
                        return new MethodVisitor(Opcodes.ASM9){
                            @Override public AnnotationVisitor visitAnnotation(String annotation,boolean visible){
                                if(annotation.equals("Lnet/neoforged/bus/api/SubscribeEvent;")){
                                    count[0]++;Type[] parameters=Type.getArgumentTypes(descriptor);
                                    if(parameters.length!=1)failures.add(path+"#"+name+": expected one event");
                                    else try{if(abstractEvent(parameters[0].getInternalName()))failures.add(path+"#"+name+": abstract "+parameters[0].getClassName());}
                                    catch(IOException e){throw new UncheckedIOException(e);}
                                }
                                return null;
                            }
                        };
                    }
                },ClassReader.SKIP_CODE|ClassReader.SKIP_DEBUG|ClassReader.SKIP_FRAMES);
            }
        }
        assertTrue(count[0]>100,"The scan must cover the actual compiled mod");
        assertEquals(List.of(),failures,String.join("\n",failures));
    }
}
