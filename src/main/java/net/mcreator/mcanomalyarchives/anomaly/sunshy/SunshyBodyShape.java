package net.mcreator.mcanomalyarchives.anomaly.sunshy;

/** Proportions sampled from the human-shaped victims in the original footage. Head stays cubic. */
public record SunshyBodyShape(float torsoWidth,float torsoLength,float limbWidth,float armLength,float legLength) {
    public static SunshyBodyShape at(int stage){
        float s=Math.max(0,Math.min(3,stage))/3f;
        return new SunshyBodyShape(1-.32f*s,1+.12f*s,1-.42f*s,1+.35f*s,1+.65f*s);
    }
    public float footLift(){return .75f*(torsoLength-1)+.75f*(legLength-1);}
}
