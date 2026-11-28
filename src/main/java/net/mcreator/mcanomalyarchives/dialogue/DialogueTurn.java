package net.mcreator.mcanomalyarchives.dialogue;

/** Identity and one-shot input gate shared by the runtime and tests. */
public final class DialogueTurn {
    public enum Kind { LINE, CHOICE, WAIT, CLOSED }
    private int revision;
    private Kind kind = Kind.WAIT;
    private int options;
    public int show(Kind kind, int options) { this.kind = kind; this.options = options; return ++revision; }
    public int revision() { return revision; }
    public Kind kind() { return kind; }
    public boolean accept(int revision, int choice) {
        if (this.revision != revision || (kind != Kind.LINE && kind != Kind.CHOICE)) return false;
        if (kind == Kind.LINE ? choice != -1 : choice < 0 || choice >= options) return false;
        kind = Kind.WAIT;
        return true;
    }
    public void close() { kind = Kind.CLOSED; revision++; }
}
