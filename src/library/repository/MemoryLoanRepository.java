package library.repository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import library.exception.BusinessException;
import library.exception.DuplicateIdException;
import library.exception.NotFoundException;
import library.model.Book;
import library.model.BookCopy;
import library.model.CopyStatus;
import library.model.Criteria.LoanCriteria;
import library.model.Criteria.LoanSummary;
import library.model.Loan;
import library.model.LoanDetail;
import library.model.LoanStatus;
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
        Map<String, Book> owners = ownersOf(copies);          // tìm đủ đầu sách TRƯỚC khi đổi dữ liệu

        // Hợp lệ hết mới đổi dữ liệu
        copies.forEach(c -> c.setStatus(CopyStatus.BORROWED));
        saveBooks(owners.values());                           // ghi kho sách trước (books.dat), rồi mới ghi phiếu
        data.put(loan.getId(), loan);
        afterChange();                                        // ghi loans.dat
    }

    /**
     * Sửa phiếu (gia hạn đổi hạn trả và cờ extended, đổi trạng thái...). MemoryRepository.update chỉ thay trong Map
     * và không gọi afterChange(), nên bản file không ghi lại: tắt mở lại thì hạn trả quay về cũ (TC-03, TC-07).
     */
    @Override
    public boolean update(Loan loan) {
        boolean updated = super.update(loan);
        if (updated) afterChange();
        return updated;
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
    public int markOverdue(LocalDate today) {
        int changed = LoanQueries.markOverdue(data.values(), today);
        if (changed > 0) afterChange();   // phiếu đổi trạng thái thì ghi lại file
        return changed;
    }

    /** FR-09: có phân trang. */
    @Override
    public Page<LoanSummary> search(LoanCriteria criteria, int page, int size) {
        return LoanQueries.search(data.values(), criteria, page, size, readers);
    }

    /**
     * Trả một bản sao (FR-05). Luật tính phạt và tình trạng khi trả là của D (FinePolicy, BR-06); ở đây chỉ
     * ghi kết quả: dòng chi tiết được đánh dấu đã trả, bản sao đổi trạng thái theo tình trạng, hết sách thì
     * phiếu thành Đã trả. FileLoanRepository kế thừa nên afterChange() sẽ tự ghi file.
     */
    @Override
    public void returnCopy(String loanId, String copyId, LocalDate date, ReturnCondition cond, double fine)
            throws BusinessException, NotFoundException {
        Loan loan = findById(loanId).orElseThrow(() -> new NotFoundException("Phiếu mượn", loanId));
        LoanDetail detail = loan.detail(copyId)
                .orElseThrow(() -> new NotFoundException("Bản sao trong phiếu " + loanId, copyId));
        if (detail.isReturned())
            throw new BusinessException("Bản sao " + copyId + " đã được trả ngày " + detail.getReturnDate());
        BookCopy copy = books.findCopy(copyId).orElseThrow(() -> new NotFoundException("Bản sao", copyId));
        Map<String, Book> owners = ownersOf(List.of(copy));   // tìm đầu sách TRƯỚC khi đổi dữ liệu

        detail.markReturned(date, cond, (int) fine);
        copy.setStatus(statusAfterReturn(cond));
        saveBooks(owners.values());                           // ghi kho sách (books.dat) khi bản sao đổi trạng thái
        if (loan.notReturnedCount() == 0) loan.setStatus(LoanStatus.RETURNED);
        afterChange();                                        // ghi loans.dat
    }

    /**
     * Bản sao nằm bên trong đầu sách, nên đổi trạng thái bản sao là sửa đầu sách. Với bản file, trạng thái
     * này chỉ được ghi ra books.dat khi gọi books.update(đầu sách chứa nó); không gọi thì tắt mở lại sẽ mất (FR-12).
     */
    private Map<String, Book> ownersOf(Collection<BookCopy> copies) throws NotFoundException {
        Map<String, Book> owners = new LinkedHashMap<>();
        for (BookCopy c : copies) {
            String bookId = bookIdOf(c.getId());
            if (!owners.containsKey(bookId))
                owners.put(bookId, books.findById(bookId).orElseThrow(() -> new NotFoundException("Đầu sách", bookId)));
        }
        return owners;
    }

    private void saveBooks(Collection<Book> owners) {
        for (Book b : owners) {
            if (!books.update(b)) throw new IllegalStateException("Không ghi lại được đầu sách " + b.getId());
        }
    }

    /** Mã đầu sách của một bản sao: S001-01 -> S001. Nếu BookCopy có getBookId() thì dùng thay cho hàm này. */
    private static String bookIdOf(String copyId) {
        int dash = copyId.lastIndexOf('-');
        return dash < 0 ? copyId : copyId.substring(0, dash);
    }

    /** Trạng thái bản sao sau khi trả. Đối chiếu tên hằng số ReturnCondition/CopyStatus thật của nhóm. */
    private static CopyStatus statusAfterReturn(ReturnCondition cond) {
        return switch (cond.name()) {
            case "LOST" -> CopyStatus.LOST;
            case "DAMAGED" -> CopyStatus.DAMAGED;
            default -> CopyStatus.AVAILABLE;
        };
    }
}
