package library.repository.file;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

import library.exception.NotFoundException;
import library.model.Book;
import library.model.BookCopy;
import library.model.CopyStatus;
import library.model.Criteria.BookCriteria;
import library.model.Criteria.BookSort;
import library.model.Criteria.BookView;
import library.model.Page;
import library.repository.BookRepository;

/**
 * Đầu sách lưu file data/*.dat (Bước 5). Bản sao nằm trong Book nên ghi cùng một file.
 * Phương thức riêng làm đổi dữ liệu (addCopies) phải tự gọi save() - xem docs/02-quyet-dinh.md, mục 7.
 */
public class FileBookRepository extends FileRepository<Book, String> implements BookRepository {

    /** Số lượt mượn theo mã đầu sách, dùng khi sắp xếp "Lượt mượn nhiều nhất". Mặc định: 0. */
    private Supplier<Map<String, Long>> loanCounts = () -> Map.of();

    /** Tiêu chí "không lọc gì" khi nơi gọi truyền null. */
     public static BookCriteria none() {
            return new BookCriteria(null, null, null, null, null, false, null);
        }

    public FileBookRepository(String path) {
        super(path);
    }

    /** Gắn nguồn đếm lượt mượn (vd. BookStatistics::loanCountsByBook). */
    public void setLoanCounts(Supplier<Map<String, Long>> loanCounts) {
        this.loanCounts = loanCounts;
    }

    @Override
    public Page<BookView> search(BookCriteria criteria, int page, int size) {
        BookCriteria c = criteria != null ? criteria : none();
        BookSort sort = c.sort() != null ? c.sort() : BookSort.TITLE;
        Map<String, Long> counts = loanCounts.get();   // lấy một lần, không tính lại cho từng sách

        List<BookView> all = data.values().stream()
                .filter(b -> contains(b.getTitle(), c.title()))
                .filter(b -> contains(b.getAuthor(), c.author()))
                .filter(b -> contains(b.getCategory(), c.category()))
                .filter(b -> c.yearFrom() == null || b.getPublishYear() >= c.yearFrom())
                .filter(b -> c.yearTo() == null || b.getPublishYear() <= c.yearTo())    
                .filter(b -> !c.availableOnly() || b.availableCount() > 0)
                .map(b -> new BookView(b.getId(), b.getTitle(), b.getAuthor(), b.getCategory(),
                        b.getPublishYear(), b.getCopies().size(), (int) b.availableCount(),
                        counts.getOrDefault(b.getId(), 0L).intValue()))
                .sorted(sort.getComparator().thenComparing(BookView::id))   // cùng giá trị thì theo mã
                .toList();
        return Page.of(all, page, size);
    }

    @Override
    public List<String> addCopies(String bookId, int n) throws NotFoundException {
        Book book = data.get(bookId);
        if (book == null) {
            throw new NotFoundException("đầu sách", bookId);
        }
        List<String> createdIds = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            String copyId = book.nextCopyId();
            book.addCopy(new BookCopy(copyId, book.getId(), CopyStatus.AVAILABLE));
            createdIds.add(copyId);
        }
        save();
        return createdIds;
    }

    @Override
    public Optional<BookCopy> findCopy(String copyId) {
        return findAllCopies().stream().filter(c -> c.getId().equals(copyId)).findFirst();
    }

    @Override
    public List<BookCopy> findAllCopies() {
        return data.values().stream().flatMap(b -> b.getCopies().stream()).toList();
    }

    // Không phân biệt hoa thường; keyword null hoặc trắng = không lọc
    private static boolean contains(String text, String keyword) {
        return keyword == null || keyword.isBlank()
                || text.toLowerCase(Locale.ROOT).contains(keyword.trim().toLowerCase(Locale.ROOT));
    }
}