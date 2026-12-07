package library.repository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import library.exception.BusinessException;
import library.exception.DuplicateIdException;
import library.exception.NotFoundException;
import library.model.BookCopy;
import library.model.CopyStatus;
import library.model.Loan;
import library.model.Criteria.LoanCriteria;
import library.model.Criteria.LoanSummary; 
import library.model.Page;
import library.model.ReturnCondition;

/**
 * Phiếu mượn lưu trên bộ nhớ (Bước 2). Kế thừa MemoryRepository của B nên findAll, findById,
 * existsById, insert, update, deleteById và Map `data` (protected) đã có sẵn; ở đây chỉ viết phần riêng
 * của phiếu mượn. FileLoanRepository (Bước 5) kế thừa lớp này và thêm save().
 */
public class MemoryLoanRepository extends MemoryRepository<Loan, String> implements LoanRepository {
    protected final ReaderRepository readers;
    protected final BookRepository books;

    public MemoryLoanRepository(ReaderRepository readers, BookRepository books) {
        this.readers = readers;
        this.books = books;
    }

    /**
     * Lập phiếu: kiểm tra TẤT CẢ bản sao trước (tồn tại và đang Sẵn sàng), hợp lệ hết mới
     * chuyển sang Đang mượn và ghi phiếu. Một bản sao sai thì không bản nào bị đổi (BR-04).
     * (insert của lớp cha không kiểm tra trùng mã nên việc đó làm ở đây.)
     */
    @Override
    public void create(Loan loan) throws BusinessException, NotFoundException, DuplicateIdException {
        if (data.containsKey(loan.getId())) throw new DuplicateIdException("Phiếu mượn", loan.getId());
        List<BookCopy> copies = new ArrayList<>();
        for (var d : loan.getDetails()) {
            BookCopy copy = books.findCopy(d.getCopyId())
                    .orElseThrow(() -> new NotFoundException("Bản sao", d.getCopyId()));
            if (copy.getStatus() != CopyStatus.AVAILABLE)
                throw new BusinessException("Bản sao " + d.getCopyId() + " không sẵn sàng ("
                        + copy.getStatus().getLabel() + ")");
            copies.add(copy);
        }
        copies.forEach(c -> c.setStatus(CopyStatus.BORROWED));   // tới đây mới đổi dữ liệu
        data.put(loan.getId(), loan);
    }

    @Override
    public List<Loan> findByReader(String readerId) {
        return data.values().stream().filter(l -> l.getReaderId().equals(readerId)).collect(Collectors.toList());
    }

    /** Phiếu của độc giả đang chứa bản sao đó mà chưa trả. */
    @Override
    public Optional<Loan> findByReaderAndCopy(String readerId, String copyId) {
        return data.values().stream()
                .filter(l -> l.getReaderId().equals(readerId))
                .filter(l -> l.detail(copyId).map(d -> !d.isReturned()).orElse(false))
                .findFirst();
    }

    @Override
    public boolean existsByReader(String readerId) { return LoanQueries.existsByReader(data.values(), readerId); }

    @Override
    public boolean existsByBook(String bookId) { return LoanQueries.existsByBook(data.values(), bookId); }

    @Override
    public String nextId(LocalDate date) { return LoanQueries.nextId(data.values(), date); }

    /** FR-07. */
    @Override
    public int markOverdue(LocalDate today) { return LoanQueries.markOverdue(data.values(), today); }

    /** FR-09: có phân trang. */
    @Override
    public Page<LoanSummary> search(LoanCriteria criteria, int page, int size) {
        return LoanQueries.search(data.values(), criteria, page, size, readers);
    }

    @Override
    public void returnCopy(String loanId, String copyId, LocalDate date, ReturnCondition cond, double fine)
            throws BusinessException, NotFoundException {
        // TODO Auto-generated method stub
        throw new UnsupportedOperationException("Unimplemented method 'returnCopy'");
    }   return LoanQueries.search(data.values(), criteria, page, size, readers);
    }

    @Override
    public void returnCopy(String loanId, String copyId, LocalDate date, ReturnCondition cond, double fine)
            throws BusinessException, NotFoundException {
        // TODO Auto-generated method stub
        throw new UnsupportedOperationException("Unimplemented method 'returnCopy'");
    }   return LoanQueries.search(data.values(), criteria, page, size, readers);
    }

    @Override
    public void returnCopy(String loanId, String copyId, LocalDate date, ReturnCondition cond, double fine)
            throws BusinessException, NotFoundException {
        // TODO Auto-generated method stub
        throw new UnsupportedOperationException("Unimplemented method 'returnCopy'");
    }
}
