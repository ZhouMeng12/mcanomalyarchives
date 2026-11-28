package net.mcreator.mcanomalyarchives.dialogue;

/** One-shot, eased acting beats in radians. Every gesture settles to neutral. */
public final class DialogueMotion {
    public record Pose(float headPitch,float headYaw,float headRoll,float bodyRoll,
                       float rightPitch,float rightRoll,float leftPitch,float leftRoll) {}
    public static final Pose NEUTRAL=new Pose(0,0,0,0,0,0,0,0);
    private static float smooth(float value){float x=Math.max(0,Math.min(1,value));return x*x*(3-2*x);}
    public static Pose sample(int pose,float ticks){
        float t=Math.max(0,ticks), beat=smooth(t/7)*smooth((64-t)/18);
        float quick=smooth(t/4)*smooth((36-t)/12);
        float nod=(float)Math.sin(Math.min(1,t/24)*Math.PI*2)*.18f*quick;
        return switch(pose){
            case 2 -> new Pose(nod,0,0,0,0,0,0,0);
            case 3 -> new Pose(-.05f*beat,.1f*beat,0,-.035f*beat,-.7f*beat,.22f*beat,-.15f*beat,0);
            case 4 -> new Pose(.1f*beat,0,0,0,-1.05f*beat,.06f*beat,-.42f*beat,-.08f*beat);
            case 5 -> new Pose(0,(float)Math.sin(Math.min(1,t/30)*Math.PI*2)*.22f*quick,0,0,0,0,0,0);
            case 6 -> new Pose(.3f*beat,-.12f*beat,0,.025f*beat,-.8f*beat,0,0,0);
            case 7 -> new Pose(.12f*beat,.22f*beat,-.12f*beat,.035f*beat,-1.65f*beat,-.18f*beat,0,0);
            case 8 -> new Pose(-.26f*beat,-.24f*beat,0,-.035f*beat,-1.25f*beat,.38f*beat,0,0);
            case 9 -> new Pose(-.05f*quick,0,0,0,-1.3f*quick,.12f*quick,-.25f*quick,0);
            case 10 -> new Pose(-.08f*beat,.1f*beat,.08f*beat,.045f*beat,-.48f*beat,.35f*beat,-.4f*beat,-.28f*beat);
            default -> NEUTRAL;
        };
    }
    /** Exact legacy sample lines only; edited or unknown text remains neutral. */
    public static int svanLine(String text){
        return switch(text){
            case "你好！", "问得好。", "好！" -> 2;
            case "它和普通的云长得一样，不过它专挑低处出现。" -> 8;
            case "据说它和一个新的维度有关哦！", "但你问到的，都只是碎片。" -> 7;
            case "砍一棵，种一棵，你就会平安无事。" -> 3;
            case "它确实很令人上瘾，但是你看太久会有不好的事发生。" -> 9;
            case "不过你不看也不行，它会哭" -> 10;
            default -> 1;
        };
    }
    private DialogueMotion(){}

}
