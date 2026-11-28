package net.mcreator.mcanomalyarchives.entity.ai;
/** Detect a frozen native operation, not a normally progressing long reload. */
public final class AnbulaGunProgress {
    private String state="";
    private long token;
    private int lastProgress;
    public boolean stalled(String next,long progress,int now) { return stalled(next,progress,now,100); }
    public boolean stalled(String next,long progress,int now,int timeout) {
        if(!state.equals(next) || token!=progress) { state=next; token=progress; lastProgress=now; return false; }
        if(now-lastProgress<timeout) return false;
        lastProgress=now;
        return true;
    }
    public void clear(int now) { state=""; lastProgress=now; }
}
