package net.mcreator.mcanomalyarchives.entity.ai;
/** Rigid upper-body transform about the pelvis, in model pixels (Y points down). */
public final class AnbulaPoseRig {
    private AnbulaPoseRig() {}
    public record Point(float x,float y,float z) {}
    public static Point aroundHip(float x,float y,float z,float lean,float twist,float crouch) {
        double cx=Math.cos(lean),sx=Math.sin(lean),cy=Math.cos(twist),sy=Math.sin(twist);
        double py=(y-12)*cx-z*sx, pz=(y-12)*sx+z*cx;
        return new Point((float)(x*cy+pz*sy),(float)(12+py+crouch),(float)(-x*sy+pz*cy));
    }
    public static int handedness(boolean left) { return left?-1:1; }
}
