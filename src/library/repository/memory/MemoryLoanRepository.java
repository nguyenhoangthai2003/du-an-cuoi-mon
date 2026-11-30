package library.repository.memory;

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

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Repository phiếu mượn lưu trên bộ nhớ: Map<mã phiếu, Loan>. */
public class MemoryLoanRepository implements LoanRepository {
    private final Map<String, Loan> store = new LinkedHashMap<>();
    private final ReaderRepository readers;
    private final BookRepository books;

    public MemoryLoanRepository(ReaderRepository readers, BookRepository books) {
        this.readers = readers;
        this.books = books;
    }

    @Override
    public List<Loan> findAll() {
        return new ArrayList<>(store.values());
    }

    @Override
    public Optional<Loan> findById(String id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public boolean existsById(String id) {
        return store.containsKey(id);
    }

    @Override
    public void insert(Loan loan) throws DuplicateIdException {
        if (store.containsKey(loan.getId())) {
            throw new DuplicateIdException("Phiếu mượn", loan.getId());
        }
        store.put(loan.getId(), loan);
    }

    @Override
    public boolean update(Loan loan) {
        return store.replace(loan.getId(), loan) != null;
    }

    @Override
    public boolean deleteById(String id) {
        return store.remove(id) != null;
    }

    @Override
    public void create(Loan loan) throws BusinessException, NotFoundException, DuplicateIdException {
        if (store.containsKey(loan.getId())) {
            throw new DuplicateIdException("Phiếu mượn", loan.getId());
        }
        LoanQueries.reserveCopies(books, loan);
        store.put(loan.getId(), loan);
    }

    @Override
    public int markOverdue(LocalDate today) {
        return LoanQueries.markOverdue(store.values(), today);
    }

    @Override
    public Page<LoanSummary> search(LoanCriteria criteria, int page, int size) {
        return LoanQueries.search(store.values(), criteria, page, size, readers);
    }

    @Override
    public boolean existsByReader(String readerId) {
        return LoanQueries.existsByReader(store.values(), readerId);
    }

    @Override
    public boolean existsByBook(String bookId) {
        return LoanQueries.existsByBook(store.values(), bookId);
    }

    @Override
    public String nextId(LocalDate date) {
        return LoanQueries.nextId(store.values(), date);
    }
}
