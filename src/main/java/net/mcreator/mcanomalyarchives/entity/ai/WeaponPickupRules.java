package net.mcreator.mcanomalyarchives.entity.ai;
/** Shared dry-run/mutation decision: a full inventory accepts only a strictly better same-type weapon. */
public final class WeaponPickupRules {
    private WeaponPickupRules() {}
    public static int upgradeSlot(boolean[] sameType,double[] scores,double candidate) {
        int best=-1; double worst=Double.POSITIVE_INFINITY;
        for(int i=0;i<scores.length;i++) if(sameType[i] && candidate>scores[i] && scores[i]<worst) { best=i; worst=scores[i]; }
        return best;
    }
}
