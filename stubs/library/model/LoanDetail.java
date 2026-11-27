package library.model;
import java.io.Serializable;
import java.time.LocalDate;
/** STUB của D: copyId final, returnDate null = chưa trả, phạt không âm. */
public class LoanDetail implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String copyId;
    private LocalDate returnDate;
    private ReturnCondition condition;
    private long fine;
    public LoanDetail(String copyId) {
        if (copyId == null || copyId.isBlank()) throw new IllegalArgumentException("Phải có mã bản sao");
        this.copyId = copyId;
    }
    public String getCopyId() { return copyId; }
    public LocalDate getReturnDate() { return returnDate; }
    public ReturnCondition getCondition() { return condition; }
    public long getFine() { return fine; }
    public boolean isReturned() { return returnDate != null; }
    public void markReturned(LocalDate date, ReturnCondition cond, long fine) {
        if (fine < 0) throw new IllegalArgumentException("Tiền phạt không được âm");
        this.returnDate = date; this.condition = cond; this.fine = fine;
    }
}
