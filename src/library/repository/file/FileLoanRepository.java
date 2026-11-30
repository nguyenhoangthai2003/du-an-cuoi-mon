package library.repository.file;

import library.exception.BusinessException;
import library.exception.DuplicateIdException;
import library.exception.NotFoundException;
import library.model.Loan;
import library.model.LoanCriteria;
import library.model.LoanSummary;
import library.model.Page;
import library.repository.BookRepository;
import library.repository.LoanQueries;
import library.repository.LoanRepository;
import library.repository.ReaderRepository;

import java.nio.file.Path;
import java.time.LocalDate;

/**
 * Repository phiếu mượn lưu file (data/loans.dat), dựa trên FileRepository của B.
 * Mọi thay đổi ghi file ngay. Truy vấn dùng lại LoanQueries như bản bộ nhớ.
 */
public class FileLoanRepository extends FileRepository<Loan, String> implements LoanRepository {
    private final ReaderRepository readers;
    private final BookRepository books;

    public FileLoanRepository(Path file, ReaderRepository readers, BookRepository books) {
        super(file);
        this.readers = readers;
        this.books = books;
    }

    @Override
    public void create(Loan loan) throws BusinessException, NotFoundException, DuplicateIdException {
        if (data.containsKey(loan.getId())) {
            throw new DuplicateIdException("Phiếu mượn", loan.getId());
        }
        LoanQueries.reserveCopies(books, loan);
        data.put(loan.getId(), loan);
        save();
    }

    /** Chạy khi khởi động (FR-07): có phiếu đổi trạng thái thì ghi lại file. */
    @Override
    public int markOverdue(LocalDate today) {
        int changed = LoanQueries.markOverdue(data.values(), today);
        if (changed > 0) {
            save();
        }
        return changed;
    }

    @Override
    public Page<LoanSummary> search(LoanCriteria criteria, int page, int size) {
        return LoanQueries.search(data.values(), criteria, page, size, readers);
    }

    @Override
    public boolean existsByReader(String readerId) {
        return LoanQueries.existsByReader(data.values(), readerId);
    }

    @Override
    public boolean existsByBook(String bookId) {
        return LoanQueries.existsByBook(data.values(), bookId);
    }

    @Override
    public String nextId(LocalDate date) {
        return LoanQueries.nextId(data.values(), date);
    }
}
