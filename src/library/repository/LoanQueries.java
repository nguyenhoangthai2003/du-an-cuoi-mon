package library.repository;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

import library.model.Criteria.LoanCriteria;
import library.model.Criteria.LoanSummary;
import library.model.Loan;
import library.model.LoanStatus;
import library.model.Page;
import library.model.Reader;

/**
 * Bước 3 (Lambda và Stream): logic truy vấn phiếu mượn dùng chung cho bản bộ nhớ và bản file.
 * Bản JDBC (Bước 6) thay bằng SQL. Không có trạng thái, chỉ nhận danh sách phiếu vào.
 */
public final class LoanQueries {
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");

    private LoanQueries() {
    }

    /** FR-07: phiếu đang mượn, còn sách chưa trả, hôm nay đã qua hạn thì thành Quá hạn. Trả về số phiếu vừa đổi. */
    public static int markOverdue(Collection<Loan> loans, LocalDate today) {
        List<Loan> late = loans.stream()
                .filter(l -> l.getStatus() == LoanStatus.BORROWING)
                .filter(l -> l.notReturnedCount() > 0)
                .filter(l -> today.isAfter(l.getDueDate()))
                .toList();
        late.forEach(l -> l.setStatus(LoanStatus.OVERDUE));
        return late.size();
    }

    /**
     * FR-09: lọc theo LoanCriteria, sắp xếp ngày mượn mới nhất trước (cùng ngày thì mã lớn trước),
     * đổi sang LoanSummary kèm tên độc giả rồi phân trang.
     */
    public static Page<LoanSummary> search(Collection<Loan> loans, LoanCriteria criteria,
                                           int page, int size, ReaderRepository readers) {
        List<LoanSummary> all = loans.stream()
                .filter(criteria::matches)
                .sorted(Comparator.comparing(Loan::getBorrowDate).reversed()
                        .thenComparing(Loan::getId, Comparator.reverseOrder()))
                .map(l -> LoanSummary.of(l, readers.findById(l.getReaderId()).map(Reader::getName)
                        .orElse("(không rõ)")))
                .toList();  
        return Page.of(all, page, size);
    }

    /** Mã phiếu kế tiếp: PM + yyyyMMdd + '-' + số thứ tự 3 chữ số (số lớn nhất trong ngày + 1, nên xóa phiếu không gây trùng mã). */
    public static String nextId(Collection<Loan> loans, LocalDate date) {
        String prefix = "PM" + DAY.format(date) + "-";
        int max = loans.stream()
                .map(Loan::getId)
                .filter(id -> id.startsWith(prefix))
                .filter(id -> id.substring(prefix.length()).matches("\\d+"))
                .mapToInt(id -> Integer.parseInt(id.substring(prefix.length())))
                .max()
                .orElse(0);
        if (max >= 999) throw new IllegalStateException("Đã hết số thứ tự phiếu trong ngày " + date);
        return prefix + String.format("%03d", max + 1);
    }

    public static boolean existsByReader(Collection<Loan> loans, String readerId) {
        return loans.stream().anyMatch(l -> l.getReaderId().equals(readerId));
    }

    /** Đầu sách (S001) từng xuất hiện trong phiếu nào chưa; mã bản sao dạng S001-01. */
    public static boolean existsByBook(Collection<Loan> loans, String bookId) {
        String prefix = bookId + "-";
        return loans.stream().flatMap(l -> l.getDetails().stream())
                .anyMatch(d -> d.getCopyId().startsWith(prefix));
    }
}
