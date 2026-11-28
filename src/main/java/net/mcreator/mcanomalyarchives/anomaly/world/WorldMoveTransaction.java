package net.mcreator.mcanomalyarchives.anomaly.world;

/** The journal is prepared before this runs. A destination must be verified before the source can be erased. */
public final class WorldMoveTransaction {
    public interface Cell {
        boolean sourceMatches(); boolean sourceEmpty(); boolean targetMatches(); boolean targetEmpty();
        void copy(); void erase();
    }
    public static boolean apply(Cell cell){
        if(cell.sourceEmpty()){
            // Source removal persisted but target did not: reconstruct from the write-ahead record.
            if(cell.targetEmpty())cell.copy();
            return !cell.targetEmpty(); // An already moved machine may have ticked; never overwrite it on replay.
        }
        if(!cell.sourceMatches())return false;
        if(!cell.targetMatches()){
            if(!cell.targetEmpty())return false;
            cell.copy();
        }
        if(!cell.targetMatches())return false;
        cell.erase();return cell.sourceEmpty();
    }
    private WorldMoveTransaction(){}
}
