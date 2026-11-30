package library.model;

import java.io.Serializable;

/** STUB của A. */
public class BookCopy implements Identifiable<String>, Serializable {
    private static final long serialVersionUID = 1L;
    private final String id;
    private final String bookId;
    private CopyStatus status = CopyStatus.AVAILABLE;

    public BookCopy(String id, String bookId) {
        this.id = id;
        this.bookId = bookId;
    }

    @Override public String getId() { return id; }
    public String getBookId() { return bookId; }
    public CopyStatus getStatus() { return status; }
    public void setStatus(CopyStatus status) {
        if (status == null) throw new IllegalArgumentException("Trạng thái bản sao không được để trống");
        this.status = status;
    }
}
