package library.model;

/** STUB của B/A (nhãn theo README mục 4). */
public enum CopyStatus {
    AVAILABLE("Sẵn sàng"), BORROWED("Đang mượn"), DAMAGED("Hư hỏng"), LOST("Mất");

    private final String label;
    CopyStatus(String label) { this.label = label; }
    public String getLabel() { return label; }
    @Override public String toString() { return label; }
}
