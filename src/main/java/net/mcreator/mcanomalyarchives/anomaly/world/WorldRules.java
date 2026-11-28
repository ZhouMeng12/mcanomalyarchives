package net.mcreator.mcanomalyarchives.anomaly.world;

/** Black-hole timing, spherical addressing and bounded work, shared by rendering and transfer. */
public final class WorldRules {
    public static final int WARNING=160, EXPAND=400, HOLD=20, CONTRACT=8;
    public static final int FORM_TICKS=WARNING+EXPAND+HOLD+CONTRACT;
    public static final int RADIUS=64, FLOOR_Y=128, SPACING=1024, COOLDOWN=80;
    public static final int SCAN_BUDGET=8192, MOVE_BUDGET=1536;
    private WorldRules(){}
    public static int centerX(int slot){if(slot<0||slot>=10000)throw new IllegalArgumentException("Invalid world slot");return slot%100*SPACING;}
    public static int centerZ(int slot){centerX(slot);return slot/100*SPACING;}
    public static float smooth(float f){f=Math.clamp(f,0,1);return f*f*(3-2*f);}
    public static float radius(float age){
        if(age<WARNING)return .08f+.52f*smooth(age/WARNING);
        if(age<WARNING+EXPAND)return .6f+(RADIUS-.6f)*(age-WARNING)/EXPAND;
        if(age<WARNING+EXPAND+HOLD)return RADIUS;
        return RADIUS-(RADIUS-.5f)*smooth((age-WARNING-EXPAND-HOLD)/CONTRACT);
    }
    public static int captureRadius(int age){return age<WARNING?0:Math.min(RADIUS,(int)radius(Math.min(age,WARNING+EXPAND)));}
    public static boolean ready(int age,boolean moved){return age>=FORM_TICKS&&moved;}
    public static boolean outside(double x,double y,double z,int slot){return Math.abs(x-centerX(slot))>RADIUS+40||Math.abs(z-centerZ(slot))>RADIUS+40||y<16||y>240;}
    public static boolean inside(int x,int y,int z,int radius){return x*x+y*y+z*z<=radius*radius;}
    public static int pack(int x,int y,int z){return (x+RADIUS)<<16|(y+RADIUS)<<8|z+RADIUS;}
    public static int x(int p){return (p>>>16&255)-RADIUS;}
    public static int y(int p){return (p>>>8&255)-RADIUS;}
    public static int z(int p){return (p&255)-RADIUS;}
    public static int shell(int p){int x=x(p),y=y(p),z=z(p);return (int)Math.ceil(Math.sqrt(x*x+y*y+z*z));}
    /** Bucketed by radius: no million-object sort and no re-scan of previously swallowed terrain. */
    public static int[] sphere(){return Sphere.OFFSETS;}
    private static final class Sphere {
        static final int[] OFFSETS=create();
        static int[] create(){
            int[] counts=new int[RADIUS+1];
            for(int x=-RADIUS;x<=RADIUS;x++)for(int y=-RADIUS;y<=RADIUS;y++)for(int z=-RADIUS;z<=RADIUS;z++)if(inside(x,y,z,RADIUS))counts[shell(pack(x,y,z))]++;
            int[] next=new int[RADIUS+1];int total=0;for(int r=0;r<=RADIUS;r++){next[r]=total;total+=counts[r];}
            int[] result=new int[total];
            for(int x=-RADIUS;x<=RADIUS;x++)for(int y=-RADIUS;y<=RADIUS;y++)for(int z=-RADIUS;z<=RADIUS;z++)if(inside(x,y,z,RADIUS)){int p=pack(x,y,z);result[next[shell(p)]++]=p;}
            return result;
        }
    }
}
