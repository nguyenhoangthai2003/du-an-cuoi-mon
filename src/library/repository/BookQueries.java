package library.repository;

import library.model.Book;
import library.model.BookCopy;
import library.model.Criteria.BookCriteria;
import library.model.Criteria.BookView;
import library.model.CopyStatus;
import library.model.Loan;
import library.model.LoanDetail;
import library.model.Page;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Các hàm dùng chung cho bản bộ nhớ và bản file của repository sách
 * (lọc, sắp xếp, phân trang, thêm bản sao, đếm lượt mượn bằng Stream).
 *
 * Người phụ trách: A
 */
public final class BookQueries {

    private BookQueries() {
    }

    /** Map: mã bản sao -> đầu sách chứa nó. */
    public static Map<String, Book> copyToBook(Collection<Book> books) {
        Map<String, Book> map = new HashMap<>();
        for (Book b : books) {
            for (BookCopy c : b.getCopies()) {
                map.put(c.getId(), b);
            }
        }
        return map;
    }

    /**
     * Mỗi dòng chi tiết phiếu mượn ứng với một đầu sách (có thể lặp lại).
     * Dùng flatMap từ phiếu sang chi tiết (yêu cầu của TK-01).
     */
    public static Stream<Book> loanedBooks(Collection<Loan> loans, Collection<Book> books) {
        Map<String, Book> bookOfCopy = copyToBook(books);
        return loans.stream()
                .flatMap(loan -> loan.getDetails().stream())
                .map(LoanDetail::getCopyId)
                .map(bookOfCopy::get)
                .filter(Objects::nonNull);
    }

    /** Map: mã đầu sách -> số lượt mượn. */
    public static Map<String, Long> loanCounts(Collection<Loan> loans, Collection<Book> books) {
        return loanedBooks(loans, books)
                .collect(Collectors.groupingBy(Book::getId, Collectors.counting()));
    }

    /** Tìm sách nhiều tiêu chí + sắp xếp + phân trang trên danh sách trong bộ nhớ (FR-08). */
    public static Page<BookView> search(Collection<Book> books, Collection<Loan> loans,
                                        BookCriteria c, int page, int size) {
        Map<String, Long> counts = loanCounts(loans, books);

        List<BookView> all = books.stream()
                .filter(b -> contains(b.getTitle(), c.title()))
                .filter(b -> contains(b.getAuthor(), c.author()))
                .filter(b -> contains(b.getCategory(), c.category()))
                .filter(b -> c.yearFrom() == null || b.getPublishYear() >= c.yearFrom())
                .filter(b -> c.yearTo() == null || b.getPublishYear() <= c.yearTo())
                .filter(b -> !c.availableOnly() || b.availableCount() > 0)
                .map(b -> new BookView(b.getId(), b.getTitle(), b.getAuthor(), b.getCategory(),
                        b.getPublishYear(), b.getCopies().size(), (int) b.availableCount(),
                        counts.getOrDefault(b.getId(), 0L).intValue()))
                .sorted(c.sort().getComparator())
                .toList();

        return Page.of(all, page, size);
    }

    /** Thêm n bản sao AVAILABLE nối tiếp số thứ tự đã có. Trả về mã các bản sao mới. */
    public static List<String> addCopies(Book book, int n) {
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            BookCopy copy = new BookCopy(book.nextCopyId(), book.getId(), CopyStatus.AVAILABLE);
            book.addCopy(copy);
            ids.add(copy.getId());
        }
        return ids;
    }

    /** Có chứa (không phân biệt hoa thường) hay không; keyword null = không lọc. */
    private static boolean contains(String text, String keyword) {
        if (keyword == null) {
            return true;
        }
        return text.toLowerCase().contains(keyword.toLowerCase());
    }
}
