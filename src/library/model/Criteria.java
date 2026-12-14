package library.model;

import java.time.LocalDate;
import java.util.Comparator;

public final class Criteria {

    private Criteria() {
    }

    // ---- Tìm sách ----
    /**
     * Tiêu chí tìm sách (FR-08). Thành phần null (hoặc false) thì bỏ qua tiêu
     * chí đó. Đặc tả 9.4 chỉ có một "year", nhưng FR-08 yêu cầu năm xuất bản từ
     * - đến nên tách thành hai.
     */
    public record BookCriteria(String title, String author, String category,
            Integer yearFrom, Integer yearTo, boolean availableOnly, BookSort sort) {

        public BookCriteria {
            if (yearFrom != null && yearTo != null && yearFrom > yearTo) {
                throw new IllegalArgumentException("Năm xuất bản \"từ\" phải nhỏ hơn hoặc bằng \"đến\"");
            }
        }

        /**
         * Không lọc gì: lấy mọi đầu sách, sắp theo tên.
         */
        public static BookCriteria none() {
            return new BookCriteria(null, null, null, null, null, false, null);
        }

        public BookSort sortOrDefault() {
            return sort == null ? BookSort.TITLE : sort;
        }
    }

    public record BookView(String id, String title, String author, String category,
            int year, int totalCopies, int available, int loanCount) {

    }

    public enum BookSort {
        TITLE("Tên sách", "b.title ASC",
                Comparator.comparing(BookView::title, String.CASE_INSENSITIVE_ORDER)),
        AUTHOR("Tác giả", "b.author ASC",
                Comparator.comparing(BookView::author, String.CASE_INSENSITIVE_ORDER)),
        YEAR_DESC("Năm XB mới nhất", "b.publish_year DESC",
                Comparator.comparingInt(BookView::year).reversed()),
        LOANS_DESC("Lượt mượn nhiều nhất", "loan_count DESC",
                Comparator.comparingInt(BookView::loanCount).reversed());

        private final String label;
        private final String sql; // ORDER BY cho bản JDBC (lấy từ enum)
        private final Comparator<BookView> comparator; // cho bản bộ nhớ / file

        BookSort(String label, String sql, Comparator<BookView> comparator) {
            this.label = label;
            this.sql = sql;
            this.comparator = comparator;
        }

        public String getLabel() {
            return label;
        }

        public String getSql() {
            return sql;
        }

        public Comparator<BookView> getComparator() {
            return comparator;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /**
     * Tiêu chí tra cứu phiếu mượn (FR-09). Thành phần null thì bỏ qua tiêu chí
     * đó. from / to lọc theo ngày mượn, gồm cả hai đầu.
     */
// LoanCriteria 
    public record LoanCriteria(String readerId, LoanStatus status, LocalDate from, LocalDate to) {

        public LoanCriteria {
            readerId = (readerId == null || readerId.isBlank()) ? null : readerId.trim();
            if (from != null && to != null && from.isAfter(to)) {
                throw new IllegalArgumentException("Từ ngày phải trước hoặc bằng đến ngày");
            }
        }

        /**
         * Không lọc gì: lấy mọi phiếu.
         */
        public static LoanCriteria all() {
            return new LoanCriteria(null, null, null, null);
        }

        public boolean isEmpty() {
            return readerId == null && status == null && from == null && to == null;
        }

        /**
         * Phiếu có thỏa tất cả tiêu chí đã đặt không (mã độc giả không phân
         * biệt hoa thường).
         */
        public boolean matches(Loan loan) {
            return (readerId == null || loan.getReaderId().equalsIgnoreCase(readerId))
                    && (status == null || loan.getStatus() == status)
                    && (from == null || !loan.getBorrowDate().isBefore(from))
                    && (to == null || !loan.getBorrowDate().isAfter(to));
        }
    }

    /**
     * Một dòng kết quả tra cứu phiếu mượn (FR-09): books = tổng số cuốn trong
     * phiếu, fine = tổng tiền phạt.
     */
// LoanSummary
    public record LoanSummary(String id, String readerName, LocalDate borrowDate, LocalDate dueDate,
            LoanStatus status, int books, int notReturned, double fine) {

        public static LoanSummary of(Loan loan, String readerName) {
            return new LoanSummary(loan.getId(), readerName, loan.getBorrowDate(), loan.getDueDate(),
                    loan.getStatus(), loan.getDetails().size(), loan.notReturnedCount(), loan.totalFine());
        }
    }

    /**
     * TK-01: một đầu sách và số lượt được mượn.
     */
    public record BookLoanCount(String bookId, String title, long loans) {

    }

    /**
     * TK-05: một thể loại và số lượt được mượn.
     */
    public record CategoryLoanCount(String category, long loans) {

    }
}
