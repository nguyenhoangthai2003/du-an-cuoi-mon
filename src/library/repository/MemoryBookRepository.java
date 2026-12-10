package library.repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.ToLongFunction;

import library.exception.NotFoundException;
import library.model.Book;
import library.model.BookCopy;
import library.model.CopyStatus;
import library.model.Criteria.BookCriteria;
import library.model.Criteria.BookView;
import library.model.Page;

/** Repository sách trên bộ nhớ: tìm kiếm / phân trang bằng Stream. */
public class MemoryBookRepository extends MemoryRepository<Book, String> implements BookRepository {

    /** Đếm lượt mượn của một đầu sách (gắn từ LoanRepository). Mặc định 0. */
    private ToLongFunction<String> loanCounter = id -> 0L;

    public void setLoanCounter(ToLongFunction<String> loanCounter) {
        this.loanCounter = loanCounter;
    }

    @Override
    public Page<BookView> search(BookCriteria c, int page, int size) {
        List<BookView> all = findAll().stream()
                .filter(b -> contains(b.getTitle(), c.title()))
                .filter(b -> contains(b.getAuthor(), c.author()))
                .filter(b -> contains(b.getCategory(), c.category()))
                .filter(b -> c.yearFrom() == null || b.getPublishYear() >= c.yearFrom())
                .filter(b -> c.yearTo() == null || b.getPublishYear() <= c.yearTo())
                .filter(b -> !c.availableOnly() || b.availableCount() > 0)
                .map(b -> new BookView(
                    b.getId(), 
                    b.getTitle(), 
                    b.getAuthor(), 
                    b.getCategory(),
                    b.getPublishYear(), 
                    b.getCopies().size(), 
                    (int) b.availableCount(),
                    (int) loanCounter.applyAsLong(b.getId())))
                .sorted(c.sort().getComparator())
                .toList();
        return Page.of(all, page, size);
    }

    @Override
    public List<String> addCopies(String bookId, int n) throws NotFoundException {
        Book book = findById(bookId)
                .orElseThrow(() -> new NotFoundException("đầu sách", bookId));
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            String copyId = book.nextCopyId();
            book.addCopy(new BookCopy(copyId, book.getId(), CopyStatus.AVAILABLE));
            ids.add(copyId);
        }
        return ids;
    }

    @Override
    public Optional<BookCopy> findCopy(String copyId) {
        return findAllCopies().stream().filter(c -> c.getId().equals(copyId)).findFirst();
    }

    @Override
    public List<BookCopy> findAllCopies() {
        return findAll().stream().flatMap(b -> b.getCopies().stream()).toList();
    }

    // Không phân biệt hoa thường; keyword null = không lọc
    private static boolean contains(String text, String keyword) {
        return keyword == null || text.toLowerCase().contains(keyword.toLowerCase());
    }
}