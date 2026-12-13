package library.service;

import java.util.stream.Stream;
import java.util.function.Function;
import java.util.Comparator;
import library.model.Criteria.CategoryLoanCount;
import library.model.Criteria.BookLoanCount;
import library.model.Book;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import library.model.BookCopy;
import library.model.CopyStatus;
import library.model.FinePolicy;
import library.model.Loan;
import library.model.LoanDetail;
import library.model.LoanStatus;
import library.model.Reader;
import library.repository.BookRepository;
import library.repository.LoanRepository;
import library.repository.ReaderRepository;

/**
 * Thống kê và báo cáo (FR-10, FR-11). D chủ trì; A (TK-01, TK-05) và C (TK-06, TK-07) bổ sung hàm của mình.
 * Viết bằng Stream, kết quả là record. Chỉ đọc dữ liệu qua interface repository, không chứa SQL hay đọc file.
 */
public class ReportService {

    /** Một độc giả đang có phiếu quá hạn (TK-02, dùng cho FR-11). */
    public record OverdueItem(String readerId, String readerName, String phone, String loanId,
                              LocalDate dueDate, long daysLate, double fine) { }

    private final LoanRepository loans;
    private final BookRepository books;
    private final ReaderRepository readers;
    private final FinePolicy policy;

    public ReportService(LoanRepository loans, BookRepository books, ReaderRepository readers) {
        this(loans, books, readers, FinePolicy.DEFAULT);
    }

    public ReportService(LoanRepository loans, BookRepository books, ReaderRepository readers, FinePolicy policy) {
        this.loans = loans;
        this.books = books;
        this.readers = readers;
        this.policy = policy;
    }

    // ---------------------------------------------------------------- TK-02

    /** TK-02: phiếu còn sách chưa trả mà hạn trả đã qua, kèm số ngày trễ; trễ nhiều nhất lên đầu. */
    public List<OverdueItem> overdue() {
        return overdue(LocalDate.now());
    }

    public List<OverdueItem> overdue(LocalDate today) {
        return loans.findAll().stream()
                .filter(l -> l.getStatus() != LoanStatus.RETURNED)
                .filter(l -> l.notReturnedCount() > 0 && l.getDueDate().isBefore(today))
                .map(l -> toOverdueItem(l, today))
                .sorted((a, b) -> Long.compare(b.daysLate(), a.daysLate()))
                .toList();
    }

    private OverdueItem toOverdueItem(Loan loan, LocalDate today) {
        Reader r = readers.findById(loan.getReaderId()).orElse(null);
        long daysLate = ChronoUnit.DAYS.between(loan.getDueDate(), today);
        // Phạt tạm tính: mỗi cuốn chưa trả bị phạt theo số ngày trễ (chưa tính hỏng / mất).
        double fine = policy.perDay() * daysLate * loan.notReturnedCount();
        return new OverdueItem(
                loan.getReaderId(),
                r != null ? r.getName() : "(không rõ)",
                r != null && r.getPhone() != null ? r.getPhone() : "",
                loan.getId(), loan.getDueDate(), daysLate, fine);
    }

    // ---------------------------------------------------------------- TK-03

    /** TK-03: tổng tiền phạt theo tháng trả sách (tháng cũ trước). */
    public Map<YearMonth, Double> fineByMonth() {
        return loans.findAll().stream()
                .flatMap(l -> l.getDetails().stream())
                .filter(LoanDetail::isReturned)
                .filter(d -> d.getFine() > 0)
                .collect(Collectors.groupingBy(
                        d -> YearMonth.from(d.getReturnDate()),
                        TreeMap::new,
                        Collectors.summingDouble(LoanDetail::getFine)));
    }

    // ---------------------------------------------------------------- TK-04

    /** TK-04: số bản sao theo trạng thái; EnumMap nên giữ đúng thứ tự khai báo, trạng thái không có bản nào hiện 0. */
    public Map<CopyStatus, Long> copiesByStatus() {
        Map<CopyStatus, Long> result = books.findAllCopies().stream()
                .collect(Collectors.groupingBy(BookCopy::getStatus,
                        () -> new EnumMap<>(CopyStatus.class),
                        Collectors.counting()));
        for (CopyStatus s : CopyStatus.values()) {
            result.putIfAbsent(s, 0L);
        }
        return result;
    }

    // ---------------------------------------------------------------- TK-01 (A)

    /** TK-01: top n đầu sách được mượn nhiều nhất (tính cả sách đã trả); bằng nhau thì mã nhỏ trước. */
    public List<BookLoanCount> topBooks(int n) {
        Map<String, Book> byId = booksById();
        return borrowedBookIds(byId)
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()))
                .entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed()
                        .thenComparing(Map.Entry.comparingByKey()))
                .limit(n)
                .map(e -> new BookLoanCount(e.getKey(), byId.get(e.getKey()).getTitle(), e.getValue()))
                .toList();
    }

    // ---------------------------------------------------------------- TK-05 (A)

    /** TK-05: lượt mượn theo thể loại, giảm dần; dòng đầu là thể loại được mượn nhiều nhất. */
    public List<CategoryLoanCount> loansByCategory() {
        Map<String, Book> byId = booksById();
        return borrowedBookIds(byId)
                .collect(Collectors.groupingBy(id -> byId.get(id).getCategory(), Collectors.counting()))
                .entrySet().stream()
                .map(e -> new CategoryLoanCount(e.getKey(), e.getValue()))
                .sorted(Comparator.comparingLong(CategoryLoanCount::loans).reversed()
                        .thenComparing(CategoryLoanCount::category))
                .toList();
    }

    private Map<String, Book> booksById() {
        return books.findAll().stream().collect(Collectors.toMap(Book::getId, Function.identity()));
    }

    /** Mỗi bản sao trong một phiếu là một lượt: trả về mã đầu sách (S001-01 -> S001), bỏ sách không còn. */
    private Stream<String> borrowedBookIds(Map<String, Book> byId) {
        return loans.findAll().stream()
                .flatMap(l -> l.getDetails().stream())
                .map(d -> d.getCopyId().substring(0, d.getCopyId().lastIndexOf('-')))
                .filter(byId::containsKey);
    }
}