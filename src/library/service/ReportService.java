package library.service;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Locale;
import java.util.stream.Stream;
import java.util.function.Function;
import java.util.Comparator;
import library.annotation.Author;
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
@Author(name = "T.Long", task = "Chủ trì thống kê, TK-02, TK-03, TK-04, xuất danh sách quá hạn (FR-10, FR-11)")
@Author(name = "Thái", task = "TK-01, TK-05")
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

    // ---------------------------------------------------------------- FR-11

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Locale VN = Locale.forLanguageTag("vi-VN");

    /**
     * FR-11: xuất danh sách quá hạn (TK-02) ra HTML và / hoặc CSV. Đường dẫn null thì bỏ qua file đó.
     *
     * @return các file đã ghi
     */
    public List<Path> exportOverdue(String htmlPath, String csvPath) throws IOException {
        List<OverdueItem> items = overdue();
        List<Path> written = new ArrayList<>();
        if (htmlPath != null) {
            written.add(writeHtml(Path.of(htmlPath), items));
        }
        if (csvPath != null) {
            written.add(writeCsv(Path.of(csvPath), items));
        }
        return written;
    }

    /**
     * CSV bằng BufferedWriter, UTF-8 có BOM để Excel đọc đúng tiếng Việt.
     * Dòng sep=, đầu file giúp Excel tách cột bằng dấu phẩy dù máy đặt dấu phân cách là dấu chấm phẩy;
     * số điện thoại ghi dạng ="..." để Excel không làm mất số 0 ở đầu.
     */
    Path writeCsv(Path file, List<OverdueItem> items) throws IOException {
        createParent(file);
        try (BufferedWriter out = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            out.write('\uFEFF');
            out.write("sep=,");
            out.newLine();
            out.write("Mã độc giả,Tên,SĐT,Mã phiếu,Hạn trả,Số ngày trễ,Tiền phạt tạm tính");
            out.newLine();
            for (OverdueItem i : items) {
                out.write(String.join(",",
                        csv(i.readerId()), csv(i.readerName()), csv("=\"" + i.phone() + "\""),
                        csv(i.loanId()), csv(i.dueDate().format(DAY)),
                        String.valueOf(i.daysLate()), String.valueOf((long) i.fine())));
                out.newLine();
            }
        }
        return file;
    }

    /** Một ô CSV: bọc trong dấu ngoặc kép và nhân đôi dấu ngoặc kép bên trong. */
    private static String csv(String v) {
        return "\"" + v.replace("\"", "\"\"") + "\"";
    }

    /** HTML bằng Text Block + formatted(). */
    Path writeHtml(Path file, List<OverdueItem> items) throws IOException {
        createParent(file);
        String rows = items.isEmpty()
                ? "<tr><td colspan=\"7\">Không có độc giả nào quá hạn.</td></tr>"
                : items.stream().map(i -> "<tr><td>%s</td><td>%s</td><td>%s</td><td>%s</td><td>%s</td><td>%d</td><td>%s</td></tr>"
                        .formatted(html(i.readerId()), html(i.readerName()), html(i.phone()), html(i.loanId()),
                                i.dueDate().format(DAY), i.daysLate(), String.format(VN, "%,.0f đ", i.fine())))
                  .collect(Collectors.joining("\n"));
        String page = """
                <!DOCTYPE html>
                <html lang="vi">
                <head>
                <meta charset="UTF-8">
                <title>Danh sách quá hạn</title>
                <style>
                  body { font-family: sans-serif; margin: 2rem; }
                  table { border-collapse: collapse; width: 100%%; }
                  th, td { border: 1px solid #999; padding: 6px 10px; text-align: left; }
                  th { background: #eee; }
                </style>
                </head>
                <body>
                <h1>Danh sách độc giả quá hạn</h1>
                <p>Ngày lập: %s. Tổng: %d phiếu.</p>
                <table>
                <tr><th>Mã độc giả</th><th>Tên</th><th>SĐT</th><th>Mã phiếu</th><th>Hạn trả</th><th>Số ngày trễ</th><th>Phạt tạm tính</th></tr>
                %s
                </table>
                </body>
                </html>
                """.formatted(LocalDate.now().format(DAY), items.size(), rows);
        Files.writeString(file, page, StandardCharsets.UTF_8);
        return file;
    }

    private static String html(String v) {
        return v.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private static void createParent(Path file) throws IOException {
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
    }
}