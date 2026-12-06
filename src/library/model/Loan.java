package library.model;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import library.exception.DuplicateIdException;

/**
 * Phiếu mượn: một phiếu có nhiều bản sao, mỗi bản sao là một LoanDetail.
 * Bước 1 (OOP): kiểm tra dữ liệu ngay trong lớp, không để phiếu sai tồn tại.
 * Implements Serializable để Bước 5 (FileLoanRepository) ghi được ra file.
 */
public class Loan implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String id;              // dạng PM20261025-001
    private final String readerId;        // dạng DG001
    private final LocalDate borrowDate;
    private LocalDate dueDate;
    private LoanStatus status = LoanStatus.BORROWING;
    private boolean extended = false;     // BR-05: gia hạn tối đa một lần
    private final List<LoanDetail> details = new ArrayList<>();

    /**
     * @param copyIds mã các bản sao mượn trong phiếu (ít nhất 1, không trùng)
     * @throws IllegalArgumentException nếu dữ liệu không hợp lệ (hạn trả phải sau ngày mượn,...)
     */
    public Loan(String id, String readerId, LocalDate borrowDate, LocalDate dueDate, List<String> copyIds) {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("Mã phiếu không được rỗng");
        if (readerId == null || readerId.isBlank()) throw new IllegalArgumentException("Mã độc giả không được rỗng");
        if (borrowDate == null) throw new IllegalArgumentException("Ngày mượn không được null");
        checkDueDate(borrowDate, dueDate);
        if (copyIds == null || copyIds.isEmpty())
            throw new IllegalArgumentException("Phiếu mượn phải có ít nhất 1 bản sao");
        if (new HashSet<>(copyIds).size() != copyIds.size())
            throw new IllegalArgumentException("Phiếu mượn có mã bản sao bị trùng");

        this.id = id;
        this.readerId = readerId;
        this.borrowDate = borrowDate;
        this.dueDate = dueDate;
        for (String copyId : copyIds) details.add(new LoanDetail(copyId));
    }

    private static void checkDueDate(LocalDate borrowDate, LocalDate dueDate) {
        if (dueDate == null || !dueDate.isAfter(borrowDate))
            throw new IllegalArgumentException("Hạn trả phải sau ngày mượn");
    }

    // ---------- nghiệp vụ của chính phiếu ----------

    /** Số cuốn chưa trả (dòng chi tiết có returnDate = null). */
    public int notReturnedCount() {
        return (int) details.stream().filter(d -> !d.isReturned()).count();
    }

    /** Tổng tiền phạt của tất cả dòng chi tiết. */
    public long totalFine() {
        return details.stream().mapToLong(LoanDetail::getFine).sum();
    }

    /** Tìm dòng chi tiết theo mã bản sao. */
    public Optional<LoanDetail> detail(String copyId) {
        return details.stream().filter(d -> d.getCopyId().equals(copyId)).findFirst();
    }

    // ---------- getter / setter ----------

    public String getId() { return id; }
    public String getReaderId() { return readerId; }
    public LocalDate getBorrowDate() { return borrowDate; }
    public LocalDate getDueDate() { return dueDate; }

    public void setDueDate(LocalDate dueDate) {
        checkDueDate(borrowDate, dueDate);
        this.dueDate = dueDate;
    }

    public LoanStatus getStatus() { return status; }

    public void setStatus(LoanStatus status) {
        if (status == null) throw new IllegalArgumentException("Trạng thái không được null");
        this.status = status;
    }

    public boolean isExtended() { return extended; }
    public void setExtended(boolean extended) { this.extended = extended; }

    /** Danh sách chỉ đọc; muốn đổi dữ liệu dùng các phương thức của LoanDetail. */
    public List<LoanDetail> getDetails() { return Collections.unmodifiableList(details); }

    @Override
    public String toString() {
        return "%s | %s | %s -> %s | %s | còn %d cuốn".formatted(
                id, readerId, borrowDate, dueDate, status.getLabel(), notReturnedCount());
    }
}
