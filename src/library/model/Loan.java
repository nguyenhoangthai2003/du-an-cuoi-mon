package library.model;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Phiếu mượn: một phiếu gồm nhiều dòng chi tiết (mỗi dòng là một bản sao).
 * id, readerId, borrowDate không có setter. Dòng chi tiết không tồn tại độc lập.
 */
public class Loan implements Identifiable<String>, Serializable {
    private static final long serialVersionUID = 1L;
    private static final Pattern ID_PATTERN = Pattern.compile("PM\\d{8}-\\d{3}");
    private static final Pattern READER_PATTERN = Pattern.compile("DG\\d{3}");

    private final String id;
    private final String readerId;
    private final LocalDate borrowDate;
    private LocalDate dueDate;
    private boolean extended;
    private LoanStatus status;
    private final List<LoanDetail> details = new ArrayList<>();

    public Loan(String id, String readerId, LocalDate borrowDate,
                LocalDate dueDate, List<String> copyIds) {
        if (id == null || !ID_PATTERN.matcher(id).matches()) {
            throw new IllegalArgumentException(
                    "Mã phiếu mượn phải có dạng PM + yyyyMMdd + '-' + 3 chữ số, ví dụ PM20261025-001");
        }
        if (readerId == null || !READER_PATTERN.matcher(readerId).matches()) {
            throw new IllegalArgumentException("Mã độc giả phải có dạng DG + 3 chữ số, ví dụ DG001");
        }
        if (borrowDate == null) {
            throw new IllegalArgumentException("Ngày mượn không được để trống");
        }
        this.id = id;
        this.readerId = readerId;
        this.borrowDate = borrowDate;
        setDueDate(dueDate);        // cần borrowDate đã có
        setStatus(LoanStatus.BORROWING);
        setExtended(false);
        addDetails(copyIds);
    }

    private void addDetails(List<String> copyIds) {
        if (copyIds == null || copyIds.isEmpty()) {
            throw new IllegalArgumentException("Phiếu mượn phải có ít nhất 1 bản sao");
        }
        Set<String> seen = new HashSet<>();
        for (String copyId : copyIds) {
            if (!seen.add(copyId)) {
                throw new IllegalArgumentException("Bản sao " + copyId + " bị trùng trong phiếu");
            }
            details.add(new LoanDetail(copyId));
        }
    }

    /** Số cuốn chưa trả (dòng có returnDate null). */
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

    // ---- getter ----
    @Override
    public String getId() { return id; }
    public String getReaderId() { return readerId; }
    public LocalDate getBorrowDate() { return borrowDate; }
    public LocalDate getDueDate() { return dueDate; }
    public boolean isExtended() { return extended; }
    public LoanStatus getStatus() { return status; }
    public List<LoanDetail> getDetails() { return Collections.unmodifiableList(details); }

    // ---- setter (có kiểm tra) ----
    public void setDueDate(LocalDate dueDate) {
        if (dueDate == null) {
            throw new IllegalArgumentException("Hạn trả không được để trống");
        }
        if (!dueDate.isAfter(borrowDate)) {
            throw new IllegalArgumentException("Hạn trả phải sau ngày mượn");
        }
        this.dueDate = dueDate;
    }

    public void setExtended(boolean extended) { this.extended = extended; }

    public void setStatus(LoanStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("Trạng thái phiếu không được để trống");
        }
        this.status = status;
    }

    @Override
    public String toString() {
        return id + " | " + readerId + " | " + borrowDate + " -> " + dueDate
                + " | " + status + " | còn " + notReturnedCount() + "/" + details.size() + " cuốn";
    }
}
