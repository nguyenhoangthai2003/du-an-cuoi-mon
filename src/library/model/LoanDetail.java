package library.model;

import java.io.Serializable;
import java.time.LocalDate;

/**
 * Một dòng chi tiết của phiếu mượn: một bản sao được mượn (đặc tả mục 9.2).
 * - copyId là final (đã mượn bản sao nào thì không đổi).
 * - returnDate = null nghĩa là CHƯA TRẢ.
 * - Tiền phạt không âm (double theo đặc tả); returnDate, condition, fine chỉ đổi qua markReturned.
 * Serializable để FileLoanRepository ghi được cả phiếu ra file.
 */
public class LoanDetail implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String copyId;            // dạng S001-01
    private LocalDate returnDate;           // null = chưa trả
    private ReturnCondition condition;      // null cho tới khi trả
    private double fine;                    // đồng, >= 0

    /** Constructor theo đặc tả; dùng khi nạp lại dữ liệu từ file / CSDL. */
    public LoanDetail(String copyId, LocalDate returnDate, ReturnCondition condition, double fine) {
        if (copyId == null || copyId.isBlank())
            throw new IllegalArgumentException("Thiếu mã bản sao");
        checkFine(fine);
        this.copyId = copyId;
        this.returnDate = returnDate;
        this.condition = condition;
        this.fine = fine;
    }

    /** Dòng mới khi lập phiếu: chưa trả, chưa phạt. */
    public LoanDetail(String copyId) {
        this(copyId, null, null, 0);
    }

    /** Trả bản sao: ghi ngày trả, tình trạng và tiền phạt (đã tính bởi FinePolicy). */
    public void markReturned(LocalDate returnDate, ReturnCondition condition, double fine) {
        if (isReturned())
            throw new IllegalStateException("Bản sao " + copyId + " đã được trả ngày " + this.returnDate);
        if (returnDate == null) throw new IllegalArgumentException("Ngày trả không được null");
        if (condition == null) throw new IllegalArgumentException("Tình trạng khi trả không được null");
        checkFine(fine);
        this.returnDate = returnDate;
        this.condition = condition;
        this.fine = fine;
    }

    /** Trả bình thường (sách nguyên vẹn). */
    public void markReturned(LocalDate returnDate, double fine) {
        markReturned(returnDate, ReturnCondition.NORMAL, fine);
    }

    private static void checkFine(double fine) {
        if (fine < 0) throw new IllegalArgumentException("Tiền phạt không âm");
    }

    public boolean isReturned() { return returnDate != null; }

    public String getCopyId() { return copyId; }
    public LocalDate getReturnDate() { return returnDate; }
    public ReturnCondition getCondition() { return condition; }
    public double getFine() { return fine; }

    @Override
    public String toString() {
        return isReturned()
                ? "%s: đã trả %s (%s), phạt %,.0f".formatted(copyId, returnDate, condition.getLabel(), fine)
                : copyId + ": chưa trả";
    }
}
