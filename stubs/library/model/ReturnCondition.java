package library.model;
/** STUB của D. */
public enum ReturnCondition {
    NORMAL("Bình thường"), DAMAGED("Hư hỏng"), LOST("Mất");
    private final String label;
    ReturnCondition(String l) { label = l; }
    public String getLabel() { return label; }
    @Override public String toString() { return label; }
}
