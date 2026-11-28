package net.mcreator.mcanomalyarchives.anomaly.poppy;

import java.util.List;

/** Fixed compositions on a 1280 x 720 reference canvas; cuts never interpolate scale. */
public final class PoppyScareSequence {
    public static final float WARNING_CUT = 6f / 35f;
    public enum Stage { NONE, MOUTH, WARNINGS }
    public record Card(int x, int y, int size) {}
    public static final List<Card> CARDS = List.of(new Card(74,-84,412),new Card(28,244,618),new Card(705,83,538));
    public record Warning(Card card, int tick) {}
    // Measured from the reference mouth cut: small left, upper right, lower right,
    // then large right, followed by the two left cards. No size interpolation.
    public static final List<Warning> WARNINGS = List.of(
        new Warning(new Card(408,226,204),3),
        new Warning(new Card(548,166,264),4),
        new Warning(new Card(578,330,210),6),
        new Warning(new Card(705,83,538),6),
        new Warning(new Card(74,-84,412),10),
        new Warning(new Card(28,244,618),10));
    public static List<Card> visibleCards(float progress) {
        float ticks = progress * 35f;
        return WARNINGS.stream().filter(w -> ticks + .001f >= w.tick()).map(Warning::card).toList();
    }
    private PoppyScareSequence() {}
    public static Stage stage(float progress) {
        return !(progress > 0) ? Stage.NONE : progress < WARNING_CUT ? Stage.MOUTH : Stage.WARNINGS;
    }
    public static int glitchColor(int x,int y) {
        int hash=(x*73856093)^(y*19349663)^150003;
        hash^=hash>>>13;
        return switch(Math.floorMod(hash,16)) {
            case 0,1,2 -> 0xff0a0806;
            case 3,4,5 -> 0xffef1d09;
            case 6 -> 0xffc6b57c;
            case 7 -> 0xfff5e64c;
            case 8 -> 0xff6d7564;
            default -> 0xfffffff2;
        };
    }
}
