package library.service;

import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import library.model.Loan;
import library.model.Reader;
import library.repository.ReaderRepository;

/**
 * Thống kê phần của C (Stream); ReportService của D gọi vào đây.
 * ĐỊNH NGHĨA TK-06, TK-07 LÀ GIẢ ĐỊNH: đối chiếu với đề 02-Thu-vien-muon-tra.md rồi đổi cho khớp.
 * Kết quả dùng record luôn nên Bước 8 chỉ cần kiểm tra lại.
 */
public final class LoanStats {
    private LoanStats() {
    }

    /** Một độc giả: số phiếu và tổng số cuốn đã mượn. */
    public record ReaderLoanCount(String readerId, String readerName, int loans, int books) {
    }

    /** Số phiếu và số cuốn mượn trong một tháng. */
    public record MonthLoanCount(YearMonth month, long loans, long books) {
    }

    /** TK-06 (giả định): top n độc giả mượn nhiều cuốn nhất; bằng nhau thì mã độc giả nhỏ trước. */
    public static List<ReaderLoanCount> topReaders(List<Loan> loans, ReaderRepository readers, int n) {
        return loans.stream()
                .collect(Collectors.groupingBy(Loan::getReaderId))
                .entrySet().stream()
                .map(e -> new ReaderLoanCount(
                        e.getKey(),
                        readers.findById(e.getKey()).map(Reader::getName).orElse("(không rõ)"),
                        e.getValue().size(),
                        e.getValue().stream().mapToInt(l -> l.getDetails().size()).sum()))
                .sorted(Comparator.comparingInt(ReaderLoanCount::books).reversed()
                        .thenComparing(ReaderLoanCount::readerId))
                .limit(n)
                .toList();
    }

    /** TK-07 (giả định): số phiếu và số cuốn mượn theo từng tháng, tháng cũ trước. */
    public static List<MonthLoanCount> loansByMonth(List<Loan> loans) {
        Map<YearMonth, List<Loan>> byMonth = loans.stream()
                .collect(Collectors.groupingBy(l -> YearMonth.from(l.getBorrowDate()),
                        TreeMap::new, Collectors.toList()));
        return byMonth.entrySet().stream()
                .map(e -> new MonthLoanCount(e.getKey(), e.getValue().size(),
                        e.getValue().stream().mapToLong(l -> l.getDetails().size()).sum()))
                .toList();
    }
}
