package library.service;

import java.util.List;

import library.annotation.Author;
import library.exception.BusinessException;
import library.exception.DuplicateIdException;
import library.exception.NotFoundException;
import library.model.Book;
import library.model.BookCopy;
import library.model.CopyStatus;
import library.model.Criteria.BookCriteria;
import library.model.Criteria.BookView;
import library.model.Page;
import library.repository.BookRepository;
import library.repository.LoanRepository;

/**
 * Nghiệp vụ đầu sách và bản sao (FR-01, FR-02, FR-08). Phần độc giả do ReaderService (B) lo.
 */
@Author(name = "Thái", task = "Sách, bản sao, tìm kiếm (FR-01, FR-02, FR-08)")
public class BookService {
    private static final int MAX_COPIES_PER_TIME = 50;

    private final BookRepository books;

    private final LoanRepository loans; // chỉ dùng để kiểm tra trước khi xóa

    public BookService(BookRepository books, LoanRepository loans) {
        this.books = books;
        this.loans = loans;
    }

    public Book getBook(String id) throws NotFoundException {
        return books.findById(id).orElseThrow(() -> new NotFoundException("đầu sách", id));
    }

    public List<Book> allBooks() {
        return books.findAll();
    }

    // Thêm đầu sách + sinh sẵn `copies` bản sao (0..50). Dữ liệu sai đã bị Book chặn từ constructor.
    public void addBook(Book b, int copies) throws DuplicateIdException, BusinessException {
        if (copies < 0 || copies > MAX_COPIES_PER_TIME) {
            throw new BusinessException("Số bản sao ban đầu phải từ 0 đến " + MAX_COPIES_PER_TIME);
        }
        if (books.existsById(b.getId())) {
            throw new DuplicateIdException("đầu sách", b.getId());
        }
        books.insert(b);
        if (copies > 0) {
            try {
                books.addCopies(b.getId(), copies);
            } catch (NotFoundException e) {
                throw new IllegalStateException(e);   // không thể xảy ra: vừa insert xong
            }
        }
    }

    // Sửa thông tin đầu sách. Đối tượng mới chỉ mang thông tin chung, nên chép lại bản sao cũ sang.
    public void updateBook(Book b) throws NotFoundException {
        Book old = getBook(b.getId());
        for (BookCopy c : old.getCopies()) {
            b.addCopy(c);
        }
        books.update(b);
    }

    // BR-09: không xóa đầu sách đang có bản sao được mượn.
    // Sách đã từng được mượn cũng không xóa, để phiếu cũ và thống kê không mất thông tin.
    public void deleteBook(String id) throws NotFoundException, BusinessException {
        Book b = getBook(id);
        long borrowed = b.getCopies().stream()
                .filter(c -> c.getStatus() == CopyStatus.BORROWED)
                .count();
        if (borrowed > 0) {
            throw new BusinessException("Đầu sách " + id + " đang có " + borrowed
                    + " bản sao được mượn, không thể xóa!");
        }
        if (loans.existsByBook(id)) {
            throw new BusinessException("Đầu sách " + id + " đã có lịch sử mượn, không thể xóa!");
        }
        books.deleteById(id);
    }

    // FR-02: thêm n bản sao (1-50), trả về danh sách mã bản sao mới
    public List<String> addCopies(String bookId, int n) throws NotFoundException, BusinessException {
        if (n < 1 || n > MAX_COPIES_PER_TIME) {
            throw new BusinessException("Số bản sao thêm một lần phải từ 1 đến " + MAX_COPIES_PER_TIME);
        }
        return books.addCopies(bookId, n);
    }

    // FR-02: đổi trạng thái bản sao (sẵn sàng / hư hỏng / mất). Mượn - trả đi qua LoanService.
    public void changeCopyStatus(String copyId, CopyStatus status)
            throws NotFoundException, BusinessException {
        BookCopy copy = books.findCopy(copyId)
                .orElseThrow(() -> new NotFoundException("bản sao", copyId));
        if (copy.getStatus() == CopyStatus.BORROWED || status == CopyStatus.BORROWED) {
            throw new BusinessException("Trạng thái \"Đang mượn\" chỉ đổi qua nghiệp vụ mượn - trả!");
        }
        // Sửa trên chính bản sao nằm trong đầu sách sẽ được update: bản JDBC đọc ra đối tượng mới
        // mỗi lần, nên đổi trên `copy` ở trên thì update không thấy.
        Book book = getBook(copy.getBookId());
        book.getCopies().stream()
                .filter(c -> c.getId().equals(copyId))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("bản sao", copyId))
                .setStatus(status);
        books.update(book);   // bản file ghi books.dat, bản JDBC UPDATE book_copy
    }

    // FR-08
    public Page<BookView> search(BookCriteria c, int page, int size) {
        return books.search(c, page, size);
    }
}