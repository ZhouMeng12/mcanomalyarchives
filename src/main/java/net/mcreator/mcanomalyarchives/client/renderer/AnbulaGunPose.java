package net.mcreator.mcanomalyarchives.client.renderer;
import java.lang.reflect.Method;
import java.util.Optional;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.model.geom.ModelPart;
import net.mcreator.mcanomalyarchives.compat.TaczCompat;
/** Invokes the gun pack's original third-person pose after the slim player model has finished. */
final class AnbulaGunPose {
    private static Method display, animation, hold, aim;
    private static boolean failed;
    static void apply(LivingEntity entity,ModelPart right,ModelPart left,ModelPart body,ModelPart head) {
        if(failed) return;
        try {
            if(display==null) {
                display=Class.forName("com.tacz.guns.api.TimelessAPI").getMethod("getGunDisplay",ItemStack.class);
                animation=Class.forName("com.tacz.guns.api.client.other.ThirdPersonManager").getMethod("getAnimation",String.class);
                Class<?> api=Class.forName("com.tacz.guns.api.client.other.IThirdPersonAnimation");
                hold=api.getMethod("animateGunHold",LivingEntity.class,ModelPart.class,ModelPart.class,ModelPart.class,ModelPart.class);
                aim=api.getMethod("animateGunAim",LivingEntity.class,ModelPart.class,ModelPart.class,ModelPart.class,ModelPart.class,float.class);
            }
            Object d=((Optional<?>)display.invoke(null,entity.getMainHandItem())).orElse(null);
            if(d==null) return;
            Object pose=animation.invoke(null,d.getClass().getMethod("getThirdPersonAnimation").invoke(d));
            if(pose==null) return;
            Object progress=TaczCompat.operator(entity,"getSynAimingProgress",new Class<?>[0]);
            float a=progress instanceof Number n?n.floatValue():0;
            if(a>0) aim.invoke(pose,entity,right,left,body,head,a);
            else hold.invoke(pose,entity,right,left,body,head);
            if(entity.getMainArm()==HumanoidArm.LEFT) {
                float x=right.xRot,y=right.yRot,z=right.zRot;
                right.xRot=left.xRot; right.yRot=-left.yRot; right.zRot=-left.zRot;
                left.xRot=x; left.yRot=-y; left.zRot=-z;
            }
        } catch(ReflectiveOperationException | LinkageError ex) {
            failed=true;
            org.slf4j.LoggerFactory.getLogger(AnbulaGunPose.class).warn("TACZ third person pose bridge unavailable",ex);
        }
    }
}
