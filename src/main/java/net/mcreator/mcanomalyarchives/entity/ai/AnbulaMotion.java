package net.mcreator.mcanomalyarchives.entity.ai;
/** Pure pose envelope shared by renderer and regression tests. Angles are radians. */
public final class AnbulaMotion {
    private AnbulaMotion() {}
    public record Pose(float lean, float twist, float arm, float armRoll, float crouch, float prone) {}
    public static float smooth(float x) { x=Math.max(0,Math.min(1,x)); return x*x*(3-2*x); }
    public static Pose sample(int action,float tick) {
        tick=Math.max(0,tick);
        if(action>=1 && action<=6 && tick >= (action<=3?AnbulaMeleeTiming.duration(action):12)) return new Pose(0,0,0,0,0,0);
        float lean=0,twist=0,arm=0,roll=0,crouch=0,prone=0;
        if(action>=1 && action<=3) {
            float hit=AnbulaMeleeTiming.impact(action), end=AnbulaMeleeTiming.duration(action);
            float wind=smooth(tick/(hit-2)), strike=smooth((tick-hit+2)/2), recover=smooth((tick-hit)/(end-hit));
            float weight=1-recover, side=action==2?-1:1;
            twist=side*(.45f*wind-.85f*strike)*weight;
            arm=(-1.9f*wind+2.5f*strike)*weight;
            roll=side*.65f*wind*weight;
            lean=(.08f*wind+.25f*strike)*weight;
        } else if(action>=4 && action<=6) {
            float w=smooth(tick/3)*(1-smooth((tick-8)/4));
            lean=action==6?-.22f*w:.22f*w;
            twist=(action==4?1:action==5?-1:0)*.35f*w;
            crouch=2*w; arm=-.5f*w;
        } else if(action==7) { lean=.4f*smooth(tick/8); arm=-.35f; crouch=1; }
        else if(action==8) { lean=.12f; arm=-2.5f; crouch=1.5f; }
        else if(action==9) { float w=1-smooth(tick/12); lean=.45f*w; crouch=3*w; arm=.5f*w; }
        else if(action==10) { prone=smooth((tick-6)/16); crouch=3*smooth(tick/7)*(1-prone); arm=-1.2f*smooth(tick/8)*(1-smooth((tick-14)/8)); }
        else if(action==11) { prone=1; lean=(float)Math.sin(tick*.07)*.008f; }
        else if(action==13) { float w=(float)Math.sin(Math.PI*Math.min(1,tick/10)); lean=.2f*w; crouch=w; }
        else if(action==12) { prone=1-smooth(tick/32); crouch=3*(float)Math.sin(Math.PI*Math.min(1,tick/32)); arm=-1.2f*(float)Math.sin(Math.PI*Math.min(1,tick/32)); }
        return new Pose(lean,twist,arm,roll,crouch,prone);
    }
}
