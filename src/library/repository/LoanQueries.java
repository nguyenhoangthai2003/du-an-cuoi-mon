package library.repository;

import library.exception.BusinessException;
import library.exception.NotFoundException;
import library.model.*;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/**
 * Logic truy vấn phiếu mượn dùng chung cho bản bộ nhớ và bản file (Stream + lambda, Bước 3).
 * Bản JDBC sẽ thay bằng SQL.
 */
public final class LoanQueries {
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");

    private LoanQueries() {
    }

    /** PM + yyyyMMdd + '-' + số thứ tự 3 chữ số; lấy số lớn nhất trong ngày + 1 nên xóa phiếu không gây trùng mã. */
    public static String nextId(Collection<Loan> loans, LocalDate date) {
        String prefix = "PM" + DAY.format(date) + "-";
        int max = loans.stream()
                .map(Loan::getId)
                .filter(id -> id.startsWith(prefix))
                .mapToInt(id -> Integer.parseInt(id.substring(prefix.length())))
                .max()
                .orElse(0);
        if (max >= 999) {
            throw new IllegalStateException("Đã hết số thứ tự phiếu trong ngày " + date);
        }
        return prefix + String.format("%03d", max + 1);
    }

    /** FR-07: phiếu đang mượn, còn sách chưa trả, hạn trả đã qua (hôm nay sau hạn) thì thành Quá hạn. */
    public static int markOverdue(Collection<Loan> loans, LocalDate today) {
        List<Loan> late = loans.stream()
                .filter(l -> l.getStatus() == LoanStatus.BORROWING)
                .filter(l -> l.notReturnedCount() > 0)
                .filter(l -> today.isAfter(l.getDueDate()))
                .toList();
        late.forEach(l -> l.setStatus(LoanStatus.OVERDUE));
        return late.size();
    }

    /** FR-09: lọc, sắp xếp ngày mượn mới nhất trước (đồng ngày thì mã lớn trước), phân trang. */
    public static Page<LoanSummary> search(Collection<Loan> loans, LoanCriteria c,
                                           int page, int size, ReaderRepository readers) {
        List<LoanSummary> all = loans.stream()
                .filter(l -> c.readerId() == null || l.getReaderId().equals(c.readerId()))
                .filter(l -> c.status() == null || l.getStatus() == c.status())
                .filter(l -> c.fromDate() == null || !l.getBorrowDate().isBefore(c.fromDate()))
                .filter(l -> c.toDate() == null || !l.getBorrowDate().isAfter(c.toDate()))
                .sorted(Comparator.comparing(Loan::getBorrowDate).reversed()
                        .thenComparing(Loan::getId, Comparator.reverseOrder()))
                .map(l -> new LoanSummary(l.getId(), l.getReaderId(),
                        readers.findById(l.getReaderId()).map(Reader::getName).orElse("(không rõ)"),
                        l.getBorrowDate(), l.getDueDate(), l.getStatus(),
                        l.getDetails().size(), l.notReturnedCount()))
                .toList();
        return Page.of(all, page, size);
    }

    public static boolean existsByReader(Collection<Loan> loans, String readerId) {
        return loans.stream().anyMatch(l -> l.getReaderId().equals(readerId));
    }

    public static boolean existsByBook(Collection<Loan> loans, String bookId) {
        String prefix = bookId + "-";
        return loans.stream().flatMap(l -> l.getDetails().stream())
                .anyMatch(d -> d.getCopyId().startsWith(prefix));
    }

    /**
     * Kiểm tra TẤT CẢ bản sao của phiếu (có tồn tại, đang Sẵn sàng) rồi mới chuyển sang Đang mượn.
     * Một bản sao sai thì không bản nào bị đổi (BR-04).
     */
    public static void reserveCopies(BookRepository books, Loan loan)
            throws BusinessException, NotFoundException {
        List<BookCopy> copies = new ArrayList<>();
        for (LoanDetail d : loan.getDetails()) {
            BookCopy copy = books.findCopy(d.getCopyId())
                    .orElseThrow(() -> new NotFoundException("Bản sao", d.getCopyId()));
            if (copy.getStatus() != CopyStatus.AVAILABLE) {
                throw new BusinessException("BR-04: Bản sao " + copy.getId()
                        + " không mượn được vì đang ở trạng thái \"" + copy.getStatus().getLabel() + "\"");
            }
            copies.add(copy);
        }
        for (BookCopy copy : copies) {
            copy.setStatus(CopyStatus.BORROWED);
            books.updateCopy(copy);
        }
    }
}
