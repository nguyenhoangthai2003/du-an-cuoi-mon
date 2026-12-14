package library.service;

import java.time.YearMonth;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import library.annotation.Author;
import library.model.Book;
import library.model.Loan;
import library.model.Reader;
import library.model.ReaderType;

/**
 * Thống kê phần của C (Stream): TK-06 và TK-07. ReportService của D gọi vào đây và in kết quả.
 *
 * Quy ước "lượt mượn": mỗi bản sao được mượn trong một phiếu là một lượt (một dòng chi tiết). Phiếu mượn
 * 2 cuốn là 2 lượt. Muốn đếm theo phiếu thì chỉ cần sửa hàm borrowings(...) ở dưới.
 */
@Author(name = "M.Long", task = "TK-06, TK-07")
public final class LoanStats {
    private LoanStats() {
    }

    /** TK-06: một loại độc giả (Sinh viên, Giảng viên): số độc giả, tổng lượt mượn và lượt mượn trung bình mỗi người. */
    public record ReaderTypeAverage(ReaderType type, int readers, long borrowings, double average) {
    }

    /** TK-07: một đầu sách đã hết bản rảnh nhưng được mượn nhiều trong tháng. */
    public record BusyBook(String bookId, String title, long borrowings) {
    }

    /** Số lượt mượn của một phiếu. */
    private static int borrowings(Loan loan) {
        return loan.getDetails().size();
    }

    /**
     * TK-06: lượt mượn trung bình của từng loại độc giả, để so sánh Sinh viên với Giảng viên.
     * Trung bình = tổng lượt mượn của loại đó / TẤT CẢ độc giả của loại đó (kể cả người chưa mượn lần nào).
     * Luôn trả đủ mọi loại theo thứ tự khai báo của ReaderType; loại không có độc giả thì trung bình là 0.
     */
    public static List<ReaderTypeAverage> averageBorrowingsByReaderType(Collection<Loan> loans, Collection<Reader> readers) {
        Map<String, ReaderType> typeOf = new HashMap<>();
        Map<ReaderType, Integer> readerCount = new EnumMap<>(ReaderType.class);
        for (Reader r : readers) {
            typeOf.put(r.getId(), r.getType());
            readerCount.merge(r.getType(), 1, Integer::sum);
        }
        Map<ReaderType, Long> borrowed = loans.stream()
                .filter(l -> typeOf.containsKey(l.getReaderId()))               // phiếu của độc giả đã bị xóa thì bỏ qua
                .collect(Collectors.groupingBy(l -> typeOf.get(l.getReaderId()),
                        () -> new EnumMap<>(ReaderType.class), Collectors.summingLong(LoanStats::borrowings)));
        return java.util.Arrays.stream(ReaderType.values())
                .map(t -> {
                    int n = readerCount.getOrDefault(t, 0);
                    long b = borrowed.getOrDefault(t, 0L);
                    return new ReaderTypeAverage(t, n, b, n == 0 ? 0.0 : (double) b / n);
                })
                .toList();
    }

    /**
     * TK-07: các đầu sách đã HẾT bản rảnh (availableCount() == 0) nhưng có ít nhất minBorrowings lượt mượn
     * trong tháng đã cho (tính theo ngày mượn của phiếu). Nhiều lượt nhất đứng trước, bằng nhau thì theo mã sách.
     */
    public static List<BusyBook> soldOutBooksBorrowedAtLeast(Collection<Loan> loans, Collection<Book> books,
                                                             YearMonth month, int minBorrowings) {
        Map<String, Long> perBook = loans.stream()
                .filter(l -> YearMonth.from(l.getBorrowDate()).equals(month))
                .flatMap(l -> l.getDetails().stream())
                .collect(Collectors.groupingBy(d -> bookIdOf(d.getCopyId()), Collectors.counting()));
        return books.stream()
                .filter(b -> b.availableCount() == 0)
                .map(b -> new BusyBook(b.getId(), b.getTitle(), perBook.getOrDefault(b.getId(), 0L)))
                .filter(b -> b.borrowings() >= minBorrowings)
                .sorted(Comparator.comparingLong(BusyBook::borrowings).reversed().thenComparing(BusyBook::bookId))
                .toList();
    }

    /** Mã đầu sách của một bản sao: S001-01 -> S001. */
    private static String bookIdOf(String copyId) {
        int dash = copyId.lastIndexOf('-');
        return dash < 0 ? copyId : copyId.substring(0, dash);
    }
}
