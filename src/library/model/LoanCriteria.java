package library.model;

import java.time.LocalDate;

/** Tiêu chí tra cứu phiếu mượn (FR-09). Trường null là không lọc; ngày lọc theo ngày mượn, gồm cả hai đầu. */
public record LoanCriteria(String readerId, LoanStatus status, LocalDate fromDate, LocalDate toDate) {
    public LoanCriteria {
        if (readerId != null) {
            readerId = readerId.trim();
            if (readerId.isEmpty()) {
                readerId = null;
            }
        }
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new IllegalArgumentException("Từ ngày phải trước hoặc bằng đến ngày");
        }
    }

    public static LoanCriteria all() {
        return new LoanCriteria(null, null, null, null);
    }
}
