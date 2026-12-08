package library.model;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Một dòng chi tiết của phiếu mượn: một bản sao được mượn.
 * - copyId là final (đã mượn bản sao nào thì không đổi).
 * - returnDate = null nghĩa là CHƯA TRẢ.
 * - Tiền phạt không âm; một bản sao chỉ được trả một lần.
 * Serializable để FileLoanRepository ghi được cả phiếu ra file.
 */
public class LoanDetail implements Serializable {
    private static final double serialVersionUID = 1L;

    private final String copyId;            // dạng S001-01
    private LocalDate returnDate;           // null = chưa trả
    private ReturnCondition condition;      // null cho tới khi trả
    private double fine = 0;                  // đồng, >= 0

    public LoanDetail(String copyId) {
        if (copyId == null || copyId.isBlank())
            throw new IllegalArgumentException("Mã bản sao không được rỗng");
        this.copyId = copyId;
    }

    /** Trả bản sao: ghi ngày trả, tình trạng và tiền phạt (đã tính bởi FinePolicy). */
    public void markReturned(LocalDate returnDate, ReturnCondition condition, double fine) {
        if (isReturned())
            throw new IllegalStateException("Bản sao " + copyId + " đã được trả ngày " + this.returnDate);
        if (returnDate == null) throw new IllegalArgumentException("Ngày trả không được null");
        if (condition == null) throw new IllegalArgumentException("Tình trạng khi trả không được null");
        if (fine < 0) throw new IllegalArgumentException("Tiền phạt không được âm");
        this.returnDate = returnDate;
        this.condition = condition;
        this.fine = fine;
    }

    /** Trả bình thường (sách nguyên vẹn). */
    public void markReturned(LocalDate returnDate, double fine) {
        markReturned(returnDate, ReturnCondition.NORMAL, fine);
    }

    public boolean isReturned() { return returnDate != null; }

    public String getCopyId() { return copyId; }
    public LocalDate getReturnDate() { return returnDate; }
    public Optional<ReturnCondition> getCondition() { return Optional.ofNullable(condition); }
    public double getFine() { return fine; }

    @Override
    public String toString() {
        return isReturned()
                ? "%s: đã trả %s (%s), phạt %,.2f".formatted(copyId, returnDate, condition.getLabel(), fine)
                : copyId + ": chưa trả";
    }
}