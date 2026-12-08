package library.model;

import java.time.LocalDate;

/**
 * Tiêu chí tra cứu phiếu mượn (FR-09). Thành phần null thì bỏ qua tiêu chí đó.
 * from / to lọc theo ngày mượn, gồm cả hai đầu.
 */
public record LoanCriteria(String readerId, LoanStatus status, LocalDate from, LocalDate to) {

    public LoanCriteria {
        readerId = (readerId == null || readerId.isBlank()) ? null : readerId.trim();
        if (from != null && to != null && from.isAfter(to))
            throw new IllegalArgumentException("Từ ngày phải trước hoặc bằng đến ngày");
    }

    /** Không lọc gì: lấy mọi phiếu. */
    public static LoanCriteria all() { return new LoanCriteria(null, null, null, null); }

    public boolean isEmpty() {
        return readerId == null && status == null && from == null && to == null;
    }

    /** Phiếu có thỏa tất cả tiêu chí đã đặt không (mã độc giả không phân biệt hoa thường). */
    public boolean matches(Loan loan) {
        return (readerId == null || loan.getReaderId().equalsIgnoreCase(readerId))
                && (status == null || loan.getStatus() == status)
                && (from == null || !loan.getBorrowDate().isBefore(from))
                && (to == null || !loan.getBorrowDate().isAfter(to));
    }
}
